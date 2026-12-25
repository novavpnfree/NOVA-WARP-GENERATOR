# NOVA VPN for Android

NOVA VPN is an Android VPN client powered by sing-box 1.14.11.

## Current alpha

- Android minimum: 7.0 (API 24)
- Target SDK: 35
- Universal APK ABIs: `arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`
- VPN API: Android `VpnService`
- Engine: sing-box / libbox 1.14.11

## Smart server selection

The default connection mode probes server TCP endpoints in parallel and ranks the responding nodes by measured connection latency. NOVA then tries the fastest candidates and checks HTTPS internet access through the established VPN tunnel. If a candidate does not provide working internet access, the app disconnects it and tries the next candidate.

A responding TCP port alone does not mean the proxy credentials or tunnel are valid. The final HTTPS-through-tunnel check is used as the working-connection test. Results can still vary with server load and network conditions.

Manual server selection is also available.

## Subscription formats

The app downloads the configured subscription URL and parses:
- VLESS (TCP, WebSocket, gRPC, HTTP/2, HTTPUpgrade; TLS and Reality)
- VMess (TCP, WebSocket, gRPC, HTTP/2, HTTPUpgrade; TLS)
- Trojan (supported transports and TLS)
- Shadowsocks
- Hysteria2

Unsupported transports, including XHTTP/SplitHTTP, are skipped and reported. Parsed servers are not guaranteed to be available or to have valid credentials.

Default subscription:
`https://raw.githubusercontent.com/novavpnfree/Nova-vpn/main/happ.txt`

## Build

GitHub Actions assembles one universal debug APK with all four supported native ABIs, verifies that each ABI contains `libbox.so`, uploads the APK artifact, and publishes a GitHub prerelease.

CI verifies compilation and APK packaging. It does not replace physical-device testing across different Android versions and CPU architectures.

## Upstream engine

The libbox Android distribution is published at:
https://github.com/singbox-libbox/libbox-android

See the upstream repository for license and source information.
