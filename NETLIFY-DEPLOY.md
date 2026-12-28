# NOVA WARP — Netlify deployment

This branch replaces the old browser-to-workers.dev connection with same-origin Netlify Functions.

## What changed

- index.html uses the current site origin for API calls. The browser requests /health and /api/register from the site itself.
- netlify/functions/health.js provides the /health response with API version 2.2.0.
- netlify/functions/register.js performs WARP registration server-side and returns only the configuration fields required by the existing UI.
- netlify.toml builds the static site into dist/, keeps function source outside the publish directory, and rewrites /health and /api/register to their functions.

The browser generates the WireGuard key pair locally. The private key is not sent to the function; only the public key is submitted.

## Deploy from GitHub

1. In Netlify, import the existing repository novavpnfree/NOVA-WARP-GENERATOR.
2. Select branch netlify-serverless-production.
3. Use the repository root as the base directory.
4. Keep the build settings from netlify.toml. The build command and publish directory are already specified there.
5. Deploy the site.

Netlify Functions are built from netlify/functions. The functions directory is deliberately outside dist/ so function source is not published as static files.

## Verify after deployment

Open https://YOUR-NETLIFY-SITE.netlify.app/health.

Expected response:

{ "ok": true, "service": "NOVA WARP GENERATOR API", "version": "2.2.0" }

Then open the site on its Netlify domain and test the API check and one registration.

## Important

This removes the Cloudflare Worker hosting dependency. Because the product is Cloudflare WARP, the server-side registration function still calls Cloudflare's WARP registration API. No API token or private WireGuard key is embedded in the public site.