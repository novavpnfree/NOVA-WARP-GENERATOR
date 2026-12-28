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

function setBaseHeaders(res) {
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Cache-Control", "no-store, max-age=0");
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("Referrer-Policy", "no-referrer");
}

function send(res, status, data, extraHeaders = {}) {
  for (const [key, value] of Object.entries(extraHeaders)) {
    res.setHeader(key, value);
  }
  return res.status(status).json(data);
}

function getHeader(req, name) {
  const value = req.headers[name.toLowerCase()];
  return Array.isArray(value) ? String(value[0] || "") : String(value || "");
}

function checkSameOrigin(req) {
  const origin = getHeader(req, "origin");
  if (!origin) return true;

  const forwardedHost = getHeader(req, "x-forwarded-host");
  const host = (forwardedHost || getHeader(req, "host")).split(",")[0].trim();
  if (!host) return false;

  try {
    return new URL(origin).host.toLowerCase() === host.toLowerCase();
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
  try {
    return Buffer.from(key, "base64").length === 32;
  } catch (_) {
    return false;
  }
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

function readJsonBody(req) {
  let body = req.body;

  if (body === undefined || body === null) body = "";
  if (Buffer.isBuffer(body)) body = body.toString("utf8");

  if (typeof body === "object") {
    const serialized = JSON.stringify(body);
    if (Buffer.byteLength(serialized, "utf8") > MAX_BODY_BYTES) {
      throw Object.assign(new Error("Слишком большой запрос."), { statusCode: 413 });
    }
    return body;
  }

  const text = String(body);
  if (Buffer.byteLength(text, "utf8") > MAX_BODY_BYTES) {
    throw Object.assign(new Error("Слишком большой запрос."), { statusCode: 413 });
  }

  try {
    return JSON.parse(text);
  } catch (_) {
    throw Object.assign(new Error("Некорректный JSON."), { statusCode: 400 });
  }
}

module.exports = async function handler(req, res) {
  setBaseHeaders(res);

  if (req.method === "OPTIONS") {
    if (!checkSameOrigin(req)) {
      return send(res, 403, { ok: false, error: "Источник запроса не разрешён." });
    }
    res.setHeader("Allow", "POST, OPTIONS");
    return res.status(204).end();
  }

  if (req.method !== "POST") {
    res.setHeader("Allow", "POST, OPTIONS");
    return send(res, 405, { ok: false, error: "Метод не поддерживается." });
  }

  if (!checkSameOrigin(req)) {
    return send(res, 403, { ok: false, error: "Источник запроса не разрешён." });
  }

  const contentType = getHeader(req, "content-type").toLowerCase();
  if (!contentType.startsWith("application/json") && !contentType.startsWith("text/plain")) {
    return send(res, 415, { ok: false, error: "Нужен JSON-запрос (application/json или text/plain)." });
  }

  const contentLength = Number(getHeader(req, "content-length") || 0);
  if (Number.isFinite(contentLength) && contentLength > MAX_BODY_BYTES) {
    return send(res, 413, { ok: false, error: "Слишком большой запрос." });
  }

  const ip = getHeader(req, "x-forwarded-for").split(",")[0].trim()
    || getHeader(req, "x-real-ip")
    || "unknown";

  if (isRateLimited(ip)) {
    return send(res, 429, {
      ok: false,
      error: "Слишком много запросов. Повтори попытку позже."
    }, { "Retry-After": "60" });
  }

  let payload;
  try {
    payload = readJsonBody(req);
  } catch (error) {
    return send(res, error.statusCode || 400, {
      ok: false,
      error: error.message || "Некорректный запрос."
    });
  }

  if (!payload || typeof payload !== "object" || Array.isArray(payload)) {
    return send(res, 400, { ok: false, error: "Некорректный запрос." });
  }

  const publicKey = payload.publicKey;
  const deviceType = payload.deviceType;
  const port = payload.endpointPort === undefined ? DEFAULT_PORT : Number(payload.endpointPort);

  if (!validKey(publicKey)) {
    return send(res, 400, { ok: false, error: "Публичный ключ WireGuard имеет неверный формат." });
  }
  if (!ALLOWED_DEVICE_TYPES.has(deviceType)) {
    return send(res, 400, { ok: false, error: "Неизвестный тип устройства." });
  }
  if (payload.tosAccepted !== true) {
    return send(res, 400, { ok: false, error: "Не подтверждено принятие условий Cloudflare." });
  }
  if (!ALLOWED_PORTS.has(port)) {
    return send(res, 400, { ok: false, error: "Выбранный порт не поддерживается." });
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
  } catch (error) {
    const timedOut = !!(error && (error.name === "TimeoutError" || error.name === "AbortError"));
    return send(res, timedOut ? 504 : 502, {
      ok: false,
      code: timedOut ? "WARP_UPSTREAM_TIMEOUT" : "WARP_UPSTREAM_NETWORK",
      error: timedOut
        ? "API регистрации WARP не ответил за 15 секунд."
        : "Сервер не смог подключиться к API регистрации WARP."
    });
  } finally {
    clearTimeout(timer);
  }

  let data;
  try {
    data = JSON.parse(rawResponse);
  } catch (_) {
    data = null;
  }

  if (!data || typeof data !== "object") {
    return send(res, upstream.status === 429 ? 429 : 502, {
      ok: false,
      code: "WARP_UPSTREAM_BAD_JSON",
      upstreamStatus: upstream.status,
      error: "API регистрации вернул некорректный ответ (HTTP " + upstream.status + ")."
    });
  }

  if (!upstream.ok || data.success === false) {
    const detail = data.errors && data.errors[0] && data.errors[0].message;
    const message = detail ? String(detail).slice(0, 160) : "HTTP " + upstream.status;

    return send(res, upstream.status === 429 ? 429 : 502, {
      ok: false,
      code: upstream.status === 429 ? "WARP_RATE_LIMITED" : "WARP_REJECTED",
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
    return send(res, 502, { ok: false, error: "API регистрации вернул неполные параметры WireGuard-профиля." });
  }

  const v6 = addresses.v6 ? String(addresses.v6).split("/")[0] : null;
  if (v6 && !validIPv6(v6)) {
    return send(res, 502, { ok: false, error: "API регистрации вернул некорректный IPv6-адрес." });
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

  return send(res, 200, {
    ok: true,
    addresses: { v4: addresses.v4, v6: addresses.v6 || null },
    peer: { publicKey: peer.public_key },
    endpoint: { host: endpoint.host, port: selectedPort, ports: availablePorts }
  });
};
