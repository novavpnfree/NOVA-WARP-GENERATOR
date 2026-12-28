# NOVA WARP GENERATOR — Android + Windows

Flutter application for Cloudflare WARP profile registration and WireGuard / AmneziaWG-compatible export.

## Architecture
- Shared Flutter UI for Android and Windows.
- X25519 keypair is generated locally.
- Only the public key is sent directly to Cloudflare registration.
- The private key stays on-device and is inserted into the exported profile locally.
- No NOVA backend, VPS, Deno Deploy, Worker, or API key is required.
- Android uses the system share sheet; Windows uses the Save File dialog.

## Build
Install Flutter stable and the Android SDK / Visual Studio Desktop development with C++ workload.

    cd apps/nova-warp-generator
    flutter pub get
    flutter create . --org com.novavpnfree --project-name nova_warp_generator --platforms android,windows
    flutter build apk --release
    flutter build windows --release

APK output: build/app/outputs/flutter-apk/app-release.apk
Windows output: build/windows/x64/runner/Release/

## Important protocol limits
Cloudflare's consumer registration endpoint is undocumented and may change or rate-limit requests. AWG export uses compatibility mode for a standard WireGuard server: client-side junk packets are enabled, while server-side masking is disabled. It does not turn Cloudflare's WARP edge into an AmneziaWG server.

WARP uses a per-registration routing tag (client_id) in its WireGuard packet header. Standard config files have no portable field for this tag, and support varies between clients. Successful file generation does not guarantee every third-party client will connect.

Exported profiles contain a private key. Keep them private.
