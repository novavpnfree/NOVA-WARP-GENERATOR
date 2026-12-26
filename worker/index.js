const ALLOWED_ORIGINS = new Set([
  "https://novavpnfree.github.io",
  "http://localhost:8787",
  "http://127.0.0.1:8787"
]);

const WARP_REGISTER_URL = "https://api.cloudflareclient.com/v0a737/reg";
const WARP_CLIENT_VERSION = "a-6.30-3596";
const WARP_USER_AGENT = "okhttp/3.12.1";
const API_VERSION = "1.2.0";
const MAX_BODY_BYTES = 4096;
const DEFAULT_PORT = 2408;
const ALLOWED_PORTS = new Set([2408, 500, 1701, 4500, 854]);
const ALLOWED_DEVICE_TYPES = new Set(["Android", "Windows", "Linux", "macOS", "iOS"]);

function responseHeaders(origin) {
  const headers = {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
    "Vary": "Origin"
  };

  if (origin && ALLOWED_ORIGINS.has(origin)) {
    headers["Access-Control-Allow-Origin"] = origin;
    headers["Access-Control-Allow-Methods"] = "GET, POST, OPTIONS";
    headers["Access-Control-Allow-Headers"] = "Content-Type";
    headers["Access-Control-Max-Age"] = "86400";
  }

  return headers;
}

function json(data, status, origin) {
  return new Response(JSON.stringify(data), {
    status: status || 200,
    headers: responseHeaders(origin)
  });
}

function validKey(key) {
  if (typeof key !== "string" || !/^[A-Za-z0-9+/]{43}=$/.test(key)) {
    return false;
  }

  try {
    return atob(key).length === 32;
  } catch (_) {
    return false;
  }
}

// "162.159.192.7:0" -> "162.159.192.7", "engage.cloudflareclient.com:2408" -> "engage.cloudflareclient.com"
function hostOnly(value) {
  const s = String(value || "").trim();
  const bracketed = s.match(/^\[([0-9A-Fa-f:]+)\](?::\d+)?$/);
  if (bracketed) return bracketed[1];

  const parts = s.split(":");
  return parts.length === 2 ? parts[0] : s;
}

function validHost(host) {
  if (typeof host !== "string" || !host) return false;
  if (host.includes(":")) return /^[0-9A-Fa-f:]+$/.test(host);
  return /^[A-Za-z0-9.-]{1,253}$/.test(host);
}

export default {
  async fetch(request) {
    const origin = request.headers.get("Origin") || "";
    const url = new URL(request.url);

    if (!ALLOWED_ORIGINS.has(origin)) {
      return json({ ok: false, error: "Этот источник не разрешён для NOVA API." }, 403, "");
    }

    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: responseHeaders(origin)
      });
    }

    if (url.pathname === "/health" && request.method === "GET") {
      return json({
        ok: true,
        service: "NOVA WARP GENERATOR API",
        version: API_VERSION,
        ports: Array.from(ALLOWED_PORTS)
      }, 200, origin);
    }

    if (url.pathname !== "/api/register") {
      return json({ ok: false, error: "Маршрут не найден." }, 404, origin);
    }

    if (request.method !== "POST") {
      return json({ ok: false, error: "Метод не поддерживается." }, 405, origin);
    }

    let payload;
    try {
      const raw = await request.text();

      if (raw.length > MAX_BODY_BYTES) {
        return json({ ok: false, error: "Слишком большой запрос." }, 413, origin);
      }

      payload = JSON.parse(raw);
    } catch (_) {
      return json({ ok: false, error: "Некорректный JSON." }, 400, origin);
    }

    if (!payload || typeof payload !== "object") {
      return json({ ok: false, error: "Некорректный запрос." }, 400, origin);
    }

    const publicKey = payload.publicKey;
    const deviceType = payload.deviceType;
    const port = payload.endpointPort === undefined ? DEFAULT_PORT : Number(payload.endpointPort);

    if (!validKey(publicKey)) {
      return json({ ok: false, error: "Публичный ключ WireGuard имеет неверный формат." }, 400, origin);
    }

    if (!ALLOWED_DEVICE_TYPES.has(deviceType)) {
      return json({ ok: false, error: "Неизвестный тип устройства." }, 400, origin);
    }

    if (payload.tosAccepted !== true) {
      return json({ ok: false, error: "Не подтверждено принятие условий Cloudflare." }, 400, origin);
    }

    if (!ALLOWED_PORTS.has(port)) {
      return json({ ok: false, error: "Этот порт не поддерживается WARP. Выбери 2408, 500, 1701, 4500 или 854." }, 400, origin);
    }

    const warpPayload = {
      key: publicKey,
      install_id: "",
      fcm_token: "",
      warp_enabled: true,
      tos: new Date().toISOString(),
      type: deviceType,
      model: "PC",
      locale: "ru_RU"
    };

    let upstream;
    let data;

    try {
      upstream = await fetch(WARP_REGISTER_URL, {
        method: "POST",
        headers: {
          "Content-Type": "application/json; charset=UTF-8",
          "Accept": "application/json",
          "User-Agent": WARP_USER_AGENT,
          "CF-Client-Version": WARP_CLIENT_VERSION
        },
        body: JSON.stringify(warpPayload),
        signal: AbortSignal.timeout(20000)
      });

      data = await upstream.json();
    } catch (_) {
      return json({
        ok: false,
        error: "Не удалось связаться с регистрацией Cloudflare. Попробуй позже."
      }, 502, origin);
    }

    if (!upstream.ok || !data || data.success === false) {
      const detail = data && data.errors && data.errors[0] && data.errors[0].message;
      return json({
        ok: false,
        error: detail
          ? "Cloudflare отклонил регистрацию: " + String(detail).slice(0, 180)
          : "Cloudflare отклонил регистрацию (HTTP " + upstream.status + ")."
      }, upstream.status === 429 ? 429 : 502, origin);
    }

    const config = data.config || {};
    const iface = config.interface || {};
    const peer = (config.peers || [])[0] || {};
    const addresses = iface.addresses || {};
    const endpointInfo = peer.endpoint || {};
    const endpointHost = hostOnly(endpointInfo.v4) || hostOnly(endpointInfo.host);

    if (!peer.public_key || !validHost(endpointHost) || !addresses.v4) {
      return json({
        ok: false,
        error: "Cloudflare вернул неполные параметры туннеля."
      }, 502, origin);
    }

    // Never return Cloudflare's registration token or other account secrets.
    return json({
      ok: true,
      id: data.id || null,
      created: data.created || null,
      addresses: {
        v4: addresses.v4 || null,
        v6: addresses.v6 || null
      },
      peer: {
        publicKey: peer.public_key
      },
      endpoint: {
        host: endpointHost,
        port: port
      }
    }, 200, origin);
  }
};
