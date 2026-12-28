# NOVA WARP GENERATOR — Android + Windows

Flutter application for generating Cloudflare WARP configuration files locally.

## Supported exports

- **WireGuard** — standard Cloudflare WARP configuration.
- **AmneziaWG 3.1 compatible profile** — imports into an AmneziaWG client, but all AWG obfuscation parameters are disabled.

### Important AWG limitation

Cloudflare WARP registration returns a standard WireGuard peer. AmneziaWG obfuscation requires server-side protocol support and matching server parameters for the relevant mechanisms. The AmneziaWG export therefore sets the legacy AWG obfuscation fields to their disabled values (Jc/Jmin/Jmax/S1-S4 = 0, H1-H4 = 1-4). It is a compatibility export, **not an obfuscated AmneziaWG tunnel**.

Do not change those values expecting WARP to start supporting AWG. Non-matching client/server transport parameters can prevent a handshake.

## Privacy model

1. The X25519 key pair is generated on the device.
2. Only the public key is sent directly from the app to Cloudflare's WARP registration endpoint.
3. The private key is used locally to assemble the exported .conf files.
4. No NOVA backend, account, or hosting service is required for registration.

Exported .conf files contain the private key. Keep them private.

## Important API limitation

Registration uses Cloudflare's internal consumer WARP endpoint (api.cloudflareclient.com/v0a4005/reg). It is not a stable, documented public API. Cloudflare can change, rate-limit, or reject this endpoint without notice. A successful build does not guarantee that a new WARP registration will always be accepted.

## Build

The GitHub Actions workflow at .github/workflows/build-native-app.yml generates the Android and Windows platform folders with Flutter, runs formatting/analyzer/tests, then builds:

- Android release APK
- Windows x64 Release package (ZIP containing the EXE and required runtime files)

Artifacts are attached to the workflow run. The Windows executable must stay together with its accompanying DLLs and data folder.
