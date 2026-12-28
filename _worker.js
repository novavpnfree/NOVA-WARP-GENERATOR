const ALLOWED_ORIGINS = new Set([
  "https://novavpnfree.github.io"
]);

const WARP_REGISTER_URL = "https://api.cloudflareclient.com/v0a4005/reg";
const WARP_CLIENT_VERSION = "a-6.30-3596";
const WARP_USER_AGENT = "okhttp/3.12.1";

const API_VERSION = "2.2.0";
const MAX_BODY_BYTES = 2048;
const UPSTREAM_TIMEOUT_MS = 15000;
const DEFAULT_PORT = 2408;
const ALLOWED_PORTS = new Set([2408, 500, 1701, 4500, 854]);
const ALLOWED_DEVICE_TYPES = new Set(["Android", "Windows", "Linux", "macOS", "iOS"]);

const rateBuckets = new Map();
const RATE_LIMIT = 8;
const RATE_WINDOW_MS = 60_000;

function securityHeaders() {
  return {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store, max-age=0",
    "Pragma": "no-cache",
    "X-Content-Type-Options": "nosniff",
    "X-Frame-Options": "DENY",
    "X-Permitted-Cross-Domain-Policies": "none",
    "Strict-Transport-Security": "max-age=31536000",
    "Referrer-Policy": "no-referrer",
    "Permissions-Policy": "camera=(), microphone=(), geolocation=()",
    "Cross-Origin-Opener-Policy": "same-origin",
    "Cross-Origin-Resource-Policy": "same-origin",
    "Content-Security-Policy": "default-src 'none'; frame-ancestors 'none'; base-uri 'none'",
    "Vary": "Origin"
  };
}

function corsHeaders(origin) {
  if (!origin || !ALLOWED_ORIGINS.has(origin)) return {};
  return {
    "Access-Control-Allow-Origin": origin,
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type",
    "Access-Control-Max-Age": "600"
  };
}

function json(data, status, origin, extraHeaders) {
  return new Response(JSON.stringify(data), {
    status: status || 200,
    headers: { ...securityHeaders(), ...corsHeaders(origin), ...(extraHeaders || {}) }
  });
}

function validKey(key) {
  if (typeof key !== "string" || !/^[A-Za-z0-9+/]{43}=$/.test(key)) return false;
  try { return atob(key).length === 32; } catch (_) { return false; }
}

function validIPv4(value) {
  const parts = String(value || "").split(".");
  return parts.length === 4 && parts.every(part => /^\d{1,3}$/.test(part) && Number(part) >= 0 && Number(part) <= 255);
}

function validIPv6(value) {
  const s = String(value || "");
  if (!s.includes(":") || /[^0-9a-fA-F:]/.test(s) || (s.match(/::/g) || []).length > 1) return false;
  const groups = s.split(":").filter(Boolean);
  if (groups.some(group => group.length > 4)) return false;
  return s.includes("::") ? groups.length < 8 : groups.length === 8;
}

function validHost(host) {
  if (typeof host !== "string" || !host) return false;
  if (host.includes(":")) return validIPv6(host);
  if (validIPv4(host)) return true;
  return /^(?=.{1,253}$)[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?$/.test(host);
}

function parseEndpoint(value) {
  const raw = String(value || "").trim();
  if (!raw) return null;
  let host = raw;
  let port = DEFAULT_PORT;
  let hasPort = false;
  const bracketed = raw.match(/^\[([0-9A-Fa-f:]+)\](?::(\d{1,5}))?$/);
  if (bracketed) {
    host = bracketed[1];
    if (bracketed[2]) {
      const candidate = Number(bracketed[2]);
      if (ALLOWED_PORTS.has(candidate)) {
        port = candidate;
        hasPort = true;
      }
    }
  } else {
    const withPort = raw.match(/^([A-Za-z0-9.-]+):(\d{1,5})$/);
    if (withPort) {
      host = withPort[1];
      const candidate = Number(withPort[2]);
      if (ALLOWED_PORTS.has(candidate)) {
        port = candidate;
        hasPort = true;
      }
    }
  }
  if (!validHost(host)) return null;
  return { host, port, hasPort };
}

function isRateLimited(ip) {
  const now = Date.now();
  const key = ip || "unknown";
  let entry = rateBuckets.get(key);

  if (entry && now - entry.start >= RATE_WINDOW_MS) {
    rateBuckets.delete(key);
    entry = null;
  }

  if (!entry) {
    // Keep the in-memory fallback bounded. When full, expire old windows
    // instead of clearing active limits for every currently tracked client.
    if (rateBuckets.size >= 5000) {
      for (const [client, window] of rateBuckets) {
        if (now - window.start >= RATE_WINDOW_MS) rateBuckets.delete(client);
      }
      if (rateBuckets.size >= 5000) return true;
    }
    rateBuckets.set(key, { start: now, count: 1 });
    return false;
  }

  entry.count += 1;
  return entry.count > RATE_LIMIT;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const origin = request.headers.get("Origin") || "";

    // API runs on this Pages deployment, so browser requests are same-origin.
    if (url.pathname === "/health" || url.pathname === "/api/register") {
      try {
        return await handle(request, origin);
      } catch (_) {
        return json({ ok: false, error: "Внутренняя ошибка Worker." }, 500, origin);
      }
    }

    // Serve the existing static NOVA WARP site. Rewrite its API base URL
    // to this Pages host so the browser never needs to call workers.dev.
    const assetResponse = await env.ASSETS.fetch(request);
    const contentType = assetResponse.headers.get("Content-Type") || "";

    if (request.method !== "GET" || !contentType.toLowerCase().includes("text/html")) {
      return assetResponse;
    }

    let html = await assetResponse.text();
    html = html.replaceAll(
      "https://nova-warp-generator-api.ivanbabov14.workers.dev",
      url.origin
    );

    const headers = new Headers(assetResponse.headers);
    headers.delete("Content-Length");
    headers.delete("Content-Encoding");
    headers.delete("ETag");
    headers.set("Cache-Control", "no-store, max-age=0");

    return new Response(html, {
      status: assetResponse.status,
      statusText: assetResponse.statusText,
      headers
    });
  }
};

async function handle(request, origin) {
  const url = new URL(request.url);
  // Permit only this Pages host (plus the existing production GitHub Pages origin).
  ALLOWED_ORIGINS.add(url.origin);
  const isHealth = url.pathname === "/health" && request.method === "GET";

  if (request.method === "OPTIONS") {
    if (!ALLOWED_ORIGINS.has(origin)) {
      return new Response(null, { status: 403, headers: securityHeaders() });
    }
    return new Response(null, { status: 204, headers: { ...securityHeaders(), ...corsHeaders(origin) } });
  }

  if (isHealth) {
    if (origin && !ALLOWED_ORIGINS.has(origin)) {
      return json({ ok: false, error: "Источник запроса не разрешён." }, 403, "");
    }
    return json({ ok: true, service: "NOVA WARP GENERATOR API", version: API_VERSION }, 200, origin);
  }

  if (url.pathname !== "/api/register") {
    return json({ ok: false, error: "Маршрут не найден." }, 404, origin);
  }

  if (request.method !== "POST") {
    return json({ ok: false, error: "Метод не поддерживается." }, 405, origin);
  }

  if (!ALLOWED_ORIGINS.has(origin)) {
    return json({ ok: false, error: "Источник запроса не разрешён." }, 403, "");
  }

  const ip = request.headers.get("CF-Connecting-IP") || "unknown";
  if (isRateLimited(ip)) {
    return json({ ok: false, error: "Слишком много запросов. Повтори попытку позже." }, 429, origin, { "Retry-After": "60" });
  }

  // Браузер отправляет text/plain;charset=UTF-8, чтобы избежать CORS preflight.
  // Тело при этом остаётся JSON. Также поддерживаем application/json для старых клиентов.
  const contentType = (request.headers.get("Content-Type") || "").toLowerCase();
  const isJson = contentType.startsWith("application/json");
  const isPlainJson = contentType.startsWith("text/plain");
  if (!isJson && !isPlainJson) {
    return json({ ok: false, error: "Нужен JSON-запрос (application/json или text/plain)." }, 415, origin);
  }

  const contentLength = Number(request.headers.get("Content-Length") || 0);
  if (contentLength > MAX_BODY_BYTES) {
    return json({ ok: false, error: "Слишком большой запрос." }, 413, origin);
  }

  let payload;
  try {
    const raw = await request.text();
    if (new TextEncoder().encode(raw).length > MAX_BODY_BYTES) {
      return json({ ok: false, error: "Слишком большой запрос." }, 413, origin);
    }
    payload = JSON.parse(raw);
  } catch (_) {
    return json({ ok: false, error: "Некорректный JSON." }, 400, origin);
  }

  if (!payload || typeof payload !== "object" || Array.isArray(payload)) {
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
    return json({ ok: false, error: "Выбранный порт не поддерживается." }, 400, origin);
  }

  const warpPayload = {
    key: publicKey,
    install_id: "",
    fcm_token: "",
    warp_enabled: true,
    tos: new Date().toISOString(),
    type: (deviceType === "Android" || deviceType === "iOS") ? deviceType : "PC",
    model: deviceType,
    locale: "ru_RU"
  };

  let upstream;
  let rawResponse;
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
    rawResponse = await upstream.text();
  } catch (error) {
    const timedOut = !!(error && (error.name === "TimeoutError" || error.name === "AbortError"));
    return json({
      ok: false,
      code: timedOut ? "CLOUDFLARE_UPSTREAM_TIMEOUT" : "CLOUDFLARE_UPSTREAM_NETWORK",
      error: timedOut
        ? "API регистрации Cloudflare не ответил за " + Math.round(UPSTREAM_TIMEOUT_MS / 1000) + " секунд."
        : "Worker не смог подключиться к API регистрации Cloudflare. Проверь исходящее соединение Worker."
    }, timedOut ? 504 : 502, origin);
  }

  let data;
  try { data = JSON.parse(rawResponse); } catch (_) { data = null; }

  if (!data || typeof data !== "object") {
    return json({
      ok: false,
      code: "CLOUDFLARE_UPSTREAM_BAD_JSON",
      upstreamStatus: upstream.status,
      error: "Cloudflare вернул некорректный ответ (HTTP " + upstream.status + ")."
    }, upstream.status === 429 ? 429 : 502, origin);
  }

  if (!upstream.ok || data.success === false) {
    const detail = data.errors && data.errors[0] && data.errors[0].message;
    const message = detail ? String(detail).slice(0, 160) : "HTTP " + upstream.status;
    return json({
      ok: false,
      code: upstream.status === 429 ? "CLOUDFLARE_RATE_LIMITED" : "CLOUDFLARE_REJECTED",
      upstreamStatus: upstream.status,
      error: "Cloudflare отклонил регистрацию: " + message
    }, upstream.status === 429 ? 429 : 502, origin);
  }

  const reg = data.result || data;
  const config = reg.config || {};
  const iface = config.interface || {};
  const peer = (config.peers || [])[0] || {};
  const addresses = iface.addresses || {};
  const endpointInfo = peer.endpoint || {};
  const endpointCandidates = typeof endpointInfo === "string"
    ? [endpointInfo]
    : [endpointInfo.v4, endpointInfo.host, endpointInfo.ip, endpointInfo.v6].filter(Boolean);
  let endpoint = null;
  for (const candidate of endpointCandidates) {
    endpoint = parseEndpoint(candidate);
    if (endpoint) break;
  }

  if (!validKey(peer.public_key) || !validIPv4(String(addresses.v4 || "").split("/")[0]) || !endpoint) {
    return json({ ok: false, error: "Cloudflare вернул неполные параметры WireGuard-профиля." }, 502, origin);
  }

  const v6 = addresses.v6 ? String(addresses.v6).split("/")[0] : null;
  if (v6 && !validIPv6(v6)) {
    return json({ ok: false, error: "Cloudflare вернул некорректный IPv6-адрес." }, 502, origin);
  }

  const advertisedPorts = Array.isArray(endpointInfo.ports)
    ? [...new Set(endpointInfo.ports.map(Number).filter(value => Number.isInteger(value) && ALLOWED_PORTS.has(value)))]
    : [];
  const availablePorts = advertisedPorts.length
    ? advertisedPorts
    : [endpoint.hasPort ? endpoint.port : DEFAULT_PORT];
  const selectedPort = availablePorts.includes(port)
    ? port
    : (availablePorts.includes(endpoint.port) ? endpoint.port : availablePorts[0]);

  return json({
    ok: true,
    addresses: { v4: addresses.v4, v6: addresses.v6 || null },
    peer: { publicKey: peer.public_key },
    endpoint: { host: endpoint.host, port: selectedPort, ports: availablePorts }
  }, 200, origin);
}
