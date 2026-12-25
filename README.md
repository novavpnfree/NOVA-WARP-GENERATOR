# NOVA VPN for Android

NOVA VPN is an Android VPN client powered by sing-box 1.14.11.

## Current alpha: 0.5.0

- Android minimum: 7.0 (API 24)
- Target SDK: 35
- Universal APK ABIs: arm64-v8a, armeabi-v7a, x86_64, x86
- VPN API: Android VpnService
- Engine: sing-box / libbox 1.14.11

## Connection and validation

Automatic mode now samples up to 48 TCP profiles spread across the subscription rather than submitting every imported node to a large probe queue. It uses short TCP connection timeouts and a bounded scan window, then attempts a small number of candidates through sing-box.

The TCP check measures only whether a host and port respond to a TCP connection. It is not a real VPN ping and does not prove that proxy credentials are valid.

Manual connection skips this raw TCP prerequisite and lets sing-box attempt the selected profile directly. This matters for transports that may not be classified reliably by a generic socket test.

After the sing-box service reports that its core has started, the app marks the tunnel active. It then performs an optional HTTPS reachability check in the background. A failure or timeout of those probe endpoints does **not** disconnect the VPN. It only changes the diagnostic message. A running core does not guarantee that the remote server credentials or route are usable, so check actual websites too.

## Server management

- Search imported servers by name or protocol.
- Mark and unmark servers as favorites. Favorites are stored locally.
- Refresh the configured subscription.
- Supports VLESS, VMess, Trojan, Shadowsocks and Hysteria2 profiles when their transports are supported by the parser.
- Unsupported transports, including XHTTP/SplitHTTP, are skipped.

## Holiday mode

An optional Christmas mode can be toggled from the home screen. It adds animated falling snow, a seasonal red/green/gold connection button, and a gentle pulse. Animations pause when the app is backgrounded.

## Diagnostics

The optional diagnostic action checks HTTPS reachability, response time, and approximate throughput from a small download. This is an estimate only, not a full line-rate test.

## Default subscription

https://raw.githubusercontent.com/novavpnfree/Nova-vpn/main/happ.txt

## Build and testing

GitHub Actions assembles one universal debug APK for all four ABIs and verifies that each ABI contains libbox.so before publishing a prerelease.

CI checks compilation and packaging. It does not replace physical-device testing across Android versions, networks, and server providers.
