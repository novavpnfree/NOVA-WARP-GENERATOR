# NOVA VPN for Android

NOVA VPN is an Android VPN client powered by sing-box 1.14.11.

## Current alpha: 0.6.0

- Minimum Android: 7.0 (API 24)
- Target SDK: 35
- Universal APK ABIs: arm64-v8a, armeabi-v7a, x86_64, x86
- VPN API: Android VpnService
- Engine: sing-box / libbox 1.14.11

## Connection and automatic recovery

- Automatic mode samples up to 48 TCP profiles across the subscription and uses a bounded scan window. The TCP test only measures whether a host and port accept a TCP connection; it is not a real VPN ping and does not validate proxy credentials.
- Manual connection skips the raw TCP prerequisite and starts the selected profile directly.
- Both automatic and manual connections pass an ordered list of alternate nodes to the VPN service. If the tunnel loses general internet access or Telegram HTTPS endpoints stop responding in two consecutive health rounds, the app attempts the next reserve node.
- Health checks run endpoint requests concurrently with a bounded total wait. Automatic switching is paused when Android reports that the device has no validated underlying Wi-Fi/mobile network.
- When no reserve nodes are available, the app cannot switch to another server.

## Telegram check limitations

The monitor checks general HTTPS reachability and Telegram web/API domains. This is a useful signal that a selected server may reach Telegram-related infrastructure, but it is **not** a direct MTProto test and cannot guarantee that every Telegram app session, data centre, call, or media transfer works. Telegram may also be reachable in a browser while a particular Telegram client connection is not.

## Server management

- Search imported servers by name or protocol.
- Mark and unmark servers as favorites. Favorites are stored locally.
- Refresh the configured subscription.
- Supports VLESS, VMess, Trojan, Shadowsocks and Hysteria2 profiles when their transports are supported by the parser.
- Unsupported transports, including XHTTP/SplitHTTP, are skipped.

## Privacy and local data

- The app does not require an account or payment profile in this alpha build.
- Imported server profiles, favorites and the custom subscription URL are stored locally in app preferences.
- A local-data control can clear the saved server list, favorites and custom subscription URL while disconnected.
- Diagnostic reports are copied to the clipboard only after the user presses the copy button.
- This alpha has no app-side user analytics or account backend. The VPN provider and subscription source can still observe traffic and connection metadata according to their own policies.

## Holiday mode

The optional Christmas mode adds animated falling snow, a seasonal red/green/gold connection button and a gentle pulse. It is enabled by default and can be toggled from the home screen. Animations pause when the app is backgrounded.

## Diagnostics

The diagnostic action checks HTTPS reachability, Telegram web/API domains, response time and approximate throughput from a small download. The estimate is not a full line-rate speed test.

## Default subscription

https://raw.githubusercontent.com/novavpnfree/Nova-vpn/main/happ.txt

## Product roadmap

See [FEATURE_ROADMAP_RU.md](FEATURE_ROADMAP_RU.md) for the proposed feature set, implementation stages, retention priorities and infrastructure dependencies.

## Build and testing

GitHub Actions assembles a universal debug APK for all four ABIs and verifies that each ABI contains libbox.so before publishing a prerelease.

CI checks compilation and packaging. It does not replace physical-device testing across Android versions, operators, Wi-Fi networks, and real Telegram client sessions.
