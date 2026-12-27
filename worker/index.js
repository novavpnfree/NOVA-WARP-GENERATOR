const ALLOWED_ORIGINS = new Set([
  "https://novavpnfree.github.io",
  // Файл, открытый с диска. Удали эту строку, если генератор открывают только с сайта.
  "null"
  // Для локальной разработки временно добавь:
  // "http://localhost:8787",
  // "http://127.0.0.1:8787"
]);

// Настройки регистрации Cloudflare WARP.
// Если регистрация перестала работать, поменяй значения здесь и задеплой Worker заново.
const WARP_REGISTER_URL = "https://api.cloudflareclient.com/v0a737/reg";
const WARP_CLIENT_VERSION = "a-6.30-3596";
const WARP_USER_AGENT = "okhttp/3.12.1";

const API_VERSION = "1.3.0";
const MAX_BODY_BYTES = 2048;
const UPSTREAM_TIMEOUT_MS = 15000;
const DEFAULT_PORT = 2408;
const ALLOWED_PORTS = new Set([2408, 500, 1701, 4500, 854]);
const ALLOWED_DEVICE_TYPES = new Set(["Android", "Windows", "Linux", "macOS", "iOS"]);

function securityHeaders() {
  return {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
    "Pragma": "no-cache",
    "X-Content-Type-Options": "nosniff",
    "Referrer-Policy": "no-referrer",
    "Vary": "Origin"
  };
}

function corsHeaders(origin) {
  if (!origin || !ALLOWED_ORIGINS.has(origin)) {
    return {};
  }

  return {
    "Access-Control-Allow-Origin": origin,
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type",
    "Access-Control-Max-Age": "600"
  };
}

function responseHeaders(origin) {
  return { ...securityHeaders(), ...corsHeaders(origin) };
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

// Достаёт только хост из строк вида "1.2.3.4:0", "[2606:4700::1]:0",
// "engage.cloudflareclient.com:2408" или голого IPv6 "2606:4700::1".
function parseHost(value) {
  const s = String(value || "").trim();
  if (!s) return "";

  const bracketed = s.match(/^\[([0-9A-Fa-f:]+)\](?::\d+)?$/);
  if (bracketed) return bracketed[1];

  // Одно двоеточие значит host:port. Несколько двоеточий значит голый IPv6.
  const colons = s.split(":").length - 1;
  if (colons === 1) return s.slice(0, s.indexOf(":"));

  return s;
}

function validHost(host) {
  if (typeof host !== "string" || !host) return false;
  if (host.includes(":")) return /^[0-9A-Fa-f:]+$/.test(host);
  return /^[A-Za-z0-9.-]{1,253}$/.test(host);
}

export default {
  async fetch(request) {
    const origin = request.headers.get("Origin") || "";
    try {
      return await handle(request, origin);
    } catch (_) {
      return json({ ok: false, error: "Внутренняя ошибка Worker." }, 500, origin);
    }
  }
};

async function handle(request, origin) {
    const url = new URL(request.url);

    // /health открывается и прямо в браузере: так видно, достаёт ли сеть до Worker.
    if (url.pathname === "/health" && request.method === "GET" && (!origin || ALLOWED_ORIGINS.has(origin))) {
      return json({ ok: true, service: "NOVA WARP GENERATOR API", version: API_VERSION, ports: Array.from(ALLOWED_PORTS) }, 200, origin);
    }

    if (!ALLOWED_ORIGINS.has(origin)) {
      // CORS отдаём и при отказе, чтобы страница показала причину, а не «не удалось связаться».
      const headers = { ...securityHeaders(), "Access-Control-Allow-Origin": origin || "*", "Access-Control-Allow-Headers": "Content-Type" };
      if (request.method === "OPTIONS") return new Response(null, { status: 204, headers });
      return new Response(JSON.stringify({ ok: false, error: "Worker не разрешает этот адрес сайта: " + origin }), { status: 403, headers });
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

    const contentType = (request.headers.get("Content-Type") || "").toLowerCase();
    if (!contentType.startsWith("application/json")) {
      return json({ ok: false, error: "Нужен запрос в формате JSON." }, 415, origin);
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
    let text;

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
        signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS)
      });

      text = await upstream.text();
    } catch (_) {
      return json({
        ok: false,
        error: "Не удалось связаться с регистрацией Cloudflare. Попробуй позже."
      }, 502, origin);
    }

    let data = null;
    try {
      data = JSON.parse(text);
    } catch (_) {
      data = null;
    }

    if (!data) {
      return json({
        ok: false,
        error: "Cloudflare вернул не JSON (HTTP " + upstream.status + "). Возможно, изменилась версия регистрации или клиента."
      }, upstream.status === 429 ? 429 : 502, origin);
    }

    if (!upstream.ok || data.success === false) {
      const detail = data.errors && data.errors[0] && data.errors[0].message;
      return json({
        ok: false,
        error: detail
          ? "Cloudflare отклонил регистрацию: " + String(detail).slice(0, 180)
          : "Cloudflare отклонил регистрацию (HTTP " + upstream.status + ")."
      }, upstream.status === 429 ? 429 : 502, origin);
    }

    // Cloudflare может вернуть данные как есть или внутри "result".
    const reg = data.result || data;

    // Включаем WARP на новом устройстве: иначе туннель может подключаться, но не пропускать трафик.
    if (reg.id && reg.token) {
      try {
        await fetch(WARP_REGISTER_URL + "/" + encodeURIComponent(reg.id), {
          method: "PATCH",
          headers: {
            "Content-Type": "application/json; charset=UTF-8",
            "Authorization": "Bearer " + reg.token,
            "User-Agent": WARP_USER_AGENT,
            "CF-Client-Version": WARP_CLIENT_VERSION
          },
          body: JSON.stringify({ warp_enabled: true }),
          signal: AbortSignal.timeout(8000)
        });
      } catch (_) {}
    }

    const config = reg.config || {};
    const iface = config.interface || {};
    const peer = (config.peers || [])[0] || {};
    const addresses = iface.addresses || {};
    const endpointInfo = peer.endpoint || {};
    const endpointHost = parseHost(endpointInfo.v4) || parseHost(endpointInfo.host);

    if (!peer.public_key || !validHost(endpointHost) || !addresses.v4) {
      return json({
        ok: false,
        error: "Cloudflare вернул неполные параметры туннеля."
      }, 502, origin);
    }

    // Возвращаем только то, что нужно для конфига.
    // Токен, id и дата регистрации остаются на сервере.
    return json({
      ok: true,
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
