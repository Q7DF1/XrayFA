# Third-Party Licenses and Notices

XrayFA itself is licensed under the [Apache License, Version 2.0](LICENSE).
Binary distributions of XrayFA (such as Android APKs from GitHub Releases, F-Droid, or Google Play) include or link against the third-party open-source components and data assets listed below, each of which remains governed by its own license.

Full texts for the primary licenses bundled with this project are stored in [`LICENSES/`](LICENSES/) and packaged inside the application for offline viewing under **Settings → About → Open source licenses**:

- [Apache-2.0](LICENSES/Apache-2.0.txt)
- [GNU LGPL v3.0](LICENSES/LGPL-3.0-only.txt)
- [GNU GPL v3.0](LICENSES/GPL-3.0-only.txt)
- [Mozilla Public License 2.0](LICENSES/MPL-2.0.txt)

---

## Native Core, Submodules, and Data Assets

| Component | License | Source / Upstream | Notes |
| --- | --- | --- | --- |
| **AndroidLibXrayLite** | LGPL-3.0 | https://github.com/2dust/AndroidLibXrayLite | Git submodule (`AndroidLibXrayLite/`). Compiled to `libv2ray.aar` (`libgojni.so`). See LGPL-3.0 notice below. |
| **Xray-core** | MPL-2.0 | https://github.com/XTLS/Xray-core | Go dependency inside `AndroidLibXrayLite`. |
| **hev-socks5-tunnel** | MIT | https://github.com/heiher/hev-socks5-tunnel | Git submodule (`tun2socks/src/main/jni/hev-socks5-tunnel/`). Includes `hev-task-system` (MIT) and `yaml` (MIT). |
| **lwIP** | BSD-3-Clause | https://savannah.nongnu.org/projects/lwip/ | Embedded inside `hev-socks5-tunnel/third-part/lwip`. |
| **v2ray-rules-dat** (`geoip.dat`, `geosite.dat`) | GPL-3.0 | https://github.com/Loyalsoldier/v2ray-rules-dat | Bundled into `libv2ray.aar` assets during release builds (`scripts/fdroid.sh`) and optionally updated at runtime. |
| **v2fly/geoip** (runtime update source) | CC BY-SA 4.0 | https://github.com/v2fly/geoip | Optional runtime update source for `geoip.dat`. |
| **MaxMind GeoLite2 Data** | CC BY-SA 4.0 / GeoLite2 EULA | https://www.maxmind.com | This product includes or may download GeoLite2 data created by MaxMind, available from https://www.maxmind.com. |
| **Go Mobile `ref.h`** | BSD-3-Clause | https://cs.opensource.google/go/x/mobile | `core/native-bridge/src/nativeInterop/cinterop/headers/ref.h` (Copyright 2015 The Go Authors). |
| **Natural Earth (1:110m land)** | Public Domain | https://www.naturalearthdata.com/ | Simplified coastline polygons in `NaturalEarthLand.kt`. |

> **Note on `hev-socks5-tunnel/third-part/wintun`**: The `hev-socks5-tunnel` submodule contains a `third-part/wintun` directory for Windows builds. It is **not** compiled, linked, or packaged into XrayFA Android or iOS builds.

---

## LGPL-3.0 Compliance Notice (`AndroidLibXrayLite`)

XrayFA uses **AndroidLibXrayLite**, which is licensed under the **GNU Lesser General Public License, Version 3 (LGPL-3.0)**.

In accordance with Section 4 of the LGPL-3.0:
1. Copies of both the [GNU LGPL v3.0](LICENSES/LGPL-3.0-only.txt) and the [GNU GPL v3.0](LICENSES/GPL-3.0-only.txt) are included in this repository and inside the application package.
2. XrayFA is fully open source. You may inspect, modify, rebuild, and relink a modified version of `AndroidLibXrayLite` with XrayFA using the repository source and build scripts:
   ```bash
   git clone --recursive https://github.com/Q7DF1/XrayFA.git
   cd XrayFA
   bash scripts/fdroid.sh prebuild
   bash scripts/fdroid.sh bind
   ./gradlew :androidApp:assembleRelease
   ```
3. You may also obtain the unmodified upstream source of `AndroidLibXrayLite` from https://github.com/2dust/AndroidLibXrayLite (the exact commit is pinned via Git submodule) and `Xray-core` from https://github.com/XTLS/Xray-core (pinned in `AndroidLibXrayLite/go.mod`).

---

## Kotlin, Android, and Multiplatform Libraries

| Library / Project | License | Upstream |
| --- | --- | --- |
| **AndroidX** (Core, AppCompat, Activity, Lifecycle, CameraX, Room, DataStore, Navigation 3, AppFunctions, SQLite) | Apache-2.0 | https://source.android.com |
| **Jetpack Compose & Material Components for Android** | Apache-2.0 | https://developer.android.com/jetpack/compose |
| **Kotlin**, **kotlinx.coroutines**, **kotlinx.serialization**, **Compose Multiplatform**, **Ktor** | Apache-2.0 | https://github.com/JetBrains |
| **Koin** | Apache-2.0 | https://github.com/InsertKoinIO/koin |
| **Decompose** & **Essenty** | Apache-2.0 | https://github.com/arkivanov/Decompose |
| **OkHttp** | Apache-2.0 | https://github.com/square/okhttp |
| **Gson** | Apache-2.0 | https://github.com/google/gson |
| **Guava** | Apache-2.0 | https://github.com/google/guava |
| **ZXing** (`com.google.zxing:core`) | Apache-2.0 | https://github.com/zxing/zxing |
| **kyant0/Backdrop** & **kyant0/Shapes** | Apache-2.0 | https://github.com/Kyant0 |
| **qrcode-kotlin** (iOS target) | MIT | https://github.com/g0dkar/qrcode-kotlin |
| **javax.annotation-api** (if present on classpath) | CDDL-1.0 / GPL-2.0 with Classpath Exception | https://github.com/javaee/javax.annotation |
| **LeakCanary** (debug builds only) | Apache-2.0 | https://github.com/square/leakcanary |
| **JUnit 4** (tests only) | EPL-1.0 | https://junit.org/junit4/ |

Go transitive dependencies compiled into `AndroidLibXrayLite` are pinned in [`AndroidLibXrayLite/go.mod`](AndroidLibXrayLite/go.mod) and retain their respective open-source licenses (predominantly BSD, MIT, Apache-2.0, MPL-2.0, and LGPL-3.0).
