const ALLOWED_ORIGINS = new Set([
  "https://novavpnfree.github.io",
  "http://localhost:8787",
  "http://127.0.0.1:8787"
]);

const WARP_REGISTER_URL = "https://api.cloudflareclient.com/v0a737/reg";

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

    // Lightweight status route used by the NOVA website.
    if (url.pathname === "/health" && request.method === "GET") {
      return json({
        ok: true,
        service: "NOVA WARP GENERATOR API",
        version: "1.1.0"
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

      if (raw.length > 4096) {
        return json({ ok: false, error: "Слишком большой запрос." }, 413, origin);
      }

      payload = JSON.parse(raw);
    } catch (_) {
      return json({ ok: false, error: "Некорректный JSON." }, 400, origin);
    }

    const publicKey = payload && payload.publicKey;
    const deviceType = payload && payload.deviceType;
    const allowedDeviceTypes = new Set(["Android", "Windows", "Linux", "macOS", "iOS"]);

    if (!validKey(publicKey)) {
      return json({ ok: false, error: "Публичный ключ WireGuard имеет неверный формат." }, 400, origin);
    }

    if (!allowedDeviceTypes.has(deviceType)) {
      return json({ ok: false, error: "Неизвестный тип устройства." }, 400, origin);
    }

    if (payload.tosAccepted !== true) {
      return json({ ok: false, error: "Не подтверждено принятие условий Cloudflare." }, 400, origin);
    }

    const warpPayload = {
      key: publicKey,
      install_id: "",
      warp_enabled: true,
      tos: new Date().toISOString(),
      type: deviceType,
      locale: "ru_RU"
    };

    let upstream;
    let data;

    try {
      upstream = await fetch(WARP_REGISTER_URL, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "Accept": "application/json"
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
    const endpoint = peer.endpoint && peer.endpoint.host;
    const addresses = iface.addresses || {};

    if (!peer.public_key || !endpoint || !addresses.v4) {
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
      endpoint: endpoint
    }, 200, origin);
  }
};
