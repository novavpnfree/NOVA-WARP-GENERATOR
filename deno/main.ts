const API_VERSION = "2.2.0";
const ALLOWED_ORIGINS = new Set(["https://novavpnfree.github.io"]);
const WARP_REGISTER_URL = "https://api.cloudflareclient.com/v0a4005/reg";
const WARP_CLIENT_VERSION = "a-6.30-3596";
const WARP_USER_AGENT = "okhttp/3.12.1";
const UPSTREAM_TIMEOUT_MS = 20_000;
const MAX_BODY_BYTES = 2_048;
const DEFAULT_PORT = 2408;
const ALLOWED_PORTS = new Set([2408, 500, 1701, 4500, 854]);
const ALLOWED_DEVICE_TYPES = new Set(["Android", "Windows", "Linux", "macOS", "iOS"]);

const rateBuckets = new Map<string, { start: number; count: number }>();
const RATE_LIMIT = 8;
const RATE_WINDOW_MS = 60_000;

function baseHeaders(origin: string) {
  const headers = new Headers({
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store, max-age=0",
    "Pragma": "no-cache",
    "X-Content-Type-Options": "nosniff",
    "X-Frame-Options": "DENY",
    "Referrer-Policy": "no-referrer",
    "Strict-Transport-Security": "max-age=31536000",
    "Vary": "Origin",
  });
  if (ALLOWED_ORIGINS.has(origin)) {
    headers.set("Access-Control-Allow-Origin", origin);
    headers.set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
    headers.set("Access-Control-Allow-Headers", "Content-Type");
    headers.set("Access-Control-Max-Age", "600");
  }
  return headers;
}

function json(data: unknown, status = 200, origin = "") {
  return new Response(JSON.stringify(data), { status, headers: baseHeaders(origin) });
}

function validKey(value: unknown): value is string {
  if (typeof value !== "string" || !/^[A-Za-z0-9+/]{43}=$/.test(value)) return false;
  try {
    return atob(value).length === 32;
  } catch {
    return false;
  }
}

function validIPv4(value: string): boolean {
  const parts = value.split(".");
  return parts.length === 4 && parts.every((part) =>
    /^\d{1,3}$/.test(part) && Number(part) >= 0 && Number(part) <= 255
  );
}

function validIPv6(value: string): boolean {
  if (!value.includes(":") || /[^0-9a-fA-F:]/.test(value) ||
    (value.match(/::/g) || []).length > 1) return false;
  const groups = value.split(":").filter(Boolean);
  if (groups.some((group) => group.length > 4)) return false;
  return value.includes("::") ? groups.length < 8 : groups.length === 8;
}

function validHost(host: unknown): host is string {
  if (typeof host !== "string" || !host) return false;
  if (host.includes(":")) return validIPv6(host);
  if (validIPv4(host)) return true;
  return /^(?=.{1,253}$)[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?$/.test(host);
}

function parseEndpoint(value: unknown) {
  if (typeof value !== "string" || !value.trim()) return null;
  const raw = value.trim();
  let host = raw;
  let port = DEFAULT_PORT;
  const bracketed = raw.match(/^\[([0-9A-Fa-f:]+)\](?::(\d{1,5}))?$/);
  const withPort = raw.match(/^([A-Za-z0-9.-]+):(\d{1,5})$/);
  if (bracketed) {
    host = bracketed[1];
    if (bracketed[2] && ALLOWED_PORTS.has(Number(bracketed[2]))) {
      port = Number(bracketed[2]);
    }
  } else if (withPort) {
    host = withPort[1];
    if (ALLOWED_PORTS.has(Number(withPort[2]))) port = Number(withPort[2]);
  }
  return validHost(host) ? { host, port } : null;
}

function isRateLimited(ip: string): boolean {
  const now = Date.now();
  let entry = rateBuckets.get(ip);
  if (entry && now - entry.start >= RATE_WINDOW_MS) {
    rateBuckets.delete(ip);
    entry = undefined;
  }
  if (!entry) {
    if (rateBuckets.size >= 5_000) {
      for (const [key, item] of rateBuckets) {
        if (now - item.start >= RATE_WINDOW_MS) rateBuckets.delete(key);
      }
      if (rateBuckets.size >= 5_000) return true;
    }
    rateBuckets.set(ip, { start: now, count: 1 });
    return false;
  }
  entry.count += 1;
  return entry.count > RATE_LIMIT;
}

async function handle(request: Request): Promise<Response> {
  const origin = request.headers.get("Origin") || "";
  const url = new URL(request.url);

  if (request.method === "OPTIONS") {
    if (!ALLOWED_ORIGINS.has(origin)) return json({ ok: false, error: "Источник запроса не разрешён." }, 403);
    return new Response(null, { status: 204, headers: baseHeaders(origin) });
  }

  if (url.pathname === "/health" && request.method === "GET") {
    if (origin && !ALLOWED_ORIGINS.has(origin)) {
      return json({ ok: false, error: "Источник запроса не разрешён." }, 403);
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
    return json({ ok: false, error: "Источник запроса не разрешён." }, 403);
  }

  const ip = request.headers.get("x-forwarded-for")?.split(",")[0]?.trim() || "unknown";
  if (isRateLimited(ip)) {
    const response = json({ ok: false, error: "Слишком много запросов. Повтори попытку позже." }, 429, origin);
    response.headers.set("Retry-After", "60");
    return response;
  }

  const contentType = (request.headers.get("Content-Type") || "").toLowerCase();
  if (!contentType.startsWith("application/json") && !contentType.startsWith("text/plain")) {
    return json({ ok: false, error: "Нужен JSON-запрос." }, 415, origin);
  }

  const declaredLength = Number(request.headers.get("Content-Length") || 0);
  if (declaredLength > MAX_BODY_BYTES) {
    return json({ ok: false, error: "Слишком большой запрос." }, 413, origin);
  }

  let payload: Record<string, unknown>;
  try {
    const raw = await request.text();
    if (new TextEncoder().encode(raw).length > MAX_BODY_BYTES) {
      return json({ ok: false, error: "Слишком большой запрос." }, 413, origin);
    }
    const parsed: unknown = JSON.parse(raw);
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) throw new Error("invalid");
    payload = parsed as Record<string, unknown>;
  } catch {
    return json({ ok: false, error: "Некорректный JSON." }, 400, origin);
  }

  const publicKey = payload.publicKey;
  const deviceType = payload.deviceType;
  const requestedPort = payload.endpointPort === undefined ? DEFAULT_PORT : Number(payload.endpointPort);

  if (!validKey(publicKey)) {
    return json({ ok: false, error: "Публичный ключ WireGuard имеет неверный формат." }, 400, origin);
  }
  if (typeof deviceType !== "string" || !ALLOWED_DEVICE_TYPES.has(deviceType)) {
    return json({ ok: false, error: "Неизвестный тип устройства." }, 400, origin);
  }
  if (payload.tosAccepted !== true) {
    return json({ ok: false, error: "Не подтверждено принятие условий Cloudflare." }, 400, origin);
  }
  if (!ALLOWED_PORTS.has(requestedPort)) {
    return json({ ok: false, error: "Выбранный порт не поддерживается." }, 400, origin);
  }

  // Этап 1: сервер NOVA регистрирует публичный ключ у Cloudflare.
  let upstream: Response;
  let rawResponse: string;
  try {
    upstream = await fetch(WARP_REGISTER_URL, {
      method: "POST",
      headers: {
        "Content-Type": "application/json; charset=UTF-8",
        "Accept": "application/json",
        "User-Agent": WARP_USER_AGENT,
        "CF-Client-Version": WARP_CLIENT_VERSION,
      },
      body: JSON.stringify({
        key: publicKey,
        install_id: "",
        fcm_token: "",
        warp_enabled: true,
        tos: new Date().toISOString(),
        type: deviceType === "Android" || deviceType === "iOS" ? deviceType : "PC",
        model: deviceType,
        locale: "ru_RU",
      }),
      signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS),
    });
    rawResponse = await upstream.text();
  } catch (error) {
    const timedOut = error instanceof Error &&
      (error.name === "TimeoutError" || error.name === "AbortError");
    return json({
      ok: false,
      code: timedOut ? "CLOUDFLARE_UPSTREAM_TIMEOUT" : "CLOUDFLARE_UPSTREAM_NETWORK",
      error: timedOut
        ? "Сервер NOVA не получил ответ Cloudflare за 20 секунд."
        : "Сервер NOVA не смог подключиться к API регистрации Cloudflare.",
    }, timedOut ? 504 : 502, origin);
  }

  let data: Record<string, unknown> | null = null;
  try {
    const parsed: unknown = JSON.parse(rawResponse);
    if (parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
      data = parsed as Record<string, unknown>;
    }
  } catch {
    // Handled below as an invalid upstream response.
  }

  if (!data) {
    return json({
      ok: false,
      code: "CLOUDFLARE_UPSTREAM_BAD_JSON",
      upstreamStatus: upstream.status,
      error: "Cloudflare вернул некорректный ответ (HTTP " + upstream.status + ").",
    }, upstream.status === 429 ? 429 : 502, origin);
  }

  const errors = Array.isArray(data.errors) ? data.errors : [];
  const firstError = errors[0] && typeof errors[0] === "object"
    ? (errors[0] as Record<string, unknown>).message
    : "";
  if (!upstream.ok || data.success === false) {
    return json({
      ok: false,
      code: upstream.status === 429 ? "CLOUDFLARE_RATE_LIMITED" : "CLOUDFLARE_REJECTED",
      upstreamStatus: upstream.status,
      error: "Cloudflare отклонил регистрацию: " +
        (firstError ? String(firstError).slice(0, 160) : "HTTP " + upstream.status),
    }, upstream.status === 429 ? 429 : 502, origin);
  }

  const result = data.result && typeof data.result === "object"
    ? data.result as Record<string, unknown>
    : data;
  const config = result.config && typeof result.config === "object"
    ? result.config as Record<string, unknown>
    : {};
  const iface = config.interface && typeof config.interface === "object"
    ? config.interface as Record<string, unknown>
    : {};
  const peer = Array.isArray(config.peers) && config.peers[0] && typeof config.peers[0] === "object"
    ? config.peers[0] as Record<string, unknown>
    : {};
  const addresses = iface.addresses && typeof iface.addresses === "object"
    ? iface.addresses as Record<string, unknown>
    : {};
  const endpointInfo = peer.endpoint;
  const endpointCandidates = typeof endpointInfo === "string"
    ? [endpointInfo]
    : endpointInfo && typeof endpointInfo === "object"
    ? Object.values(endpointInfo as Record<string, unknown>).filter((v) => typeof v === "string")
    : [];

  // Этап 2: проверяем endpoint, полученный от Cloudflare, и выбираем допустимый порт.
  const endpoint = endpointCandidates.map(parseEndpoint).find((item) => item !== null) ?? null;
  const ipv4 = String(addresses.v4 || "").split("/")[0];
  const peerKey = peer.public_key;
  if (!validKey(peerKey) || !validIPv4(ipv4) || !endpoint) {
    return json({ ok: false, error: "Cloudflare вернул неполные параметры WireGuard-профиля." }, 502, origin);
  }

  const v6 = addresses.v6 ? String(addresses.v6).split("/")[0] : "";
  if (v6 && !validIPv6(v6)) {
    return json({ ok: false, error: "Cloudflare вернул некорректный IPv6-адрес." }, 502, origin);
  }

  const advertisedPorts = endpointInfo && typeof endpointInfo === "object" &&
    Array.isArray((endpointInfo as Record<string, unknown>).ports)
    ? [...new Set(((endpointInfo as Record<string, unknown>).ports as unknown[])
      .map(Number).filter((port) => Number.isInteger(port) && ALLOWED_PORTS.has(port)))]
    : [];
  const availablePorts = advertisedPorts.length
    ? advertisedPorts
    : [endpoint.port];
  const selectedPort = availablePorts.includes(requestedPort)
    ? requestedPort
    : (availablePorts.includes(endpoint.port) ? endpoint.port : availablePorts[0]);

  // Этап 3: возвращаем только параметры для сборки .conf в браузере.
  return json({
    ok: true,
    addresses: { v4: addresses.v4, v6: addresses.v6 || null },
    peer: { publicKey: peerKey },
    endpoint: { host: endpoint.host, port: selectedPort, ports: availablePorts },
  }, 200, origin);
}

Deno.serve(async (request: Request) => {
  try {
    return await handle(request);
  } catch {
    return json({ ok: false, error: "Внутренняя ошибка API NOVA." }, 500, request.headers.get("Origin") || "");
  }
});
