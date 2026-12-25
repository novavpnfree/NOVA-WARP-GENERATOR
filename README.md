# NOVA VPN for Android

NOVA VPN is an Android VPN client built on the sing-box 1.14.11 engine.

## Current alpha build

- Android minimum: 7.0 (API 24)
- Build target: Android API 35
- Current packaged ABI: `arm64-v8a`
- VPN API: Android `VpnService`
- Engine: [sing-box / libbox 1.14.11](https://github.com/singbox-libbox/libbox-android/releases/tag/1.14.11)

## Subscription

The application downloads the configured subscription URL and parses supported URI links:
- VLESS (TCP, WebSocket, gRPC, HTTP/2, HTTPUpgrade; TLS and Reality)
- VMess (TCP, WebSocket, gRPC, HTTP/2, HTTPUpgrade; TLS)
- Trojan (supported transports and TLS)
- Shadowsocks
- Hysteria2

Unsupported transports and malformed links are skipped and counted in the interface. In particular, XHTTP/SplitHTTP links are not yet supported by this alpha parser. A parsed node is not a guarantee that the remote server is online or that its credentials remain valid.

Default subscription:
`https://raw.githubusercontent.com/novavpnfree/Nova-vpn/main/happ.txt`

## Build

GitHub Actions builds the debug APK, packages the sing-box native library for arm64, and publishes the alpha APK as a GitHub prerelease on pushes to `main`.

The current alpha is not yet device-certified. CI confirms compilation and APK packaging; it does not prove that every subscription node is reachable or that traffic has been tested on a physical device.

## License and notices

The libbox Android distribution is GPL-3.0. See the upstream project for its license and corresponding source:
https://github.com/singbox-libbox/libbox-android
