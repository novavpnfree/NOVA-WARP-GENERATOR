# NOVA WARP Worker

Cloudflare Worker API for NOVA WARP Generator.

## Routes

- `GET /health` — service status and API version.
- `POST /api/register` — registers a WireGuard public key with the consumer WARP registration API and returns only the connection parameters needed by the client.

## Deploy

In Cloudflare Dashboard, open **Workers & Pages → nova-warp-generator-api → Edit code**, replace the Worker source with this file, and click **Deploy**.

The Worker allows only this browser origin:

`https://novavpnfree.github.io`

Do not place private WireGuard keys, Cloudflare registration tokens, API tokens, or other secrets in the Worker response or GitHub Pages source.

The current registration endpoint and client version are internal Cloudflare client details and may change without notice.
