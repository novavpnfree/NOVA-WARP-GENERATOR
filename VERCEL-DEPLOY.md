# NOVA WARP — Vercel deployment

This branch switches the browser API calls from the old workers.dev address to same-origin Vercel Functions.

## Included

- index.html — existing NOVA WARP interface; API requests now use window.location.origin.
- api/health.js — GET health check returning API version 2.2.0.
- api/register.js — POST WARP registration endpoint. The WireGuard private key remains in the browser; only the public key is sent to the function.
- vercel.json — rewrites /health to /api/health.

## Deploy

1. Open https://vercel.com/new and import the GitHub repository novavpnfree/NOVA-WARP-GENERATOR.
2. Select the branch vercel-serverless-production.
3. Set Framework Preset to Other.
4. Set Root Directory to ./ (repository root).
5. Leave Build Command and Output Directory empty; Vercel will detect api/*.js as Functions and serve the static files from the repository root.
6. Deploy.

## Verify

Open https://YOUR-PROJECT.vercel.app/health. The response should be JSON with ok=true and version=2.2.0.

Then open the Vercel site, hard-refresh it, run the API check, and test creating one configuration.

## Important

GitHub Pages only serves static files and cannot run the registration endpoint as a server-side function. Therefore this branch must be deployed on a serverless host such as Vercel; simply changing the GitHub Pages files will not create a backend.

The hosting dependency on Cloudflare Workers / workers.dev is removed. The registration function still calls Cloudflare's WARP registration API because that API is the provider that issues WARP registration parameters.