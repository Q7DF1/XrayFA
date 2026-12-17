# Download & Quick Start

XrayFA is currently available for **Android 9.0 (API 28) and later**. iOS has not been officially released yet.

## Download Channels

| Channel | Best for | Link |
| --- | --- | --- |
| **GitHub Releases** | Latest builds immediately on release, multiple ABI splits or universal APK | [GitHub Releases](https://github.com/Q7DF1/XrayFA/releases) |
| **F-Droid** | Verifiable open-source builds and automatic updates via the F-Droid client | [F-Droid Package](https://f-droid.org/packages/com.android.xrayfa/) |

::: tip Which APK should I choose?
If you are unsure of your device's CPU architecture, choose the **universal APK** (most modern Android phones use `arm64-v8a`).
:::

::: warning Switching installation channels
Packages from GitHub Releases and F-Droid use different signing keys. Switching between channels may require uninstalling the existing app first — back up your profiles and subscription URLs before switching.
:::

## Quick Start in 4 Steps

1. **Install XrayFA** from GitHub Releases or F-Droid.
2. **Import your profiles or subscription** from Config or Subscription via clipboard, QR code, subscription URL, or full Xray JSON. Newly added subscriptions save immediately and refresh in the background with status notices, showing traffic usage, expiry, announcements, and provider links on each card.
3. **Select a profile** from the configuration list.
4. **Start the connection** on the Home screen and grant the Android system network tunnel permission prompt on first use.

Once connected, you can view live upload/download speeds, active profile details, and latency directly on Home, or fine-tune routing and DNS in Settings.

## Enable the Home Screen Widget

The **Home screen widget** option is disabled by default so the system widget picker stays tidy unless you want it.

1. Open **Settings → General** in XrayFA and turn on **Home screen widget**.
2. Long-press your Android home screen, open **Widgets**, and add **XrayFA**.
3. Resize the widget to switch between a compact toggle and an expanded connection card showing the current profile, duration, and session traffic.

::: info
Disabling **Home screen widget** in Settings removes existing widget instances; re-enable the toggle and add the widget again if needed.
:::
