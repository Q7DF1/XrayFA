# 下载与快速上手

XrayFA 目前支持 **Android 9.0（API 28）及以上版本**。iOS 版本尚未正式发布。

## 获取安装包

| 渠道 | 特点 | 链接 |
| --- | --- | --- |
| **GitHub Releases** | 第一时间获取最新版本，提供分架构包与通用 APK | [GitHub Releases](https://github.com/Q7DF1/XrayFA/releases) |
| **F-Droid** | 开源社区可验证构建，可配合 F-Droid 客户端自动更新 | [F-Droid 页面](https://f-droid.org/packages/com.android.xrayfa/) |

::: tip 不知道选哪个 APK？
如果不确定手机 CPU 架构，直接选择 **universal（通用）APK** 即可；绝大多数近年来的 Android 手机使用 `arm64-v8a`。
:::

::: warning 切换渠道提醒
GitHub Releases 与 F-Droid 的安装包使用不同签名，直接覆盖安装可能失败。切换渠道前请先备份好配置和订阅链接，再卸载重装。
:::

## 4 步快速开始

1. **安装应用**：从 GitHub Releases 或 F-Droid 下载并安装 XrayFA。
2. **导入配置或订阅**：通过剪贴板、二维码、订阅链接或完整 Xray JSON 添加配置；新增订阅会自动在后台同步并展示流量与到期信息。
3. **选择配置**：在配置列表（Config）中点选想要使用的配置。
4. **开启连接**：回到首页（Home）点击连接按钮，首次启动按系统提示授予网络代理通道权限。

连接成功后，首页会实时显示上传/下载速率、连接地图与当前配置信息；需要时可在设置中按需调整路由分流与 DNS。

## 开启桌面小组件

为了避免打扰不需要小组件的用户，**桌面小组件（Home screen widget）**默认处于关闭状态：

1. 进入 **设置 → 通用（Settings → General）**，打开 **Home screen widget** 开关。
2. 长按手机桌面空白处，打开系统 **小组件（Widgets）**，找到并添加 **XrayFA**。
3. 拖动边框可调整小组件尺寸：紧凑模式提供快捷开关，展开模式可查看当前配置、连接时长与本次会话流量，点击“Switch”可直达配置列表。

::: info
关闭设置中的小组件开关会移除桌面上已有的小组件实例，如需恢复请重新开启并再次添加。
:::
