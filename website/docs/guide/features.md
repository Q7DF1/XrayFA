# Features & Supported Protocols

XrayFA pairs the power of **Xray-core** with a clean, native-feeling **Compose Multiplatform (Material 3)** interface.

## Core Capabilities

- **Profiles & Subscriptions**: Import standard share links (automatically stripping legacy `allowInsecure` flags for safer defaults), manage multiple subscriptions with non-blocking background updates and status notices, and view traffic usage bars, expiry dates, provider announcements, website/support links, custom subscription User-Agent, and an active usage ring on the bottom navigation bar.
- **Flexible Import Formats**: Clipboard import, QR code scanning, and complete custom Xray JSON configurations.
- **Connection & Traffic Overview**: Home screen with offline connection map, live upload/download throughput, latency checks, and connection status.
- **Routing & DNS Control**: Customize routing rules, DNS servers, and network options to fit your environment.
- **Profile Sharing**: Export and share standard profiles via share links or QR codes.
- **Android Platform Integration**:
  - Resizable home-screen connection widget
  - Per-app proxy rules
  - LAN SOCKS5 proxy sharing
  - Boot auto-start & optional hiding from recent tasks
  - Live update status notification & built-in log viewer

::: info Full Xray JSON Limitations
When using complete custom Xray JSON configurations, share-link export, latency testing, and some traffic statistics have limitations.
:::

## Supported Protocols & Transports

Support for specific protocol fields depends on the current parsers and bundled Xray-core version.

| Category | Supported |
| --- | --- |
| **Proxy Protocols** | `VLESS`, `VMess`, `Shadowsocks`, `Trojan`, `Hysteria2`, `SOCKS`, `HTTP` |
| **Network Transports** | `RAW (TCP)`, `XHTTP`, `WebSocket (WS)`, `gRPC`, `HTTPUpgrade`, `KCP`, `XDRIVE (VLESS)` |

## Architecture at a Glance

XrayFA is built on a modern, open-source Kotlin Multiplatform stack:

- **Core Engine**: [Xray-core](https://github.com/XTLS/Xray-core) via [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite)
- **TUN Forwarding**: [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel)
- **UI & Shared Logic**: Kotlin Multiplatform, Compose Multiplatform (Material 3), Decompose, Koin, Room Multiplatform

Want to build from source or contribute? Check the [GitHub repository](https://github.com/Q7DF1/XrayFA).
