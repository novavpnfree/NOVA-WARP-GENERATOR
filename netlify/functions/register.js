const WARP_REGISTER_URL = "https://api.cloudflareclient.com/v0a4005/reg";
const WARP_CLIENT_VERSION = "a-6.30-3596";
const WARP_USER_AGENT = "okhttp/3.12.1";

const MAX_BODY_BYTES = 2048;
const UPSTREAM_TIMEOUT_MS = 15000;
const DEFAULT_PORT = 2408;
const ALLOWED_PORTS = new Set([2408, 500, 1701, 4500, 854]);
const ALLOWED_DEVICE_TYPES = new Set(["Android", "Windows", "Linux", "macOS", "iOS"]);

const rateBuckets = new Map();
const RATE_LIMIT = 8;
const RATE_WINDOW_MS = 60_000;

const BASE_HEADERS = {
  "Content-Type": "application/json; charset=utf-8",
  "Cache-Control": "no-store, max-age=0",
  "X-Content-Type-Options": "nosniff",
  "Referrer-Policy": "no-referrer"
};

function reply(statusCode, data, extraHeaders = {}) {
  return {
    statusCode,
    headers: { ...BASE_HEADERS, ...extraHeaders },
    body: JSON.stringify(data)
  };
}

function getHeader(event, name) {
  const headers = event.headers || {};
  const key = Object.keys(headers).find(k => k.toLowerCase() === name.toLowerCase());
  return key ? String(headers[key] || "") : "";
}

function sameOrigin(event) {
  const origin = getHeader(event, "origin");
  if (!origin) return true;

  const host = getHeader(event, "x-forwarded-host") || getHeader(event, "host");
  if (!host) return false;

  try {
    return new URL(origin).host.toLowerCase() === host.split(",")[0].trim().toLowerCase();
  } catch (_) {
    return false;
  }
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

function validKey(key) {
  if (typeof key !== "string" || !/^[A-Za-z0-9+/]{43}=$/.test(key)) return false;
  try { return Buffer.from(key, "base64").length === 32; } catch (_) { return false; }
}

function validIPv4(value) {
  const parts = String(value || "").split(".");
  return parts.length === 4 && parts.every(part =>
    /^\d{1,3}$/.test(part) && Number(part) >= 0 && Number(part) <= 255
  );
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

function parseBody(event) {
  const body = event.isBase64Encoded
    ? Buffer.from(event.body || "", "base64").toString("utf8")
    : String(event.body || "");

  if (Buffer.byteLength(body, "utf8") > MAX_BODY_BYTES) {
    throw Object.assign(new Error("Слишком большой запрос."), { statusCode: 413 });
  }

  try {
    return JSON.parse(body);
  } catch (_) {
    throw Object.assign(new Error("Некорректный JSON."), { statusCode: 400 });
  }
}

exports.handler = async (event) => {
  if (event.httpMethod === "OPTIONS") {
    if (!sameOrigin(event)) return reply(403, { ok: false, error: "Источник запроса не разрешён." });
    return reply(204, {}, { Allow: "POST, OPTIONS" });
  }

  if (event.httpMethod !== "POST") {
    return reply(405, { ok: false, error: "Метод не поддерживается." }, { Allow: "POST, OPTIONS" });
  }

  if (!sameOrigin(event)) {
    return reply(403, { ok: false, error: "Источник запроса не разрешён." });
  }

  const contentType = getHeader(event, "content-type").toLowerCase();
  if (!contentType.startsWith("application/json") && !contentType.startsWith("text/plain")) {
    return reply(415, { ok: false, error: "Нужен JSON-запрос (application/json или text/plain)." });
  }

  const ip = getHeader(event, "x-nf-client-connection-ip")
    || getHeader(event, "x-forwarded-for").split(",")[0].trim()
    || "unknown";

  if (isRateLimited(ip)) {
    return reply(429, {
      ok: false,
      error: "Слишком много запросов. Повтори попытку позже."
    }, { "Retry-After": "60" });
  }

  let payload;
  try {
    payload = parseBody(event);
  } catch (error) {
    return reply(error.statusCode || 400, { ok: false, error: error.message });
  }

  if (!payload || typeof payload !== "object" || Array.isArray(payload)) {
    return reply(400, { ok: false, error: "Некорректный запрос." });
  }

  const publicKey = payload.publicKey;
  const deviceType = payload.deviceType;
  const port = payload.endpointPort === undefined ? DEFAULT_PORT : Number(payload.endpointPort);

  if (!validKey(publicKey)) {
    return reply(400, { ok: false, error: "Публичный ключ WireGuard имеет неверный формат." });
  }
  if (!ALLOWED_DEVICE_TYPES.has(deviceType)) {
    return reply(400, { ok: false, error: "Неизвестный тип устройства." });
  }
  if (payload.tosAccepted !== true) {
    return reply(400, { ok: false, error: "Не подтверждено принятие условий Cloudflare." });
  }
  if (!ALLOWED_PORTS.has(port)) {
    return reply(400, { ok: false, error: "Выбранный порт не поддерживается." });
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
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), UPSTREAM_TIMEOUT_MS);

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
        signal: controller.signal
      });
      rawResponse = await upstream.text();
    } finally {
      clearTimeout(timer);
    }
  } catch (error) {
    const timedOut = !!(error && (error.name === "TimeoutError" || error.name === "AbortError"));
    return reply(timedOut ? 504 : 502, {
      ok: false,
      code: timedOut ? "CLOUDFLARE_UPSTREAM_TIMEOUT" : "CLOUDFLARE_UPSTREAM_NETWORK",
      error: timedOut
        ? "API регистрации WARP не ответил за 15 секунд."
        : "Сервер не смог подключиться к API регистрации WARP."
    });
  }

  let data;
  try { data = JSON.parse(rawResponse); } catch (_) { data = null; }

  if (!data || typeof data !== "object") {
    return reply(upstream.status === 429 ? 429 : 502, {
      ok: false,
      code: "CLOUDFLARE_UPSTREAM_BAD_JSON",
      upstreamStatus: upstream.status,
      error: "API регистрации вернул некорректный ответ (HTTP " + upstream.status + ")."
    });
  }

  if (!upstream.ok || data.success === false) {
    const detail = data.errors && data.errors[0] && data.errors[0].message;
    const message = detail ? String(detail).slice(0, 160) : "HTTP " + upstream.status;
    return reply(upstream.status === 429 ? 429 : 502, {
      ok: false,
      code: upstream.status === 429 ? "CLOUDFLARE_RATE_LIMITED" : "CLOUDFLARE_REJECTED",
      upstreamStatus: upstream.status,
      error: "API регистрации отклонил запрос: " + message
    });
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
    return reply(502, { ok: false, error: "API регистрации вернул неполные параметры WireGuard-профиля." });
  }

  const v6 = addresses.v6 ? String(addresses.v6).split("/")[0] : null;
  if (v6 && !validIPv6(v6)) {
    return reply(502, { ok: false, error: "API регистрации вернул некорректный IPv6-адрес." });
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

  return reply(200, {
    ok: true,
    addresses: { v4: addresses.v4, v6: addresses.v6 || null },
    peer: { publicKey: peer.public_key },
    endpoint: { host: endpoint.host, port: selectedPort, ports: availablePorts }
  });
};
