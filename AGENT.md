# AGENT.md

> Context and conventions for AI coding assistants working in **XrayFA**. Humans start with `README.md`. Keep this file in the same PR as any change that affects build, modules, versions, CI, or conventions (see §11).

---

## 1. Project Overview

**XrayFA** is a **Kotlin Multiplatform VPN/proxy client** for **Android and iOS**, built on [Xray-core](https://github.com/XTLS/Xray-core). Protocols: VLESS, VMess, Shadowsocks, Trojan, SOCKS, HTTP, Hysteria2, and others.

- **UI**: Compose Multiplatform shared `RootContent` (Decompose Config\|Home pager + overlays). Android supplies `AndroidPlatformRootHooks`; iOS supplies `IosPlatformRootHooks` (in-development placeholders for remaining gaps — see `docs/IOS_STUBS.md`).
- **Logic**: Decompose components + Koin 4.0.1 (not Dagger)
- **Data**: Room KMP + DataStore KMP; repositories in `:core:data`
- **VPN**: Android `VpnService`; iOS Network Extension (`NEPacketTunnelProvider`)
- **Core**: Go + gomobile → `libv2ray.aar` / `LibXrayLite.xcframework`
- **TUN**: C `hev-socks5-tunnel` (Android JNI; iOS xcframework)
- **Distribution**: GitHub Releases, F-Droid (`com.android.xrayfa`). Google Play is not planned (`APPLICATION_ID_PLAY` kept but unused)
- **License**: Apache-2.0
- **Version**: `VERSION_NAME` / `VERSION_CODE` in `gradle.properties` (currently 1.7.1 / 35)

Product rule: **Android is the reference; iOS aligns to Android.** Do not add a second parallel implementation of a screen.

**KMP migration is complete.** New features go in `:shared` + `PlatformRootHooks` only. Track remaining iOS gaps in `docs/IOS_STUBS.md`.

---

## 2. Prerequisites

| Tool | Source of truth |
|------|-----------------|
| JDK | 11 bytecode / **17** to run Gradle (CI uses Temurin 17) |
| Android SDK | compileSdk **36**, minSdk **28**, targetSdk **36** |
| NDK | **28.2.13676358** (CI: r28c) for `:tun2socks` |
| Go | `AndroidLibXrayLite/go.mod` |
| gomobile / gobind | `go install golang.org/x/mobile/cmd/{gomobile,gobind}@latest` |
| Gradle | Wrapper **8.11.1** — always `./gradlew` |
| Xcode | Needed for `iosApp` / Network Extension |

Catalog versions live **only** in `gradle/libs.versions.toml` (Kotlin **2.1.10**, KSP **2.1.10-1.0.31**, AGP **8.10.0**, Compose BOM **2026.03.00**, CMP **1.7.3**, Room **2.7.0**, Koin **4.0.1**, Decompose **3.2.2**). Do not hardcode versions in `build.gradle.kts` (LeakCanary in `:androidApp` debug is the listed exception).

---

## 3. Build & Run

### 3.1 Clone

```bash
git clone --recursive <repo-url>
cd XrayFA
git submodule update --init --recursive   # if already cloned
```

Submodules at the current pinned revision: `AndroidLibXrayLite/` (Xray-core gomobile, `v26.10.21`) and `tun2socks/src/main/jni/hev-socks5-tunnel/` (`2.19.3`). Their recursive dependencies remain pinned by the submodule gitlinks.

### 3.2 Android native core (`libv2ray.aar`)

`:androidApp` needs `androidApp/libs/libv2ray.aar` (gitignored). Generate once:

```bash
./gradlew copyXrayLib
# or: cd AndroidLibXrayLite && gomobile bind … && cp libv2ray.aar ../androidApp/libs/
```

`preBuild` does **not** depend on `copyXrayLib` (intentional).

F-Droid / GitHub Release native prep is `scripts/fdroid.sh` (`prebuild` then `bind`). The fdroiddata recipe in `fdroid/builds.yml` only calls that script — geo files, Go bootstrap, gomobile, and ABI pinning live here, not in fdroiddata.

### 3.3 iOS native core (`LibXrayLite.xcframework`)

Required before `:shared` / `:core:native-bridge` iOS compile:

```bash
./scripts/build_libxray_ios.sh
```

Output: `AndroidLibXrayLite/LibXrayLite.xcframework` (gitignored). CI caches it in `ios-shared.yml`.

The iOS host weak-links UIKit in `iosApp/iosApp.xcconfig`: Kotlin/Native class imports otherwise prevent pre-iOS-26 launch before runtime availability guards execute. Keep iOS 26 API calls behind version checks.

### 3.4 Gradle

```bash
./gradlew assembleDebug
./gradlew assembleRelease          # minify + shrink; unsigned if no keystore
./gradlew :androidApp:compileDebugKotlin
./gradlew :shared:compileAndroidMain
```

KMP `iosArm64` / `iosSimulatorArm64` / `iosX64` targets are registered by default **only on Apple Silicon macOS** (Linux / F-Droid / Intel Mac skip Kotlin/Native). Force with `-PenableIosTargets=true|false` (Xcode and iOS CI pass `-PenableIosTargets=true`).

- Signing: `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD` + `androidApp/xrayfa.jks`
- Override applicationId with `-PAPPLICATION_ID=`
- Debug APK is **debuggable**, no R8, and includes **LeakCanary** — expect jank vs release

### Optional Linux configuration CLI

Linux CLI is opt-in: `./gradlew -PenableLinuxCli=true :linux:cli:linkReleaseExecutableLinuxX64`.
The Native executable at `linux/cli/build/bin/linuxX64/releaseExecutable/xrayfa.kexe`
implements `add`, `ls`, `rm`, `clear`, `check`, `logs`, `doctor`, `run`, `stop`, and `recover`.
Its Linux adapter depends only on `:common` and `:domain`; POSIX and pure-Kotlin
SHA-256/MD5 (no OpenSSL or `libcrypt` runtime dependency; `--as-needed` link)
support glibc x86-64 Linux distributions from Ubuntu 18.04+ onward. Without the
flag, Linux targets/module are absent.
A JVM test target in `:linux:cli` runs CLI-only pure models without mobile or
POSIX dependencies: `./gradlew -PenableLinuxCli=true :linux:cli:jvmTest`.
On Linux, `:linux:cli:linuxX64Test` adds temporary-file adapter checks; neither
suite executes a core or changes networking. The `linux-cli-model-tests` CI job
runs both. Linux cross-compilation on macOS does not establish runtime support.

`check` validates private SOCKS5 or `--tun` JSON (`--port` default 10808, optional
`--http-port`). `run` supervises an unprivileged loopback SOCKS5 listener (and
optional local HTTP proxy). Generated configs default to `--routing route`,
building on `:domain` `AppRoutingBuilder.buildRoutingObject` with
private-network bypass (`geoip:private`/`geosite:private`), ad-first blocking,
route-only `sniffing` on loopback/TUN inbounds, `sockopt.domainStrategy` on
`direct`, and split DNS (`tcp://1.1.1.1` default, `223.5.5.5` with
`skipFallback: true` for CN, and `localhost` with `finalQuery: true` for private
domains in SOCKS5 only). Route mode requires readable `geoip.dat` and
`geosite.dat` (beside the core, via `--assets DIR`, or unprivileged system
fallbacks); `--routing global` keeps proxy-only routing without geo files, and
imported JSON in SOCKS5 mode keeps its own routing and `sniffing`. `doctor`
reports core availability and `routingAssetsReady` (`doctor --tun` probes TUN
host readiness). Explicit `run --tun` requires root and additionally takes over
IPv4 routing/DNS; `stop`/`recover` stop or restore current and legacy TUN
sessions. TUN network mutation tests must run in disposable VMs. `clear` backs up
and clears current and legacy stores explicitly; `rm ID` deletes a single node
while preserving `nextId`. Pure tests and SOCKS5 acceptance use synthetic fixtures
and isolated profiles; never publish operator credentials or raw machine-specific
reports.

The CLI imports links or JSON files through `add FILE`, including complete
XDRIVE storage settings, and prefers an adjacent native `xray` executable.
When launched from a caller-owned non-system directory (and `XRAYFA_HOME` is
unset), private data and logs are stored beside the executable in
`<exe_dir>/.xrayfa/` (`0700`/`0600`); system installs fall back to
`~/.local/share/xrayfa` and `~/.local/state/xrayfa/logs`.
Keep CLI paths, storage, process supervision and configuration composition
separate. Never automatically merge conflicting node stores.
Do not change mobile parsers/defaults/native dependencies to accommodate this
CLI; review cross-platform proposals separately.

### 3.5 Windows

`:tun2socks` runs `fix_headers.bat` before native `preBuild`. Run it in the repo root if header includes fail.

---

## 4. Testing

```bash
./gradlew :common:testAndroidHostTest
./gradlew :domain:testAndroidHostTest          # parser goldens + kotlinx JSON + Agent catalog
./gradlew :core:datastore:testAndroidHostTest
./gradlew :domain:iosX64Test                   # Native stand-in on Intel Macs
./gradlew :domain:iosSimulatorArm64Test        # Apple Silicon simulator
./gradlew test                                 # JVM/Android unit tests (needs aar for some modules)
```

- Shared business logic belongs in **`commonTest`**, not `androidHostTest`. Gson parity stays on Android (Gson is JVM-only).
- Parser / config goldens: `domain/src/commonTest/kotlin/com/android/xrayfa/parser/` (`ProtocolParserGoldenTest`, `AbstractConfigParserGoldenTest`).
- Agent catalog: `domain/src/commonTest/kotlin/com/android/xrayfa/agent/XrayAgentCatalogTest.kt` (node/subscription summaries must not leak URLs or node JSON).
- Native delay mapping: `core/native-bridge/.../DecodeNativeDelayMsTest.kt`.
- GeoLite country flags: `common/src/commonTest/.../CountryFlagEmojiTest.kt`, `GeoIpCountryDisplayTest.kt`, `MmdbCountryLookupTest.kt` (MaxMind `GeoIP2-Country-Test.mmdb` fixture in `androidHostTest/resources`).
- City map: `common/src/commonTest/.../MmdbCityLookupTest.kt` covers coordinates, localization, IPv4/IPv6, missing records and invalid databases; Android `MmdbCityFixtureTest` uses the official MaxMind City test fixture. `ConnectMapOriginSettingsTest` verifies saved origins and invalid values; shared `MapViewportTest` checks picker coordinates and map margins.
- GeoLite download: `common/src/commonTest/.../GeoLiteInstallerTest.kt`. `AtomicAssetInstallerTest` and `GeoLiteInstallerTest` verify cancellation, partial-file cleanup, and preservation of installed geodata. Android `AssetDownloadCancellationTest` verifies real temporary-file deletion and stream closure for GeoIP, GeoSite, and Country downloads. GeoIP, GeoSite, Country, and City downloads all use `AtomicAssetInstaller`: stage to `<target>.download`, validate, check cancellation, then atomically replace. Each download has its own cancel action; do not swallow `CancellationException`, publish a partial file, set install flags on failure, or restart the VPN after cancellation. Country installation lives in the shared settings component; Android supplies GeoIP/GeoSite platform controls. Startup removes stale download files (including older random GeoIP/GeoSite temporary names). The iOS settings download button is disabled (`geoLiteDownloadSupported` = false; the host cannot reach SOCKS inside the Network Extension); Android uses its local SOCKS endpoint.
- Delay probe (home live vs outbound fallback): `common/src/commonTest/.../DelayProbeTest.kt`.
- Digest (SHA-256 / MD5): `common/src/commonTest/.../DigestCalculatorTest.kt` (JVM + `:common:iosX64Test`).
- New parser / routing / subscription logic: add a `commonTest` golden (share link → kotlinx JSON) **before** changing the encoder.

`./gradlew allTests` (including iOS simulator) is the full KMP bar; CI currently runs the JVM subset on `feat/**` (see §8).

Android node editor interaction tests live in `androidApp/src/androidTest/java/com/android/xrayfa/NodeEditorInteractionTest.kt`. Build the app and test APK with `-PAPPLICATION_ID=com.android.xrayfa.nodetest` and run that class with AndroidJUnitRunner on a device or emulator. The tests require the isolated application ID, verify dropdown interaction, protocol draft retention, validation, direct JSON editor handoff, outbound serialization, and database round-trip, and clean up their own saved node.

Android widget interaction tests live in `androidApp/src/androidTest/java/com/android/xrayfa/ConnectionWidgetInteractionTest.kt`. Build the app and test APK with `-PAPPLICATION_ID=com.android.xrayfa.widgettest` and run that class with AndroidJUnitRunner. It requires the isolated package, uses a real AppWidgetHost, grants test-only VPN/widget permissions, verifies layout resizing and real service start/stop, and removes its nodes and host afterward. Run on API 28 and a current Android version; RemoteViews method support differs.

iOS glass UI regression tests live in `iosApp/ui-tests` (independent XcodeGen XCTest target). With the app installed on an iOS 26 simulator, run the `GlassUITests` scheme; `GlassToggleTests` verifies native toggle tap, bidirectional drag, disabled state, and persistence across relaunch. Record interactions for visual inspection; see `iosApp/README.md` for the Intel preview limitation.

---

## 5. Directory Structure

```
XrayFA/
├── androidApp/          # Android application: Activity, VpnService, Agent facade, thin UI wrappers
├── iosApp/              # Xcode app + PacketTunnel Network Extension
├── scripts/fdroid.sh    # F-Droid + GitHub Release geo/gomobile/ABI prep
├── fdroid/builds.yml    # fdroiddata Builds snippet (no `subdir: app`)
├── shared/              # CMP UI + Decompose + Koin modules → XrayFAShared.framework
│   └── src/commonMain/composeResources/   # en / zh-rCN / zh-rTW / ko / ru-rRU strings
├── common/              # Kernel types: RoutingMode, DomainStrategy, Rule JSON, AppJson, logging
├── domain/              # Parsers, Xray JSON models, protocol DTOs, Agent facade (no :core / :platform deps)
├── core/database/       # Room KMP
├── core/datastore/      # DataStore KMP
├── core/data/           # RoomNodeRepository, KmpSubscriptionRepository, EntityMappers
├── core/network/        # Ktor
├── core/native-bridge/  # gomobile expect/actual (needs xcframework on iOS)
├── platform/vpn/        # VPN / TUN expect/actual
├── tun2socks/           # Android JNI TUN
├── AndroidLibXrayLite/  # submodule
├── gradle/libs.versions.toml
├── docs/                # Translated READMEs, screenshots and iOS gaps
└── .github/workflows/
```

### Module graph (simplified)

```
:androidApp → :shared → :domain → :common
            → :core:data → :core:database / :core:datastore
            → :platform:vpn / :core:native-bridge / :tun2socks
:iosApp (Xcode) → XrayFAShared.framework (:shared)
```

`:domain` must **not** depend on `:core:*` or `:platform:*`. Repositories do **not** live in `:shared`.

---

## 6. Runtime Data Flow

1. Share link / subscription → `:domain` parser → Xray JSON (`XrayConfiguration`).
2. Selected node + settings → encoder (`AndroidXrayConfigEncoder` / iOS encoder) → core config.
3. Android: `XrayBaseService` (`VpnService`) + `tun2socks` TUN → local SOCKS; `XrayCoreManager` starts libv2ray.
4. Traffic speeds: one `queryAllOutboundTrafficStats()` snapshot per poll (`tag,direction,value;…`), then parse proxy uplink/downlink. Do **not** call the removed `QueryStats(tag, direct)` API — the pinned `AndroidLibXrayLite` SHA no longer exports it (CI rebuilds the AAR from the submodule).
5. iOS: Network Extension starts LibXrayLite + HevSocks5Tunnel; App Group for shared settings.
6. Local full Xray JSON: shared plain-text JSON editor (`JsonConfigEditScreen` with monospace editor, Paste/Copy/Format/Import toolbar, single-outbound wrap banner, independent JSON-monitored `Follow app routing` and `Follow app DNS` switches—locked ON whenever JSON omits `routing` or `dns.servers` and unlocked/default-OFF when JSON supplies them—and credential-free structured diagnostics) → `Node(protocolPrefix="json-config", jsonData=original text)` with persistent inbound tag, optional `routing=app`, and optional `dns=custom` flags in its internal identifier (legacy records default to custom routing + app DNS). `JsonVpnConfig` prepares a separate JSON tree for the platform VPN inlet (ignoring management `dokodemo-door`/`api` inbounds and unmatched rule tags, auto-adopting a single matched client inbound or single `tun` inbound, injecting default `http`/`tls`/`quic` sniffing when absent, and flagging genuine multi-inbound ambiguity), virtual DNS channel (preserving custom `dns.servers` only when `followAppDns = false` and non-empty `dns.servers` exist; always falling back to app DNS when absent or for XDRIVE), required stats manager, and—when `followAppRouting` is enabled—live app routing via shared `AppRoutingBuilder` (placing the primary proxy outbound at index 0, reconciling `proxy`/`direct`/`block` tags, preserving TCP-only HTTP UDP direct rules, and failing closed on unknown custom rule tags). Ordinary links keep their existing parsers and settings and can be forked into new concise `json-config` records (omitting static `routing` and `dns` so both toggles start locked ON) via `AbstractConfigParser.buildEditableJsonTemplate` directly from `SharedConfigNodeRow` or `SharedEditScreen` (excluding managed XDRIVE and unsupported protocols, with Copy and the follow-app switches hidden if a managed XDRIVE fallback record opens in the raw editor). Android passes only the record ID to the service; iOS transfers JSON and SOCKS metadata in one versioned App Group envelope via shared `prepareJsonVpn`. JSON records skip link sharing, delay tests, fixed-tag traffic statistics, and application subscription chains. No Room schema migration.
7. XDRIVE is an inline VLESS transport: Add node → VLESS → Network=xdrive expands storage fields in SharedEditScreen. There is no separate XDRIVE screen or special global JSON-import mode. NodeFormEditor validates/builds local full JSON and stores it with an opaque xdrive-prefixed internal JSON identifier; global JSON imports remain generic. These app-managed records reopen in the same VLESS editor, and atomic updateNodeConfiguration converts transports while preserving identity/selection/favorite/subscription metadata. Leaving XDRIVE clears persisted cloud JSON before ordinary sharing becomes eligible. No Room schema migration or private share-link format. VLESS Encryption is required, flow must be empty and new profiles enable Mux. Node.canShareConfiguration excludes local JSON at UI/platform/QR/clipboard boundaries. XDriveConfigTest and NodeFormTransportTest cover validation, preservation, TLS fields, conversion and export prohibition; CoreConfigFixturesTest checks core compatibility. XDriveSharingInteractionTest uses com.android.xrayfa.xdrivetest to verify the inline Network selection, Room round-trip and ordinary clipboard export.

UI: Android `MainActivity` → `AndroidAppShell` → shared `RootContent` (Decompose `childPages` pager: Config | Home) plus `AndroidPlatformRootHooks` for VPN / CameraX QR / geo import / per-app picker / logcat / share / bug report. Secondary destinations (settings, Connect Map, subscriptions, QR, apps, logcat, route settings, node edit) are **not** tabs: they are a Decompose `childStack` over the pager, with `RootStackConfig.Idle` as the empty sentinel, so they get Material push/pop motion. `RootComponent` stays verb-based (`openSettings()`, `openNodeEdit(id)`, `navigateBack()`); callers never push configs themselves. On Android the system gesture drives the root `BackDispatcher` (`enableOnBackInvokedCallback=true` + `PredictiveBackHandler` in `AndroidAppShell`) and `RootContent` renders `predictiveBackAnimation`; `handleBackButton` is off on `childStack` so the pop is not doubled. iOS uses the same `RootContent` with `IosPlatformRootHooks` (ShareNode / BugReport are real; remaining Android-only slots show in-development placeholders) and plain slide animation — iOS has no system back handler, so stack screens pop through their in-screen back affordance. List screens (settings, config, subscriptions, apps, logcat, route) share `SharedListScaffold` (`LargeTopAppBar` + `exitUntilCollapsed`); Config and Apps search uses a Material3 `SearchBar` with a 300 ms debounce. Labels come from `remember*UiLabels()` (`compose-resources`), not hardcoded English defaults.

Android floating navigation and actions use Material surfaces with borders, shadows, and ripple feedback when Backdrop runtime shaders are unavailable. The navigation uses a subtle sliding selection pill and persistent labels; the rounded-square subscription action uses `primary` / `onPrimary`. Unsupported devices skip backdrop layer recording entirely.

Android home-screen widgets use native RemoteViews in `androidApp/src/main/java/com/android/xrayfa/widget` (platform host integration, not a second shared screen). `ConnectionWidgetUpdater` observes the selected node, the active VPN session metadata, VPN startup/running state, settings, and `XrayCoreManager.sessionTraffic`; connection and session changes update immediately, and the existing read-and-reset traffic snapshot updates totals and rates about every three seconds. The service records the node and routing mode from the configuration that actually started, so a later node selection does not relabel an already-running session. The widget gets the public exit IP through the local Xray SOCKS inbound when that inbound is present; it binds the result to the session ID and drops late responses after a reconnect. Custom JSON sessions continue to show traffic unavailable because their counters do not use the fixed proxy tag; JSON sessions using native TUN mode also have no local SOCKS inbound for the exit-IP lookup. Widgets reuse `resolveAndroidColorScheme` with the saved app dark-mode setting (including Android dynamic colors) and the Android `Typography` roles. Native XML preview/typeface/radius bridges mirror those tokens and `AppRadius`; device tests guard parity. Do not introduce a separate widget palette or ad hoc font sizes. The Android-only General setting `homeScreenWidgetsEnabled` defaults to false and persists in DataStore; the provider is also disabled in the manifest until the user opts in. `ConnectionWidgetUpdater` toggles the provider component with `DONT_KILL_APP`; disabling removes it from the system picker and removes existing widget instances without stopping the VPN. Its snapshot observer is suspended while disabled and stale broadcast actions are ignored. Re-enabling makes the provider available for adding again. Totals accumulate the existing native snapshot, never an additional native query. Widget PendingIntents open the shared Home/Config destinations or invoke a non-exported action receiver; missing VPN consent uses the existing Activity Result flow.

Settings detail motion uses paired tokens in `shared/ui/transitions/SettingsDetailTransitions.kt`. Register the destination once, then use `settingsDetailSource(token)` on its settings row and `settingsDetailDestination(token)` on the full screen. Apps, Logcat, Route, and Connect Map share this contract. Both ends use `sharedContainer` with `XrayMotion.ContainerBounds`, `EffectsFloat`, and `SpatialFloat`; keep the root fade and predictive-back handler. Do not add a detail screen with only `fillMaxSize`, hand-copy its container configuration, or introduce a separate animation curve. Add size/padding modifiers after the transition modifier.

Connect Map is opt-in (`connect_map_local_enabled`, default false; the previous online-map preference is not reused). Shared settings download and validate a separate `GeoLite2-City.mmdb` through the existing proxy downloader, then atomically replace it; failed updates keep the previous database. The download action becomes Cancel during transfer and remains usable after the VPN disconnects. Cancellation closes the transfer before deleting the `.download` file; it does not report a download failure. Startup removes partial files left by a killed process. `CityDatabaseInstallerTest` covers cancellation during transfer/validation, failed downloads, successful replacement, and stale-file cleanup. Settings contains a single Connect Map entry; its dedicated `RootStackConfig.ConnectMap` destination contains the enable switch, origin picker, and database download. Back returns to Settings. The enable switch requires either a valid installed City database or the supported HTTP exit-location option. HTTP mode needs no City database and stays enabled after restart; turning HTTP off without a City database atomically disables the map. Country flags still use `GeoLite2-Country.mmdb`. Users tap an approximate origin in the shared settings map picker; `connect_map_latitude` and `connect_map_longitude` are saved together in DataStore and reused after restart. The shared Home component observes the saved origin. Android resolves node domains using standard RFC 8484 DoH POST requests to the configured HTTPS servers through the local SOCKS client, then queries coordinates locally through the common MMDB reader. Literal IPs require no DNS. When DoH is disabled, map resolution automatically uses ordinary DNS-over-TCP framing through SOCKS to port 53; Xray forwards it with its DNS module and configured UDP upstreams. An enabled DoH request failure does not silently downgrade. Neither mode uses the physical-network/system resolver; unsupported sessions show a dedicated message. DNS answers are cached by host, transport mode, endpoints, IPv6 setting and VPN session for their remaining TTL (accounting for HTTP Age, capped at 15 minutes); failures are cached for 30 seconds. Connect Map never requests the device public IP or device location permissions. An explicit, default-off HTTP exit-location option may query http://ip-api.com/json/ through the Android SOCKS client. Its setting discloses the unencrypted transport and destination; cleartext is allowed only for ip-api.com. Persist results for 30 minutes and failures for 1 minute, serialize requests in a process-owned scope so page/network callback cancellation cannot discard in-flight results, and apply 15-second local request spacing. Only actual HTTP 429 or X-Rl/X-Ttl responses impose a service cooldown; show connection, timeout, response, and service-limit errors separately. This option never discovers the device public IP on the direct network. Missing/invalid databases and unavailable coordinates produce a brief shared snackbar, with partial pins or a static map. Network/node changes clear old pins. iOS node map lookup and proxied downloads remain unresolved in `docs/IOS_STUBS.md`. Home measures status/dashboard/error content once before allocating the remaining vertical budget to the map and bounded gaps. The map measures its caption separately and requests enough plot height for its geographic aspect ratio, rather than using a fixed total-card height cap; compact information areas omit the secondary button hint to preserve the map. At ordinary phone heights the content fits without scrolling; only genuine overflow (large fonts, landscape, error details) scrolls the information area. Content width is capped at 480dp and extra height becomes outer whitespace instead of unbounded component gaps. The connect button has a separate bottom action slot above the existing navigation clearance and stays anchored when dashboard/error content changes; the action diameter scales with available height (96–160dp), and the embedded empty-node prompt uses a compact row so small phones with enlarged display settings retain the full information card. The shared map uses a Material-colored filled land overview, gradient directional arcs with distinct endpoint rings and a single motion-scale-aware reveal (then static), fixed endpoint summaries and on-demand location details. Rasterize land off the UI thread and retain it by size/theme; do not add an idle animation clock or online tile dependency. `HomeMapVisualTest` renders connected light/dark, disconnected and detail fixtures, and verifies idle maps do not continuously redraw and the bottom action stays anchored while content changes or scrolls; run with isolated `APPLICATION_ID=com.android.xrayfa.mappreview`.

Android launcher Start/Stop shortcuts invoke `XrayViewmodel` service operations directly, without waiting for `AndroidAppShell`. Start requests VPN consent through the Activity Result API when needed and connects only after approval; shortcut extras are consumed once. Config resolution and missing-config feedback belong to `XrayBaseServiceManager`. For other external actions, `AndroidRootActionCoordinator.collectActions` processes requests sequentially: clearing a consumed request must not cancel suspended action handling (do not use `collectLatest` here).

---

The shared manual node editor exposes only fields implemented by its share-link encoding path. Protocol defaults, transport/security choices, advanced parameter keys, and structural validation live in `shared/config/NodeFormOptions.kt` and `NodeFormValidation.kt`. Outbound previews use `OutboundObjectSerializer`, the runtime serializer. Keep the editor toolbar pinned while scrolling so Back and Save remain accessible, and clear input focus before opening pickers or previews. Keep endpoint summaries (address and country) synchronized when updating node URLs. Verify new editor fields in `NodeFormTransportTest` against serialized outbound JSON, and check core compatibility against the version in `AndroidLibXrayLite/go.mod`.

`SubscriptionNodeTransactionTest` verifies rollback and replacement against Room; run it only with isolated `APPLICATION_ID=com.android.xrayfa.review`.

Config delay probes are blocking native calls: run them on `Dispatchers.IO` with at most 32 workers, and keep filtering/sorting on `Dispatchers.Default`. Publish delay ordering after a test batch finishes, and cancel obsolete list computations. Subscription imports parse all nodes before replacing them in one `NodeDao` transaction. Subscription diagnostics must never log raw exception messages, URLs, response bodies, or node credentials; use allowlisted validation reasons and sanitized code locations.

Routing presets in `common/routing/RegionRoutingPreset.kt` support independent CN and RU direct routing selections. RU uses `category-ru` domains plus RU IPs. Enabling an existing preset preserves rule order. The shared route screen recognizes exact preset rules so custom overrides remain editable. Geo data continues to come from the existing version-pinned build pipeline (`scripts/fdroid.sh` → native AAR assets); saving routing rules does not download or replace datasets. Existing CN rule serialization is preserved. On first recommendation initialization, Russian UI language with no saved routing rules or mode offers a confirmation dialog for RU direct routing. Consent and dismissal are persisted atomically; changing language later never changes routes or repeats a completed recommendation. Saving routing rules or mode cancels a pending recommendation. Consent restarts the VPN only if it actually changes persisted routes.

Per-app proxy routing uses an explicit 3-state `PerAppProxyMode` (`ALL`, `PROXY_SELECTED`, `BYPASS_SELECTED`) in `common/routing/PerAppProxy.kt` with independent persisted package lists (`allow_packages` and `bypass_packages`) plus `per_app_proxy_mode` in DataStore. Legacy installs without `per_app_proxy_mode` migrate seamlessly (`allow_packages` non-empty → `PROXY_SELECTED`, empty → `ALL`), and list edits materialize the mode key so clearing a legacy list does not flip modes. `resolveVpnAppRoutingPlan` and `XrayBaseService.startVpn` always exclude `applicationContext.packageName`, catch `PackageManager.NameNotFoundException` for uninstalled packages, fall back to `Disallow(self)` if no installed allow-list packages remain, and record `appliedAppRoutingPlan` on `ActiveVpnSession`. `AppInfoRepository` queries `ACTION_MAIN`/`CATEGORY_LAUNCHER` once per scan, hides non-launcher system apps by default, and excludes XrayFA itself before filtering while preserving `rawCount` for OEM permission checks. `AppsViewmodel` serializes edits and restart flushes through a FIFO channel on `BACKGROUND_SCOPE`, auto-reverting an empty `PROXY_SELECTED` to `ALL` on exit and restarting an active VPN once when the effective routing plan differs from `ActiveVpnSession.appliedAppRoutingPlan` (on exit, non-config-change `ON_STOP`, or explicit Apply Now). Shared per-app mode selection in `SharedAppsInfoScreen.kt` keeps `SharedListScaffold`'s default `LargeTopAppBar` + `exitUntilCollapsed` behavior (placing the mode selector, summary card, and filter chips as top `LazyColumn` items) and uses CMP-safe capsule primitives (`surfaceContainerLowest`, hairline border, `primary` 12% sliding pill animated with `XrayMotion.SpatialFloat`) matching `FloatingNavChrome` and `SharedSettingsGroup`.

Logs & Diagnostics (`SharedAppLogScreen.kt` + thin Android wrapper `LogcatScreen.kt`) uses `SharedListScaffold` (`LargeTopAppBar` + `expandedTitleExtraStartPadding = 8.dp`) and `SharedSettingsGroup` cards for capture/export, Xray-core log settings (`XrayLogLevel` persisted as `xray_log_level` + `xray_dns_log` wired into `AbstractConfigParser.getBaseLogObject`, omitting `dnsLog` when level is `NONE`, and guarding no-op VPN restarts in `DefaultSettingsComponent`), Bug Report (relocated out of `ConfigTabScreen`'s overflow menu and opened via `LocalPlatformRootHooks.current.BugReport`), and a collapsed-by-default lazy log preview capped at the latest 500 lines. `LogSanitizer` and `DiagnosticLogFormatter` live in `:common` (pure-Kotlin UTC timestamps, redacting proxy links, sensitive key-value pairs, non-loopback IPv4/IPv6 including RFC 5952 compressed IPv6, Xray endpoints, and UUIDs; also applied on `AppLogStore.append` and clipboard-safe export). On Android, `AndroidLogcatController` captures UID-scoped recent logs (`logcat -d -v time`) and live PID recording (`Process.myPid()`, 15-minute continuous ceiling, `redirectErrorStream(true)`, generation-guarded `NonCancellable` flush), while `AndroidLogExporter` exports `.txt` files via SAF (`CreateDocument("text/plain")`, `"wt"` truncation) and `FileProvider` (`${applicationId}.fileprovider`, `res/xml/file_paths.xml`, retaining the latest 5 cached files and pruning >24h files on app startup).

## 7. Code Style & Conventions

- Kotlin official style; 4-space indent; match surrounding code. No ktlint/detekt.
- **Explicit imports only**: Do not introduce wildcard/star imports (`import package.*`, Java static wildcard imports, or Python `from package import *`). Import each referenced symbol explicitly, including Kotlin/Native `platform.posix`, `kotlinx.cinterop`, generated C bindings, and test/JSON helpers. Remove unused imports and expand wildcard imports in handwritten files changed by a task. Do not mechanically rewrite generated files or upstream submodules.
- **Documentation**: Keep only necessary documents in the repository, in English. Other-language versions may be used locally or shared outside the repository, but must not be committed. Update existing documentation rather than adding redundant plans, handovers, or indexes.
- **Versions**: only `gradle/libs.versions.toml` + `gradle.properties` for app version.
- **DI**: Koin modules (`androidKoinModules()`, `appAgentDiModule`, `sharedServicesDiModule`, …). `XrayAppCompatFactory` still constructs Android components; new injectables go in Koin, not Dagger.
- **New screens (R-1)**: logic in `:shared`; Android is a thin wrapper. Do not create Android+Shared parallel UIs. Self-check: `rg -l 'com.android.xrayfa.shared.ui' androidApp/src/main/java` should only grow.
- **No duplicate common code (R-2)**: after adding `commonMain`, delete the `androidApp` copy.
- **iOS stubs (R-3)**: no `TODO()`/`error()`/`return false` actuals without listing them in `docs/IOS_STUBS.md` and keeping the gap marked as unresolved.
- **i18n (R-9)**: UI copy lives in `shared/.../composeResources/values*/strings.xml` (5 locales). New `UiLabels` fields must get a string key in the same PR. Android `res/values/strings.xml` remains for Manifest / notifications / non-Compose.
- **Icons (R-10)**: Do **not** add `material-icons-core` or `material-icons-extended` (`androidx.compose.material` or `org.jetbrains.compose.material`) to `gradle/libs.versions.toml` or any module (enforced in root `build.gradle.kts`). All Compose UI icons live in `shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/icons/` and are imported via `import com.android.xrayfa.shared.ui.icons.Icons`. Reuse existing icons first; when a new icon is needed, add a lazy-cached `ImageVector` property to the matching style file (`FilledIcons.kt`, `OutlinedIcons.kt`, `RoundedIcons.kt`, or `AutoMirroredIcons.kt`) using `materialIcon(...)` + `materialPath { ... }` (24dp viewport; set `autoMirror = true` for directional icons in `AutoMirroredIcons.kt`; keep Apache-2.0 attribution when sourced from Google Material Icons).
- **ProGuard**: Release minify is on. After Koin/Decompose/serialization/JNI changes, run `assembleRelease` and smoke-test. Lint `Instantiatable` is disabled: components are created by `XrayAppCompatFactory`, not a default ctor.
- **Submodules**: do not edit upstream trees unless the task says so; do not pin unpublished SHAs. Bind `libv2ray.aar` / xcframework from the **pinned** SHA (`git submodule update --init --recursive`) so Kotlin/Swift match CI.
- Comments: intent/trade-offs only.

---

## 8. CI & Release

| Workflow | Trigger | What it actually runs |
|----------|---------|------------------------|
| `kmp-unit-tests.yml` | push/PR `main` + `feat/**` | `:common` / `:domain` / `:core:datastore` `testAndroidHostTest` + `:core:data:compileAndroidMain` |
| `ios-shared.yml` | push/PR `main` + `feat/**` | `:domain:iosSimulatorArm64Test`; cache/build xcframework; `:shared:compileKotlinIosSimulatorArm64` |
| `android.yml` | push `main` / tag `v*` / PR to `main` | NDK + gomobile + `./gradlew test` + `assembleRelease` + GitHub Release on tag. **Does not run on `feat/**`** |
| `google-play.yml` | unused | Play variant kept disabled |
| `update_submodules.yaml` | cron | Submodule bump PR |

F-Droid: `dependenciesInfo.includeInApk/Bundle = false`. Debian builders skip iOS KMP targets (no konan download). Recipe: `fdroid/builds.yml` → fdroiddata (no `subdir`; `scripts/fdroid.sh` does geo / gomobile / ABI). Secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

---

## 9. Security & Gotchas

- Linux TUN recovery restores the startup network configuration; it is not a kill switch. Applications may use direct system routes after TUN stops. Do not claim that successful rollback prevents traffic leaks. Unexpected shutdown must report the stop reason, restoration result, and any required `recover` action. Preserve incomplete recovery journals and ownership checks; never delete a journal or overwrite another application's network settings to force startup.
- Linux CLI publication: exclude operator inputs, device captures, raw runtime evidence, and private author/committer email addresses from outgoing commits. Synthetic node fixtures must remain independent of real subscriptions.
- Never commit `androidApp/xrayfa.jks`, `local.properties`, `.env`, entitlements hacks, `androidApp/libs/*.aar`, `LibXrayLite.xcframework`, `.kotlin/`.
- Do not commit unpublished `AndroidLibXrayLite` SHAs.
- Test fixtures must not assign string literals to `*password*` fields (GitGuardian Generic Password). Use a named dummy constant; `.gitguardian.yaml` ignores test/golden paths.
- Debug vs release: LeakCanary + `debuggable` make debug **much** slower on device; judge UI smoothness on release / profileable.
- This is a legitimate proxy client — do not weaken privacy defaults in parsers/routing.

---

## 10. Pull Requests

- Branch: `<type>/<short-description>` (`feat/migrateToKMP`, `fix/tun-mtu-crash`, …)
- Commits: Conventional Commits. Choose a scope matching the affected module or feature.
- Small, focused PRs. Squash-merge to `main`.
- DoD: compile the modules you touched; `commonTest` for parser/config; no secrets/artifacts; **update this file** if §1–§9 changed.

---

## 11. Keeping This Document Up to Date

| If you change… | Update |
|----------------|--------|
| Toolchain / catalog versions | §2 |
| Build / gomobile / xcframework | §3 |
| Tests | §4 |
| Modules | §5 |
| VPN / encoder / UI shell / libv2ray APIs | §6 |
| DI, i18n, layering | §7 |
| Workflows | §8 |
| Secrets / artifacts / GitGuardian | §9 |

Verify numbers against `gradle/libs.versions.toml`, `gradle.properties`, `go.mod`, and the workflow YAML — not memory.

---

## 12. Reference Docs

- `CONTRIBUTING.md` — contributor workflow
- `README.md` / `docs/README_zh-CN.md` / `docs/README_RU.md` / `docs/README_KR.md` — user and build guides
- `iosApp/README.md` — iOS build and UI tests
- `docs/IOS_STUBS.md` — intentional iOS stubs and remaining platform gaps
