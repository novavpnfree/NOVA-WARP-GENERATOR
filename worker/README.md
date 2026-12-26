# NOVA WARP Worker

Cloudflare Worker API for the NOVA WARP Generator.

## Routes

- \`GET /health\` returns a small status response.
- \`POST /api/register\` registers a device with the Cloudflare WARP client registration endpoint.

## Deploy

In Cloudflare Workers & Pages, open the Worker named \`nova-warp-generator-api\`, choose **Edit code**, replace the editor contents with \`index.js\`, and click **Deploy**.

The Worker must allow the GitHub Pages origin used by the site. The current allowed origin is \`https://novavpnfree.github.io\`.

Do not add a registration token or private WireGuard key to this Worker. The browser generates and keeps the private key.
