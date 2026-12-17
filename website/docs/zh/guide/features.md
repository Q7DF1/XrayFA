# 功能与支持协议

XrayFA 将 **Xray-core** 的强大内核能力与 **Compose Multiplatform（Material 3）** 的现代交互体验相结合，兼顾易用性与可定制性。

## 核心功能亮点

- **配置与订阅管理**：集中管理多个订阅源，支持后台异步更新、流量与到期可视化、服务商公告及自定义 User-Agent，并可按分组或收藏快速筛选。
- **多种导入方式**：剪贴板快速导入、扫描二维码，以及完整自定义 Xray JSON 配置。
- **连接状态与实时监控**：首页集成离线连接地图、实时代理状态、上传/下载速率曲线与延迟测试。
- **路由与 DNS 设置**：按需调整代理分流规则、DNS 及网络选项。
- **便捷配置分享**：普通配置支持一键生成链接或二维码分享。
- **深度 Android 系统集成**：
  - 可缩放桌面连接小组件
  - 分应用代理（Per-app proxy）
  - 局域网 SOCKS5 代理共享
  - 开机自启与“从最近任务隐藏”
  - 状态栏实时通知与内置日志查看

::: info 关于完整 Xray JSON 配置
导入完整自定义 Xray JSON 时，链接分享、延迟测试以及部分流量统计能力会存在一定限制。
:::

## 支持的协议与传输方式

具体协议字段支持情况以当前解析器及仓库所使用的 Xray-core 版本为准。

| 类别 | 支持列表 |
| --- | --- |
| **代理协议** | `VLESS`、`VMess`、`Shadowsocks`、`Trojan`、`Hysteria2`、`SOCKS`、`HTTP` |
| **网络传输** | `RAW (TCP)`、`XHTTP`、`WebSocket (WS)`、`gRPC`、`HTTPUpgrade`、`KCP`、`XDRIVE (VLESS)` |

## 开源架构简览

- **代理内核**：[Xray-core](https://github.com/XTLS/Xray-core) + [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite)
- **TUN 转发**：[hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel)
- **应用底座**：Kotlin Multiplatform、Compose Multiplatform（Material 3）、Decompose、Koin、Room Multiplatform

如需从源码自行构建或参与代码/翻译贡献，请访问 [GitHub 仓库](https://github.com/Q7DF1/XrayFA)。
