# NOVA VPN for Android

NOVA VPN is an Android VPN client powered by sing-box 1.14.11.

## Current alpha: 0.4.0

- Android minimum: 7.0 (API 24)
- Target SDK: 35
- Universal APK ABIs: arm64-v8a, armeabi-v7a, x86_64, x86
- VPN API: Android VpnService
- Engine: sing-box / libbox 1.14.11

## Connection modes

The home screen has two explicit actions:

- **Automatic selection** probes server endpoints in parallel, ranks responding TCP nodes by latency, and tries candidates until HTTPS internet access is verified through the VPN tunnel.
- **Manual connection** attempts the server currently selected in the server list.

Hysteria2 is not incorrectly evaluated with a TCP port probe because it uses UDP/QUIC. Such nodes are treated as UDP candidates and validated by the real VPN tunnel check.

## Server management

- Search imported servers by name or protocol.
- Mark and unmark individual servers as favorites. Favorites are stored locally on the device.
- Refresh the configured subscription and rebuild the server list.
- The app supports VLESS, VMess, Trojan, Shadowsocks and Hysteria2 profiles when their transport format is supported by the parser.

Unsupported transports, including XHTTP/SplitHTTP, are skipped and reported. Parsed servers are not guaranteed to be available or to have valid credentials.

## Diagnostics

The diagnostics action checks HTTPS reachability, measures HTTPS response time, and downloads a small test file to estimate throughput. When a VPN tunnel is active, the app process is included in the tunnel, so this check is intended to run through the VPN. The result is an estimate and not a replacement for a full speed test.

## Default subscription

https://raw.githubusercontent.com/novavpnfree/Nova-vpn/main/happ.txt

## Build and testing

GitHub Actions assembles one universal debug APK with all four supported native ABIs, verifies that each ABI contains libbox.so, uploads the APK artifact, and publishes a GitHub prerelease.

CI verifies compilation and APK packaging. It does not replace physical-device testing across Android versions, networks, server providers, and CPU architectures. A successful TCP response is not proof that proxy credentials or the full VPN tunnel work.

## Upstream engine

The libbox Android distribution is published at:
https://github.com/singbox-libbox/libbox-android

See the upstream repository for license and source information.
