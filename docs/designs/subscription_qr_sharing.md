# Subscription QR Code Sharing & Scan-Import Closed Loop

*   **Author:** q7df1
*   **Status:** Proposed
*   **Date:** 2026-12-23

--------------------------------------------------------------------------------

## Overview

XrayFA users manage proxy subscriptions on both Android and iOS, and frequently transfer those subscriptions between their own devices or share them with other proxy clients such as `v2rayNG`, `Hiddify`, and `v2rayN`. Today, proxy nodes support visual QR code sharing through `ShareQrDialog`, while subscriptions only allow plain clipboard copy and expose a broken top-bar QR scanner that silently discards `https://` subscription URLs.

This design closes both ends of the subscription QR workflow across Android and iOS:

1.  **Subscription QR Sharing**: Repurpose the subscription card's share action to open the same `ShareQrDialog` experience used for proxy nodes (expandable QR code on top, clipboard export button below), emitting a `v2rayNG`-compatible `cleanUrl#<RFC3986-percent-encoded-mark>` link.
2.  **Subscription QR Scanning**: Fix the Subscriptions screen QR scanner with strict entry-point scoping so scanned `http(s)://...[#remark]` links open a pre-filled Add Subscription confirmation sheet, while Config tab and launcher-shortcut scans remain dedicated to proxy nodes and surface explicit error messages on invalid or mismatched scans.

## The Problem

Two concrete gaps break subscription transfer workflows in XrayFA today:

1.  **No visual QR export for subscriptions**: Moving a subscription from one phone to another (for example, from an Android device to an iOS device or to `v2rayNG`) requires copying a long URL into an external chat app or note tool instead of scanning a QR code directly off the screen. Existing QR encoding on Android is tightly coupled to `Node` records inside `XrayViewmodel`, preventing reuse for subscriptions.
2.  **Broken subscription QR scan loop**: `SharedSubscriptionScreen` already displays a top-bar QR icon, but tapping it routes decoded text into `ConfigLinkImporter.addLink`, which only recognizes proxy node protocol prefixes (`vless`, `vmess`, `ss`, `ssr`, `trojan`, `hy2`, `hysteria2`, `socks`, `socks5`, `http`). As a result:
    *   Scanning an `https://` subscription QR code from the Subscriptions screen fails silently with no user feedback.
    *   Scanning an `http://` subscription QR code from either screen falls into `HttpConfigParser`, which ignores the path and query string and creates a broken `:8080` HTTP proxy node.
    *   Launching the Android home-screen scan shortcut (`ACTION_OPEN_SCAN`) while the Subscriptions screen is active inherits the Subscriptions stack context instead of cleanly opening the node scanner.

## Goals

*   Let users on both Android and iOS open a QR code share dialog for any saved subscription directly from its card, with fullscreen QR enlargement and a clipboard export button matching the existing node share dialog.
*   Emit subscription share payloads (for both QR code and clipboard export) in `cleanUrl#<RFC3986-percent-encoded-mark>` format (pure ASCII, `%20` for spaces, omitting `#` when blank, stripping any stale `#fragment`) so `v2rayNG` and other proxy clients read the subscription URL and title directly.
*   Keep stored Room `Subscription.url` values free of `#fragment` across both QR scan-import and manual paste/save without requiring a database schema migration.
*   Close the scan-import loop on Android and iOS with strict entry-point scoping: scanning from Subscriptions parses `http(s)://...[#remark]` and opens the pre-filled Add Subscription sheet for user verification before saving and fetching, while Config and `ACTION_OPEN_SCAN` stay scoped to proxy nodes.
*   Eliminate silent scan drops and bogus `http://` proxy nodes: reject `http://` subscription URLs containing non-root paths or query parameters in Node mode, and display localized, credential-redacted error dialogs across all 5 supported locales (`en`, `zh-rCN`, `zh-rTW`, `ru-rRU`, `ko`) for invalid, undecodable, or mismatched scans.
*   Prevent bearer-token leaks in logs, error dialogs, and clipboard previews, and keep clipboard export accessible even when a subscription URL exceeds QR Version 40 capacity.

## Non-Goals

*   Supporting third-party custom URI wrapper schemes (`v2rayng://install-sub`, `sub://`, `clash://`, `xrayfa://`) on export or import in v1.
*   Cross-entry auto-routing of mismatched QR scans (for example, auto-navigating from the Config scanner to Subscriptions when scanning an `https://` link).
*   Registering OS-level deep-link handlers (`intent-filter` on Android or `CFBundleURLTypes` on iOS).
*   Auto-saving or auto-refreshing subscriptions immediately upon scan without user confirmation in the Add Subscription sheet.
*   Adding gallery image QR picking to iOS (`SharedQrScannerScreen.ios.kt` stays camera-only; Android keeps its existing gallery import).
*   Migrating Room database schemas or retroactively modifying previously stored `Subscription.url` rows in place.
*   Keeping the camera session open with inline error overlays on invalid scans (both platforms continue popping on scan result and displaying errors on the destination screen).

## Open Questions

None. All design questions from brainstorming and initial scoping have been resolved by the author:

*   Blank scanned title: leave Nickname blank, show the required-field validation prompt immediately, and focus the Nickname field.
*   Duplicate normalized URL: do not restrict duplicate URLs; retain the existing nickname uniqueness rule.
*   Node sharing migration: unify both subscription sharing and node sharing onto the shared `:shared` async QR sharing host, retiring `PlatformRootHooks.ShareNode` and `XrayViewmodel` QR state.

## Critical User Journeys (CUJs)

### CUJ 1: Share a Subscription via QR Code or Clipboard Export

*   **Given**: The user is on the Subscriptions screen (Android or iOS) with at least one saved subscription (for example, name `"My Airport"` and URL `https://sub.example.com/api?token=secret`).
*   **When**: The user taps the card's Share icon (`Icons.Outlined.Share`).
*   **Then**:
    *   `ShareQrDialog` opens immediately without blocking the UI thread, showing the subscription display label (never raw token path/query), a fixed-size QR code area (encoding `https://sub.example.com/api?token=secret#My%20Airport`), and a Clipboard Export button below.
    *   Tapping the QR code enlarges it fullscreen via `ExpandableShareQrCode`; closing fullscreen returns to `ShareQrDialog`.
    *   Tapping the Clipboard Export button copies `https://sub.example.com/api?token=secret#My%20Airport`, dismisses the dialog, and confirms copy to the user.
    *   Scanning the displayed QR code with `v2rayNG` imports the subscription with name `"My Airport"` and the working URL.

### CUJ 2: Scan a Subscription QR Code and Confirm Before Saving

*   **Given**: The user is on the Subscriptions screen and taps the top-bar Scan QR icon (`Icons.Default.QrCodeScanner`).
*   **When**: The user scans a QR code containing `https://sub.example.com/api?token=secret#My%20Airport` (via camera on Android/iOS, or gallery image on Android).
*   **Then**:
    *   The scanner closes and returns to the Subscriptions screen.
    *   The Add Subscription bottom sheet opens pre-filled with URL `https://sub.example.com/api?token=secret` (fragment stripped) and Nickname `"My Airport"`.
    *   No network request is sent until the user reviews the fields and taps Confirm.
    *   If the pre-filled Nickname matches an existing subscription, the duplicate-name error is shown immediately rather than silently disabling Confirm.
    *   Tapping Confirm inserts a new subscription (`id = 0`) with the clean URL and triggers the normal background refresh.

### CUJ 3: Recover from Mismatched or Invalid QR Scans

*   **Given**: The user opens the QR scanner from either the Subscriptions screen or the Config tab / Android launcher shortcut (`ACTION_OPEN_SCAN`).
*   **When**:
    *   In Subscriptions mode, the user scans a proxy node link (`vless://...`), unrelated text, or selects a gallery image with no QR code.
    *   In Config / `ACTION_OPEN_SCAN` mode, the user scans an `https://...` subscription link, an `http://provider.example/api/sub?token=abc` subscription link, or unrelated text.
*   **Then**:
    *   The scanner closes and returns to its origin screen (`Subscriptions` or `Config`).
    *   A localized `SharedDialog` explains why the scan did not import (distinguishing mismatched node/subscription entry points, unrecognized links, and unreadable gallery images) without displaying any raw URL or token.
    *   No broken HTTP proxy node or silent drop occurs.

### CUJ 4: Copy-to-Paste Round-Trip Preserves Clean Storage

*   **Given**: The user exports a subscription link (`https://sub.example.com/api?token=secret#My%20Airport`) using XrayFA's Clipboard Export button.
*   **When**: The user opens Add Subscription manually and pastes that link into the Subscription URL field.
*   **Then**:
    *   The `#My%20Airport` fragment is stripped from the stored URL and (if Nickname is blank) decoded into the Nickname field as `"My Airport"`.
    *   Saving writes the fragment-free URL to Room, preventing stale fragments or double-`#` exports later.

### CUJ 5: Oversized Subscription URL Graceful Fallback

*   **Given**: A saved subscription has a URL plus percent-encoded nickname that exceeds QR Version 40 ECC-L capacity (~2,953 UTF-8 bytes) or otherwise fails QR matrix encoding.
*   **When**: The user taps the card's Share icon.
*   **Then**:
    *   `ShareQrDialog` still opens cleanly, displays a localized message stating the QR code could not be generated (and logs a credential-free failure event), and keeps the Clipboard Export button fully functional.

## Technical Plan (Architecture)

The architecture splits into four cohesive components inside `:shared` (with minimal wiring in `:androidApp`), unifying QR sharing across both subscriptions and proxy nodes while keeping scan routing strict and component-owned.

### System Architecture & Data Flows

#### 1. Unified QR Export & Sharing Flow (Subscriptions and Nodes)

```mermaid
flowchart TD
    SubCard["SharedSubscriptionCard (Share icon)"] --> SubHost["SharedSubscriptionScreen (shareSubscriptionId)"]
    NodeRow["SharedConfigNodeRow (Share icon)"] --> NodeHost["ConfigTabScreen (shareNodeId)"]

    SubHost --> CodecFmt["SubscriptionShareCodec.format(url, mark)"]
    NodeHost --> NodeLink["Node.configurationShareLink()"]

    CodecFmt --> QrHost["AsyncShareQrDialog (commonMain)"]
    NodeLink --> QrHost

    QrHost -->|"Dispatchers.Default"| ExpectEnc["encodeQrImageBitmap(contents, targetSizePx=512)"]
    ExpectEnc -->|"androidMain"| AndroidEnc["AndroidQrEncoder (Nayuki + Bitmap)"]
    ExpectEnc -->|"iosMain"| IosEnc["IosQrEncoder (CoreImage CIQRCodeGenerator)"]

    QrHost --> Dialog["ShareQrDialog (Loading / Ready / Unavailable)"]
    Dialog --> Expand["ExpandableShareQrCode (Fullscreen FilterQuality.None)"]
    Dialog -->|"Clipboard Export"| Clip["ClipboardWriter.writeText(text, sensitive=true)"]
```

#### 2. Strict Entry-Point Scoped Scan-Import Flow

```mermaid
flowchart TD
    SubScan["SharedSubscriptionScreen (QrCodeScanner)"] -->|"openQrScanner(Subscription)"| RootComp["DefaultRootComponent"]
    CfgScan["ConfigTabScreen / ACTION_OPEN_SCAN"] -->|"openQrScanner(Node)"| RootComp

    RootComp --> StackScanner["RootStackConfig.QrScanner(target)"]
    StackScanner -->|"Android: CameraX + Gallery / iOS: AVFoundation"| OnRes["DefaultRootComponent.onQrScanResult(target, raw)"]

    OnRes -->|"target == Subscription"| SubComp["SubscriptionComponent.onQrScanResult(raw)"]
    SubComp --> SubParse["SubscriptionShareCodec.parse(raw)"]
    SubParse -->|"Parsed(url, mark)"| Sheet["SharedSubscriptionEditSheet (id=0, openedFromScan=true)"]
    SubParse -->|"MismatchedNodeLink / Invalid"| SubErr["SubscriptionState.scanError -> SharedDialog"]

    OnRes -->|"target == Node"| CfgComp["ConfigComponent.onImportFromQr(raw)"]
    CfgComp --> NodeParse["ConfigLinkImporter.importSingleLink(raw)"]
    NodeParse -->|"Imported"| NodeSaved["Room NodeRepository.addNode + allowInsecure notice"]
    NodeParse -->|"MismatchedSubscription / Unsupported / ParseError"| CfgErr["ConfigState.linkImportErrorKind -> SharedDialog"]

    OnRes --> Pop["navigateBack()"]
```

---

### Component 1: Cross-Platform QR Encoding & Unified Sharing Host

1.  **Move Android QR Matrix Encoding to `:shared` (`androidMain`)**:
    *   Move `libs.nayuki.qrcodegen` (~25 KB pure Java, MIT) from `androidApp/build.gradle.kts` to `shared/build.gradle.kts` (`androidMain.dependencies`). Keep `libs.zxing.cpp.android` and `BarcodeUtils.decodeQRCodeFromUri` in `:androidApp` since decoding stays Android-specific.
    *   Move `ShareQrMatrixEncoder` and `QrBitMatrix` bitmap rasterization into `shared/src/androidMain/kotlin/com/android/xrayfa/shared/platform/qr/AndroidQrEncoder.kt` (keeping a test-visible helper so existing ZXing round-trip tests move to `shared/src/androidHostTest` or remain covered).
    *   Declare a single non-Composable KMP entry point in `shared/src/commonMain/kotlin/com/android/xrayfa/shared/platform/qr/QrBitmapEncoder.kt`:
        ```kotlin
        expect fun encodeQrImageBitmap(
            contents: String,
            targetSizePx: Int = 512,
        ): ImageBitmap?
        ```
    *   Update `shared/src/iosMain/kotlin/com/android/xrayfa/shared/platform/qr/IosQrEncoder.kt` to implement `actual fun encodeQrImageBitmap(contents: String, targetSizePx: Int): ImageBitmap?`, preserving the 4-module white quiet zone (`CIQRCodeGenerator` 1-module + 3 padded modules) and nearest-neighbor scaling (`kCGInterpolationNone`).
    *   Reduce default target raster size from `1600` to `512` px on both platforms: `ExpandableShareQrCode` already renders with `FilterQuality.None`, so GPU nearest-neighbor upscaling keeps module edges sharp while reducing per-bitmap RAM from ~10.2 MB to ~1 MB.

2.  **Async State Machine & `ShareQrDialog` Upgrade (`commonMain`)**:
    *   Introduce `sealed interface ShareQrState { data object Loading; data class Ready(val bitmap: ImageBitmap); data object Unavailable }`.
    *   Update `ShareQrDialog` (`shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/qr/ShareQrDialog.kt`) to accept `qrState: ShareQrState` (with a backwards-compatible overload or updated test call sites), optional `title: String? = null`, `showStorageHint: Boolean`, `unavailableHint: String`, `copyLabel: String`, `onCopy: () -> Unit`, and `onDismiss: () -> Unit`:
        *   `Loading`: renders a fixed `fillMaxWidth().aspectRatio(1f)` placeholder with centered `CircularProgressIndicator` to prevent vertical dialog jump.
        *   `Ready`: renders `ExpandableShareQrCode(qrState.bitmap)`.
        *   `Unavailable`: renders a compact localized message inside the dialog explaining that the link cannot be encoded as a QR code (for example, exceeding QR Version 40 capacity), while keeping the Clipboard Export button fully enabled.
    *   Add a reusable `commonMain` composable `AsyncShareQrDialog(contents: String, title: String?, showStorageHint: Boolean, copyLabel: String, onCopy: () -> Unit, onDismiss: () -> Unit)` that encodes on `Dispatchers.Default` via `produceState`, catches encoding exceptions, and logs failures via `Logger.e("ShareQr", "QR encode failed: payloadBytes=${contents.encodeToByteArray().size}, errorType=${e::class.simpleName}")` (zero URL content).

3.  **Unify Subscription and Node Sharing & Retire Legacy Hooks**:
    *   **Subscriptions (`SharedSubscriptionScreen`)**:
        *   Replace the card's `Icons.Outlined.ContentCopy` icon with `Icons.Outlined.Share` (`contentDescription = labels.shareSubscriptionUrl`), keeping the 3-icon trailing row (`Share`, `Edit`, `Delete`).
        *   Track dialog state by `shareSubscriptionId: Int?` resolved against live `state.subscriptions` (auto-dismissing if deleted concurrently).
        *   Format payload via `SubscriptionShareCodec.format(subscription.url, subscription.mark)`.
        *   Display `subscription.mark.ifBlank { sanitizeNoticeLabel(subscription) }` as the dialog title (never raw tokenized path/query).
        *   Tapping Clipboard Export (`Res.string.clipboard_export`) writes the formatted payload with `clipboardWriter.writeText(shareLink, sensitive = true)`, dismisses the dialog, and shows `labels.subscriptionUrlCopied`.
    *   **Nodes (`ConfigTabScreen` + `ConfigComponent`)**:
        *   Track dialog state by `shareNodeId: Int?` resolved against `component.nodeById(id)` (requiring `node.canShareConfiguration`).
        *   Preserve `XrayViewmodel.exportConfigToClipboard`'s persistence safety guarantee by adding `ConfigComponent.exportNodeShareLink(nodeId: Int, expectedLink: String, onDone: (Boolean) -> Unit)` (re-querying `nodeRepository.loadLinksById(nodeId)` to verify the node still exists, can still be shared, and matches `expectedLink` before writing to `ClipboardWriter` with `sensitive = true`).
        *   Remove `PlatformRootHooks.ShareNode` (and its implementations in `DefaultPlatformRootHooks`, `AndroidPlatformRootHooks`, `IosPlatformRootHooks`) and remove `_qrcodeBitmap`, `qrBitmap`, `shareNodeId`, `shareUrl`, `shareJob`, `generateQRCode`, `exportConfigToClipboard`, and `dismissDialog` from `XrayViewmodel`.
    *   **Sensitive Clipboard Flag**:
        *   Extend `ClipboardWriter`: `fun writeText(text: String, sensitive: Boolean = false)`.
        *   In `AndroidClipboardWriter`, when `sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU`, attach `PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }` to `clipData.description.extras` so Android 13+ hides secret tokens from the clipboard overlay preview. `IosClipboardWriter` preserves standard `UIPasteboard.generalPasteboard.string = text`.

---

### Component 2: `SubscriptionShareCodec` & Clean-URL Normalization

Create a pure-Kotlin codec in `shared/src/commonMain/kotlin/com/android/xrayfa/shared/subscription/SubscriptionShareCodec.kt` with zero platform dependencies:

```kotlin
sealed interface SubscriptionShareParseResult {
    data class Parsed(val url: String, val mark: String) : SubscriptionShareParseResult
    data object MismatchedNodeLink : SubscriptionShareParseResult
    data object Invalid : SubscriptionShareParseResult
}

object SubscriptionShareCodec {
    fun stripFragment(url: String): String
    fun format(url: String, mark: String): String
    fun parse(raw: String): SubscriptionShareParseResult
}
```

*   **`stripFragment(url)`**: `url.trim().substringBefore('#').trim()`.
*   **`format(url, mark)`**:
    1.  `val cleanUrl = stripFragment(url)`
    2.  `val cleanMark = mark.trim()`
    3.  If `cleanMark.isEmpty()`, return `cleanUrl`.
    4.  Encode `cleanMark` with RFC 3986 fragment percent-encoding: keep unreserved ASCII `A-Z`, `a-z`, `0-9`, `-`, `.`, `_`, `~`; encode every other UTF-8 byte as uppercase `%XX` (so space becomes `%20`, `+` becomes `%2B`, `#` becomes `%23`, `%` becomes `%25`, and CJK/emoji become `%XX` UTF-8 sequences).
    5.  Return `"$cleanUrl#$encodedMark"`. Because the fragment is pure ASCII, both `v2rayNG`'s `URI.fragment` and iOS `CIQRCodeGenerator` (which lacks ECI-26) round-trip it without corruption.
*   **`parse(raw)`**:
    1.  Trim input and strip leading BOM if present; if empty -> `Invalid`.
    2.  Extract lowercase scheme prefix before `://` (if any). If it matches a non-HTTP proxy node protocol (`vless`, `vmess`, `ss`, `ssr`, `trojan`, `hysteria2`, `hy2`, `socks`, `socks5`) -> `MismatchedNodeLink`.
    3.  Split on the first `#` into `rawBase` (trimmed) and `rawFragment` (nullable).
    4.  Validate `rawBase`: must pass `validateSubscriptionUrl(rawBase)` AND contain no internal whitespace or ASCII control characters (`<= 0x1F` or `0x7F`). If invalid -> `Invalid`.
    5.  Decode `rawFragment` leniently: iterate bytes/chars, decoding valid `%XX` hex pairs as UTF-8 sequences without converting `+` into space, and preserving literal `%` on malformed escapes (for example `#50% Off`) instead of throwing. Trim result.
    6.  Return `Parsed(url = rawBase, mark = decodedMark)`.
*   **Unified Paste & Save Normalization**:
    *   In `SharedSubscriptionEditSheet`, when the user edits/pastes into the Subscription URL field and the value contains `#` with a valid `http(s)://` prefix, or when Confirm is tapped: normalize `url` via `SubscriptionShareCodec.stripFragment(url)`; if `nickName` is currently blank and the pasted URL had a decodable `#fragment`, populate `nickName` with the decoded fragment.
    *   In `SubscriptionSyncManager.saveSubscriptionLocked`, also normalize `trimmedUrl = SubscriptionShareCodec.stripFragment(subscription.url)` on insert and update so Room never stores dirty `#fragment` URLs from any UI path. Existing Room rows already containing `#fragment` stay untouched until edited, preserving `SubscriptionDao.updateSubscriptionMetaIfUrlMatches` compatibility with zero DB migration.

---

### Component 3: Strict Entry-Point Scoped QR Scanner & Decompose Routing

1.  **Parameterized Navigation Config**:
    *   Add `@Serializable enum class QrScanTarget { Node, Subscription }` in `RootStackConfig.kt`.
    *   Update `RootStackConfig.QrScanner`:
        ```kotlin
        @Serializable
        data class QrScanner(val target: QrScanTarget = QrScanTarget.Node) : RootStackConfig
        ```
        (Default `QrScanTarget.Node` ensures forward/backward compatibility if an older serialized state or default constructor is invoked.)
    *   Update `RootComponent.StackChild.QrScanner(val target: QrScanTarget)`.
    *   Update `RootComponent`:
        *   `fun openQrScanner(target: QrScanTarget = QrScanTarget.Node)`
        *   `fun onQrScanResult(target: QrScanTarget, rawText: String)`
    *   Update `DefaultRootComponent`:
        *   `sameDestination(a, b)`: return `true` whenever `a is RootStackConfig.QrScanner && b is RootStackConfig.QrScanner` (and update `bringOrPush` so replacing an existing `QrScanner` updates its `target` rather than keeping a stale target or stacking two active camera sessions).
        *   `openQrScanner(target)`:
            *   When `target == QrScanTarget.Subscription`: push `RootStackConfig.QrScanner(QrScanTarget.Subscription)` on top of the current `Subscriptions` stack entry.
            *   When `target == QrScanTarget.Node`: select `RootTab.Config`, and if `Subscriptions` is currently on the stack (such as launching `ACTION_OPEN_SCAN` while the app was backgrounded on Subscriptions), use `stackNavigation.replaceAll(RootStackConfig.Idle, RootStackConfig.QrScanner(QrScanTarget.Node))` so popping returns cleanly to `Config` rather than `Subscriptions`.
        *   `openAgentScreen`: update exhaustive `when` for `is RootStackConfig.QrScanner`.
        *   `onQrScanResult(target, rawText)`:
            *   When `target == QrScanTarget.Subscription`: find the live `RootComponent.StackChild.Subscriptions` instance in `stack.value.backStack` (or `active` fallback) and call `subscriptionComponent.onQrScanResult(rawText)`.
            *   When `target == QrScanTarget.Node`: find `RootComponent.Child.Config` in `pages.value.items` and call `configComponent.onImportFromQr(rawText)`.
            *   Pop `QrScanner` via `navigateBack()`.

2.  **Scanner UI Mode Parity & Shared-Element Key Safety**:
    *   Update `AndroidAppShell.kt` (`AndroidRootAction.OpenQrScan`) to explicitly call `resolvedRoot.openQrScanner(QrScanTarget.Node)`.
    *   Update `SharedSubscriptionScreen`: change top-bar scan icon from `Icons.Filled.QrCode` to `Icons.Default.QrCodeScanner` and pass `onScanQr = { component.openQrScanner(QrScanTarget.Subscription) }` from `RootContent`.
    *   Update Android `QRCodeScannerScreen` (`androidApp/.../ScanQRScreen.kt`) to accept `title: String` and `permissionRequiredMessage: String` (matching `PlatformRootHooks.QrScannerScreen` and iOS `SharedQrScannerScreen.ios.kt`), so both platforms display localized mode-specific titles (`"Scan subscription QR"` vs. `"Scan node QR"`).
    *   In `RootContent.kt`, apply `TransitionDestinations.QR` only when `instance.target == QrScanTarget.Node` (using fade-only transition for `QrScanTarget.Subscription`), avoiding shared-element key collisions with `ConfigTabScreen`'s hidden overflow button.

3.  **Single-Link Node Import & `http://` Ghost-Node Prevention**:
    *   Keep `ConfigLinkImporter.importFromClipboard()` tolerant of mixed prose/whitespace tokens so clipboard batch import never regresses.
    *   Add a dedicated single-link method on `ConfigLinkImporter`:
        ```kotlin
        sealed interface SingleLinkImportResult {
            data class Imported(val strippedAllowInsecure: Boolean) : SingleLinkImportResult
            data object MismatchedSubscription : SingleLinkImportResult
            data object UnsupportedScheme : SingleLinkImportResult
            data object ParseFailed : SingleLinkImportResult
        }

        suspend fun importSingleLink(link: String): SingleLinkImportResult
        ```
    *   Classification rules inside `importSingleLink`:
        1.  Trim input; if blank -> `UnsupportedScheme`.
        2.  Extract lowercase scheme before `://`:
            *   `"https"` -> `MismatchedSubscription`.
            *   `"http"` -> inspect authority/path/query (stripping `#fragment`): if the path after host is non-empty and not `"/"` (e.g., `/sub`, `/api/v1/client`), OR a query string (`?`) is present -> `MismatchedSubscription` (preventing `HttpConfigParser` from silently saving a broken `:8080` HTTP proxy node). Bare `http://[user:pass@]host[:port][/][#remark]` proceeds to `HttpConfigParser`.
            *   Scheme not in `protocolsPrefix` -> `UnsupportedScheme`.
        3.  Strip legacy `allowInsecure`, parse via `parserFactory`, and persist via `nodeRepository.addNode`. Any parser exception returns `ParseFailed` (logging only `errorType` and `protocolPrefix`, never the raw link).
    *   Update `ConfigComponent`: replace/augment `onImportFromLink` with `onImportFromQr(link: String)` backed by `importSingleLink`, storing a typed `linkImportErrorKind: LinkImportErrorKind?` on `ConfigState` (removing hardcoded `"Invalid share link"`).

---

### Component 4: Pre-Filled `SharedSubscriptionEditSheet`, Error Dialogs & Observability

1.  **Pre-Filled Sheet Lifecycle & Validation (`SubscriptionState` + `SharedSubscriptionScreen`)**:
    *   Add fields to `SubscriptionState`:
        ```kotlin
        val sheetOpenedFromScan: Boolean = false
        val scanError: SubscriptionScanError? = null
        ```
        where `enum class SubscriptionScanError { MismatchedNodeLink, InvalidLink }`.
    *   Add `onQrScanResult(rawText: String)` and `dismissScanError()` to `SubscriptionComponent` / `DefaultSubscriptionComponent`:
        *   On `SubscriptionShareParseResult.Parsed(url, mark)`: update state with `sheetSubscription = EmptySubscription.copy(mark = mark, url = url)` (guaranteeing `id = 0` so `SubscriptionSyncManager` takes the insert branch), `sheetOpenedFromScan = true`, `sheetErrorKind = null`, `scanError = null`.
        *   On `MismatchedNodeLink` / `Invalid`: set `scanError` and log structured metadata (`entryMode=subscription`, `detectedFormat`, `failureReason`, `payloadBytes`).
    *   In `SharedSubscriptionEditSheet`:
        *   Accept `openedFromScan: Boolean`.
        *   Initialize `nameTouched = openedFromScan` so scanning a QR with no `#fragment` (blank `mark`) immediately displays `isError = true` with required-name supporting text (`Res.string.can_not_be_empty`) and requests focus on the Nickname field via `FocusRequester` + `LaunchedEffect`.
        *   Always show `isError = true` and `supportingText = duplicateMarkError` whenever `duplicateName` is true (even if `!nameTouched`), eliminating silently disabled Confirm buttons.
        *   Retain existing `mark`-only uniqueness (no duplicate-URL restriction).

2.  **Symmetric Localized Error Dialogs & Logging**:
    *   Display `SubscriptionState.scanError` in a `SharedDialog` on `SharedSubscriptionScreen` (avoiding collisions with `SubscriptionSyncOverlayHost` and the FAB), with a single confirm action labeled `labels.close` (`Res.string.edit_close`).
    *   Update `ConfigTabScreen`'s `linkImportError` dialog to render typed `LinkImportErrorKind` strings (including `MismatchedSubscription` guidance: *"This looks like a subscription link. Scan it from Subscriptions."*) and use `Res.string.edit_close` instead of `configLabels.cancelLabel`.
    *   Keep Android gallery decode failure (`BarcodeUtils.decodeQRCodeFromUri` returning `null`) surfacing `R.string.decode_qr_failed` toast inside `ScanQRScreen` without popping.
    *   Add all new localized strings across all 5 `:shared` resource locales (`values`, `values-zh-rCN`, `values-zh-rTW`, `values-ru-rRU`, `values-ko`).
    *   All QR scan, parse, and encode logs emit only structured credential-free keys: `entryMode`, `detectedFormat`, `failureReason`, `payloadBytes`, `errorType`.

## Alternatives Considered

### Alternative A: Export Using a Custom URI Scheme Wrapper (`xrayfa://`, `v2rayng://install-sub`, or `sub://`)

*   **Pros**: Explicitly separates subscription payloads from raw HTTP(S) URLs and makes subscription metadata fields (`name`, `remark`) structurally explicit.
*   **Cons**: Breaks interoperability with third-party clients that do not recognize the chosen scheme. Inventing `xrayfa://` prevents every external client from scanning XrayFA QR codes; emitting `sub://` or `v2rayng://install-sub` breaks clients that expect raw `https://` URLs. `v2rayNG` itself imports raw `http(s)://...#remark` via `AngConfigManager.importUrlAsSubscription`.
*   **Reason for Rejection**: Rejected by author: direct compatibility with `v2rayNG` and other proxy clients requires exporting standard `http(s)://...#<RFC3986-percent-encoded-mark>`.

### Alternative B: Support Third-Party Wrapper Unwrapping (`v2rayng://install-sub`, `sub://`) on Import in v1

*   **Pros**: Allows scanning subscription QR codes generated by web panels or iOS clients (such as Shadowrocket `sub://<base64>?remark=...`) that wrap URLs in custom schemes.
*   **Cons**: Third-party wrapper dialects vary widely across panels (`remark` vs. `remarks` vs. `name`, query vs. fragment, standard vs. URL-safe or percent-encoded Base64, double-encoded query parameters), expanding parser surface area and security edge cases (nested wrappers, non-HTTP targets) for a format XrayFA does not export or register as an OS deep link.
*   **Reason for Rejection**: Rejected by author: deferred out of v1 to keep parser scope minimal while covering `v2rayNG`'s standard `http(s)://...#remark` format.

### Alternative C: Cross-Entry Auto-Routing Scanner for Unambiguous Links

*   **Pros**: If a user scans an `https://` subscription QR from the Config tab or Android launcher shortcut (`ACTION_OPEN_SCAN`), the app could automatically navigate to Subscriptions and open the pre-filled Add Subscription sheet instead of displaying a mismatch error.
*   **Cons**: Introduces cross-stack navigation jumps (`Config` -> `Subscriptions` + one-shot draft handoff) and forces two different mental models (auto-routing for `https://`, entry-scoped disambiguation for `http://`).
*   **Reason for Rejection**: Rejected by author: strict entry-point scoping (Subscriptions scanner parses subscriptions; Config/shortcut scanner parses nodes) keeps navigation predictable and `http://` unambiguous, paired with actionable mismatch error dialogs.

### Alternative D: Add a 4th Trailing Icon or Split Card Actions into `[1-Tap Copy]` + `[More Menu]`

*   **Pros**: Adding a 4th icon or putting `Share QR`, `Edit`, and `Delete` inside a `MoreHoriz` overflow sheet would preserve 1-tap silent URL copy without opening a QR modal in public.
*   **Cons**: Four inline trailing icons crowd narrow screens and starve the subscription title/URL column; hiding `Edit` and `Delete` behind an overflow menu adds an extra tap to secondary actions and diverges from the existing 3-button subscription card layout.
*   **Reason for Rejection**: Rejected by author: repurposing the existing share/copy button to open `ShareQrDialog` (QR above, clipboard export below) keeps 3 inline icons and matches the node sharing dialog directly.

### Alternative E: Auto-Save and Auto-Refresh Immediately on Subscription QR Scan

*   **Pros**: Removes one confirmation tap when scanning a valid subscription QR code that carries a unique `#remark`.
*   **Cons**: `SubscriptionSyncManager` requires a unique non-blank `mark` and immediately sends an HTTP request (potentially carrying HWID and custom User-Agent). Auto-saving would fail on blank/duplicate names or issue unintended network requests if the user accidentally scanned an unrelated web QR code.
*   **Reason for Rejection**: Rejected by author: opening the pre-filled `SharedSubscriptionEditSheet` lets the user verify the URL and nickname before saving and fetching.

### Alternative F: Add a New `@Composable` Hook on `PlatformRootHooks` or Leave Node Sharing on Legacy Hooks

*   **Pros**: Leaving `PlatformRootHooks.ShareNode` and `XrayViewmodel.generateQRCode` untouched would avoid modifying `ConfigTabScreen`, `XrayViewmodel`, and node-sharing instrumentation tests.
*   **Cons**: Adding another `@Composable` method on `PlatformRootHooks` risks cross-module Compose compiler default-parameter `AbstractMethodError` crashes; keeping node sharing on the legacy path leaves two diverging `ShareQrDialog` pipelines, keeps iOS node QR encoding synchronous on the main thread, and keeps Android node sharing silently suppressed when QR encoding returns `null`.
*   **Reason for Rejection**: Rejected by author: unifying both subscription sharing and node sharing onto the `:shared` async QR encoder removes legacy hook duplication and fixes both platforms' existing QR sharing defects in one place.

### Alternative G: Pre-Fill URL Hostname for Blank Scanned Titles or Restrict Duplicate Normalized URLs

*   **Pros**: Auto-filling the URL host (such as `sub.example.com`) avoids typing when scanning a QR code without `#fragment`; warning or blocking duplicate normalized URLs prevents accidentally importing the same subscription twice.
*   **Cons**: Auto-filling a hostname can lead users to accidentally save generic domain names instead of deliberate labels; restricting duplicate URLs breaks legitimate workflows where the same subscription URL is paired with different `preNodeId`/`nextNodeId` proxy chains.
*   **Reason for Rejection**: Rejected by author: blank scanned titles stay empty with an immediate required-field prompt and focus so users name subscriptions explicitly, and duplicate URLs remain allowed under distinct nicknames.

--------------------------------------------------------------------------------

## Non-Functional Requirements

*   **Security & Privacy**:
    *   Subscription URLs frequently embed live bearer tokens in paths and queries. Error dialogs, snackbars, and logs (`Logger` / `AndroidLogExporter`) must never interpolate raw scanned payloads, decoded URLs, or raw `UrlCodec` exception strings.
    *   `ShareQrDialog` displays only `subscription.mark` (or `sanitizeNoticeLabel(subscription)` host fallback) as context, never raw tokenized paths.
    *   Android API 33+ clipboard writes from `ShareQrDialog` set `ClipDescription.EXTRA_IS_SENSITIVE = true` so the OS clipboard preview conceals subscription tokens and node credentials.
*   **Performance & Memory**:
    *   QR encoding executes off the main thread on `Dispatchers.Default` on both Android and iOS.
    *   Lowering the generated QR bitmap target from `1600x1600` (~10.2 MB) to `512x512` (~1.0 MB) cuts peak bitmap allocation by ~90% while preserving crisp module edges through `FilterQuality.None`.
*   **Backward Compatibility & Rollout**:
    *   No Room database schema migration is required. Existing stored `Subscription.url` rows that contain `#fragment` continue to match `SubscriptionDao.updateSubscriptionMetaIfUrlMatches` until edited, and always export cleanly because `SubscriptionShareCodec.format` strips stale fragments before appending `#<encoded-mark>`.
    *   `RootStackConfig.QrScanner` retains a default parameter `target: QrScanTarget = QrScanTarget.Node` for safe state deserialization.
    *   Zero new `@Composable` methods are added to `PlatformRootHooks` (and `ShareNode` is removed), eliminating cross-module Compose ABI risk.

--------------------------------------------------------------------------------

### Additional Resources

*   Upstream EGM brainstorm brief (`concepts_brief.md`) capturing the 7-lens Goldfish review.
*   `2dust/v2rayNG` subscription import behavior (`AngConfigManager.importUrlAsSubscription`: parses plain `http(s)://...#remark` via `java.net.URI.fragment`).

### Future Improvements

*   **Third-party subscription wrapper import**: If user feedback shows demand for scanning `v2rayng://install-sub?...` or `sub://<base64>?remark=...` QR codes from third-party panels, add a pre-unwrapper stage inside `SubscriptionShareCodec.parse` reusing `Base64Compat.decodeFlexible` with strict post-decode `http(s)://` validation.
*   **iOS gallery QR import**: Add `PHPickerViewController` + Vision `VNDetectBarcodesRequest` to `SharedQrScannerScreen.ios.kt` to reach full parity with Android's gallery QR import.
*   **Inline scanner rejection without camera restart**: Keep the camera session active with a throttled inline error banner for stray invalid QR codes rather than popping immediately on the first unrecognized frame.

--------------------------------------------------------------------------------

## Detailed Implementation Plan

### Target Files to Create/Modify

#### 1. `shared/build.gradle.kts` (Modify)
*   **Type / Scope**: Gradle Build Configuration
*   **Proposed Changes**: Add `implementation(libs.nayuki.qrcodegen)` to `androidMain.dependencies` so Android QR matrix generation lives inside `:shared`. Add `implementation(libs.zxing.core)` to `androidHostTest.dependencies` so `AndroidQrEncoderTest` runs as a `:shared` JVM host unit test.

#### 2. `androidApp/build.gradle.kts` (Modify)
*   **Type / Scope**: Gradle Build Configuration
*   **Proposed Changes**: Remove `implementation(libs.nayuki.qrcodegen)` from `:androidApp` dependencies (moved to `:shared/androidMain`). Keep `libs.zxing.cpp.android` and `testImplementation(libs.zxing.core)` for Android-side QR decoding and existing `QrUtilsTest`.

#### 3. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/platform/qr/QrBitmapEncoder.kt` (Create)
*   **Type / Scope**: KMP Common Platform Contract
*   **Proposed Changes**: Declare `expect fun encodeQrImageBitmap(contents: String, targetSizePx: Int = 512): ImageBitmap?` as the single cross-platform QR encoding entry point used by both subscription and node sharing.

#### 4. `shared/src/androidMain/kotlin/com/android/xrayfa/shared/platform/qr/AndroidQrEncoder.kt` (Create)
*   **Type / Scope**: KMP Android QR Encoder
*   **Proposed Changes**: Move `QrBitMatrix` and `ShareQrMatrixEncoder` from `androidApp` into `:shared/androidMain` (preserving 4-module quiet zone, Version 1–40 sizing, 8-mask evaluation, automatic ECC boost, and ECI-26 UTF-8 segment encoding for non-ASCII content). Implement `actual fun encodeQrImageBitmap(contents: String, targetSizePx: Int): ImageBitmap?` by encoding to `QrBitMatrix` at `targetSizePx` (default `512`), rasterizing to `android.graphics.Bitmap` (`ARGB_8888`, `0xFF000000` / `0xFFFFFFFF`), converting via `asImageBitmap()`, and returning `null` on empty input or encoding failure (such as QR Version 40 overflow).

#### 5. `androidApp/src/main/java/com/android/xrayfa/utils/ShareQrMatrixEncoder.kt` (Delete)
*   **Type / Scope**: Legacy Android QR Encoder Cleanup
*   **Proposed Changes**: Delete the duplicate encoder file after moving it to `shared/src/androidMain/kotlin/com/android/xrayfa/shared/platform/qr/AndroidQrEncoder.kt`.

#### 6. `androidApp/src/main/java/com/android/xrayfa/utils/BarcodeUtils.kt` (Modify)
*   **Type / Scope**: Android Barcode Utility Cleanup
*   **Proposed Changes**: Remove `internal fun createBitmap(matrix: QrBitMatrix)` and `BG_COLOR`/`FG_COLOR` constants (moved to `AndroidQrEncoder.kt`), keeping `decodeQRCodeFromUri` and its gallery decoding helpers intact.

#### 7. `shared/src/iosMain/kotlin/com/android/xrayfa/shared/platform/qr/IosQrEncoder.kt` (Modify)
*   **Type / Scope**: KMP iOS QR Encoder
*   **Proposed Changes**: Mark `encodeQrImageBitmap(contents: String, targetSizePx: Int): ImageBitmap?` as `actual fun`, update the default target raster size from `1600` to `targetSizePx` (default `512`) while preserving `CIQRCodeGenerator`, nearest-neighbor scaling (`kCGInterpolationNone`), and the 3-module padded quiet zone (4 modules total). Update KDoc comment referencing the retired `IosPlatformRootHooks.ShareNode`.

#### 8. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/platform/ClipboardWriter.kt` (Modify)
*   **Type / Scope**: KMP Common Platform Interface
*   **Proposed Changes**: Add default parameter `sensitive: Boolean = false` to `fun writeText(text: String, sensitive: Boolean = false)` so subscription URLs and node share links can mark clipboard entries sensitive without breaking existing call sites.

#### 9. `shared/src/androidMain/kotlin/com/android/xrayfa/shared/platform/AndroidClipboardWriter.kt` (Modify)
*   **Type / Scope**: Android Platform Implementation
*   **Proposed Changes**: Update `override fun writeText(text: String, sensitive: Boolean)`: when `sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU`, set `ClipDescription.EXTRA_IS_SENSITIVE = true` on `clipData.description.extras` before `clipboard.setPrimaryClip(clipData)`.

#### 10. `shared/src/iosMain/kotlin/com/android/xrayfa/shared/platform/IosClipboardWriter.kt` (Modify)
*   **Type / Scope**: iOS Platform Implementation
*   **Proposed Changes**: Update signature to `override fun writeText(text: String, sensitive: Boolean)` (keeping `UIPasteboard.generalPasteboard.string = text`).

#### 11. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/qr/ShareQrDialog.kt` (Modify)
*   **Type / Scope**: Shared Compose UI Dialog
*   **Proposed Changes**:
    *   Introduce `sealed interface ShareQrState { data object Loading; data class Ready(val bitmap: ImageBitmap); data object Unavailable }`.
    *   Update `ShareQrDialog` to accept `qrState: ShareQrState`, `title: String? = null`, `showStorageHint: Boolean`, `unavailableHint: String`, `copyLabel: String`, `onCopy: () -> Unit`, and `onDismiss: () -> Unit` (and keep a thin convenience overload accepting `bitmap: ImageBitmap?` if needed by existing tests, or update test call sites directly).
    *   Render optional `title` above the QR area, a fixed `1:1` loading indicator for `Loading`, `ExpandableShareQrCode(bitmap)` for `Ready`, and `unavailableHint` for `Unavailable` — always keeping the Clipboard Export `Button` enabled.
    *   Add `AsyncShareQrDialog(contents: String, title: String?, showStorageHint: Boolean, copyLabel: String, onCopy: () -> Unit, onDismiss: () -> Unit)`: runs `encodeQrImageBitmap(contents)` on `Dispatchers.Default` via `produceState`, logs `Logger.e("ShareQr", "QR encode failed: payloadBytes=..., errorType=...")` (no URL content) when encoding throws or returns `null`, and renders `ShareQrDialog`.

#### 12. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/subscription/SubscriptionShareCodec.kt` (Create)
*   **Type / Scope**: Shared Pure-Kotlin Domain Codec
*   **Proposed Changes**: Implement `SubscriptionShareCodec` (`stripFragment`, `format`, `parse`) and `SubscriptionShareParseResult` (`Parsed(url, mark)`, `MismatchedNodeLink`, `Invalid`):
    *   `format(url, mark)`: strips stale `#fragment`, emits `cleanUrl` if `mark.trim()` is empty, otherwise appends `#` + RFC 3986 percent-encoded UTF-8 bytes (`A-Za-z0-9-._~` unreserved, space -> `%20`, `+` -> `%2B`, `#` -> `%23`, `%` -> `%25`, non-ASCII -> uppercase `%XX`).
    *   `parse(raw)`: trims input and strips BOM; classifies non-HTTP node schemes (`vless`, `vmess`, `ss`, `ssr`, `trojan`, `hysteria2`, `hy2`, `socks`, `socks5`) as `MismatchedNodeLink`; splits on first `#`; validates base URL via `validateSubscriptionUrl` plus zero internal whitespace / ASCII control chars; leniently decodes `%XX` UTF-8 sequences in fragment without altering `+` and preserving literal characters on malformed `%` escapes.

#### 13. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/subscription/SubscriptionSyncManager.kt` (Modify)
*   **Type / Scope**: Shared Subscription Coordinator
*   **Proposed Changes**: Normalize `trimmedUrl = SubscriptionShareCodec.stripFragment(subscription.url)` inside `saveSubscriptionLocked` for inserts and updates so manual saves and pasted links always persist clean fragment-free URLs to Room without mutating existing rows until edited.

#### 14. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/config/ConfigLinkImporter.kt` (Modify)
*   **Type / Scope**: Shared Node Link Importer
*   **Proposed Changes**: Add `sealed interface SingleLinkImportResult { data class Imported(val strippedAllowInsecure: Boolean); data object MismatchedSubscription; data object UnsupportedScheme; data object ParseFailed }` and `suspend fun importSingleLink(link: String): SingleLinkImportResult`. Classify `https://` and `http://` links carrying a non-root path (`path.length > 1`) or query string (`?`) as `MismatchedSubscription` before delegating valid node links to `parserFactory` + `nodeRepository.addNode`. Keep `importFromClipboard()` tolerant of mixed prose tokens in clipboard text. Log failures using only `protocolPrefix` and `errorType` (zero raw URL content).

#### 15. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/navigation/RootStackConfig.kt` (Modify)
*   **Type / Scope**: Decompose Navigation Configuration
*   **Proposed Changes**: Add `@Serializable enum class QrScanTarget { Node, Subscription }` and convert `RootStackConfig.QrScanner` to `@Serializable data class QrScanner(val target: QrScanTarget = QrScanTarget.Node) : RootStackConfig`.

#### 16. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/navigation/RootComponent.kt` (Modify)
*   **Type / Scope**: Root Navigation Contract
*   **Proposed Changes**:
    *   Update `StackChild.QrScanner` to `class QrScanner(val target: QrScanTarget) : StackChild()`.
    *   Update `openQrScanner(target: QrScanTarget = QrScanTarget.Node)`.
    *   Add `fun onQrScanResult(target: QrScanTarget, rawText: String)`.

#### 17. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/navigation/DefaultRootComponent.kt` (Modify)
*   **Type / Scope**: Root Navigation Implementation
*   **Proposed Changes**:
    *   Update `childFactory` to construct `RootComponent.StackChild.QrScanner(config.target)`.
    *   Update `sameDestination(a, b)` so any two `RootStackConfig.QrScanner` configs match, and update `bringOrPush` so replacing an active `QrScanner` replaces its config with the new `target` (preventing stacked camera sessions).
    *   Update `openQrScanner(target)`: for `Subscription`, push `QrScanner(Subscription)` over `Subscriptions`; for `Node`, select `RootTab.Config` and replace any active `Subscriptions` stack with `Idle -> QrScanner(Node)` (fixing `ACTION_OPEN_SCAN` when backgrounded on Subscriptions).
    *   Update `openAgentScreen` exhaustive `when` for `is RootStackConfig.QrScanner`.
    *   Implement `onQrScanResult(target, rawText)`: route `Subscription` results to the live `StackChild.Subscriptions` component in `stack.value.backStack` (`onQrScanResult(rawText)`) and `Node` results to `Child.Config` in `pages.value.items` (`onImportFromQr(rawText)`), then pop `QrScanner` via `navigateBack()`.

#### 18. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/navigation/SubscriptionState.kt` (Modify)
*   **Type / Scope**: Subscription Presentation State
*   **Proposed Changes**: Add `enum class SubscriptionScanError { MismatchedNodeLink, InvalidLink }`, plus `sheetOpenedFromScan: Boolean = false` and `scanError: SubscriptionScanError? = null` on `SubscriptionState`.

#### 19. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/navigation/SubscriptionTabComponent.kt` & `DefaultSubscriptionComponent.kt` (Modify)
*   **Type / Scope**: Subscription Component Contract & Implementation
*   **Proposed Changes**:
    *   Add `fun onQrScanResult(rawText: String)` and `fun dismissScanError()` to `SubscriptionComponent`.
    *   In `DefaultSubscriptionComponent.onQrScanResult(rawText)`: call `SubscriptionShareCodec.parse(rawText)`. On `Parsed(url, mark)`, open `sheetSubscription = EmptySubscription.copy(mark = mark, url = url)` (`id = 0`) with `sheetOpenedFromScan = true`, `sheetErrorKind = null`, `scanError = null`. On `MismatchedNodeLink` / `Invalid`, set `scanError` and log credential-free metadata (`entryMode=subscription`, `detectedFormat`, `failureReason`, `payloadBytes`).
    *   Reset `sheetOpenedFromScan = false` inside `openAddSheet()`, `openEditSheet()`, `closeSheet()`, and after `SaveSubscriptionResult.Saved`.

#### 20. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/navigation/ConfigState.kt`, `ConfigTabComponent.kt` & `DefaultConfigComponent.kt` (Modify)
*   **Type / Scope**: Config Component State, Contract & Implementation
*   **Proposed Changes**:
    *   Add `enum class LinkImportErrorKind { MismatchedSubscription, UnsupportedScheme, InvalidLink }` and replace/augment `ConfigState.linkImportError: String?` with `linkImportErrorKind: LinkImportErrorKind? = null` (eliminating hardcoded English `"Invalid share link"`).
    *   Add `fun onImportFromQr(link: String)` (backed by `ConfigLinkImporter.importSingleLink`, logging credential-free `entryMode=node`, `failureReason`, `payloadBytes`) and `fun exportNodeShareLink(nodeId: Int, expectedLink: String, onDone: (Boolean) -> Unit)` (re-verifying `nodeRepository.loadLinksById(nodeId)` still exists, `canShareConfiguration`, and `configurationShareLink() == expectedLink` before writing to `ClipboardWriter` with `sensitive = true`, preserving `XrayViewmodel.exportConfigToClipboard`'s persistence check).

#### 21. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/subscription/SharedSubscriptionScreen.kt` (Modify)
*   **Type / Scope**: Shared Subscriptions UI
*   **Proposed Changes**:
    *   Switch top-bar scan icon from `Icons.Filled.QrCode` to `Icons.Default.QrCodeScanner`.
    *   Switch card trailing share icon from `Icons.Outlined.ContentCopy` to `Icons.Outlined.Share` (`contentDescription = labels.shareSubscriptionUrl`).
    *   Track `shareSubscriptionId: Int?` resolved against `state.subscriptions`, rendering `AsyncShareQrDialog` with formatted `SubscriptionShareCodec.format(sub.url, sub.mark)`, dialog title `sub.mark.ifBlank { sanitizeNoticeLabel(sub) }`, `showStorageHint = false`, `copyLabel = labels.clipboardExport`, and `onCopy` calling `clipboardWriter.writeText(shareLink, sensitive = true)`, dismissing the dialog, and setting `copiedMessage = labels.subscriptionUrlCopied`.
    *   Render `state.scanError` in a `SharedDialog` (confirm action `labels.close`) with localized mismatch/invalid guidance.
    *   Update `SharedSubscriptionEditSheet`: accept `openedFromScan: Boolean`; initialize `nameTouched = openedFromScan`; request focus on Nickname via `FocusRequester` when `openedFromScan && nickName.isBlank()`; show `isError = true` and `supportingText` (`duplicateMarkError` whenever `duplicateName` is true even before typing, or `labels.cannotBeEmpty` when `nameTouched && nameMissing`); on URL paste/change containing `#` with valid `http(s)://` prefix, strip `#fragment` and fill blank `nickName` from the decoded fragment.

#### 22. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/ConfigTabScreen.kt` (Modify)
*   **Type / Scope**: Shared Config Tab UI
*   **Proposed Changes**:
    *   Replace `platformHooks.ShareNode` with `shareNodeId: Int?` resolved against `component.nodeById(id)` rendering `AsyncShareQrDialog` (displaying `node.remark?.ifBlank { node.address } ?: node.address` as title, `showStorageHint = node.isManagedXDrive`, `copyLabel = configLabels.shareLabel`, and `onCopy` invoking `component.exportNodeShareLink(...)` + dismissing dialog).
    *   Update `configState.linkImportErrorKind` `SharedDialog` to map each enum value to localized strings and use `Res.string.edit_close` instead of `configLabels.cancelLabel`.

#### 23. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/RootContent.kt` (Modify)
*   **Type / Scope**: Root Navigation Host UI
*   **Proposed Changes**:
    *   Pass `onScanQr = { component.openQrScanner(QrScanTarget.Subscription) }` to `SharedSubscriptionScreen` and `onOpenQrScanner = { component.openQrScanner(QrScanTarget.Node) }` to `ConfigTabScreen`.
    *   In `is RootComponent.StackChild.QrScanner`: pass `onResult = { result -> component.onQrScanResult(instance.target, result) }`, pass mode-specific localized `title` (`"Scan subscription QR"` vs. `"Scan node QR"`), and apply `TransitionDestinations.QR` only when `instance.target == QrScanTarget.Node` (fade-only for `Subscription`).

#### 24. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/platform/PlatformRootHooks.kt`, `androidApp/src/main/java/com/android/xrayfa/ui/AndroidPlatformRootHooks.kt` & `shared/src/iosMain/kotlin/com/android/xrayfa/shared/ui/platform/IosPlatformRootHooks.kt` (Modify)
*   **Type / Scope**: Platform Hook Cleanup & Scanner Title Passthrough
*   **Proposed Changes**:
    *   Remove `ShareNode` from `PlatformRootHooks`, `DefaultPlatformRootHooks`, `AndroidPlatformRootHooks`, and `IosPlatformRootHooks`.
    *   In `AndroidPlatformRootHooks.QrScannerScreen`, forward `title` and `permissionRequiredMessage` into `QRCodeScannerScreen`.

#### 25. `androidApp/src/main/java/com/android/xrayfa/ui/component/ScanQRScreen.kt` & `androidApp/src/main/java/com/android/xrayfa/ui/AndroidAppShell.kt` (Modify)
*   **Type / Scope**: Android Scanner UI & Shortcut Wiring
*   **Proposed Changes**:
    *   Update `QRCodeScannerScreen` to accept `title: String` and `permissionRequiredMessage: String` (replacing hardcoded `R.string.scan_qr_title` / `R.string.scan_qr_permission_desc` defaults) so mode-specific titles match iOS.
    *   In `AndroidAppShell.kt`, pass `QrScanTarget.Node` explicitly to `resolvedRoot.openQrScanner(QrScanTarget.Node)` for `AndroidRootAction.OpenQrScan`.

#### 26. `androidApp/src/main/java/com/android/xrayfa/viewmodel/XrayViewmodel.kt` (Modify)
*   **Type / Scope**: Legacy Android ViewModel Cleanup
*   **Proposed Changes**: Remove unused node QR state and methods (`_qrcodeBitmap`, `qrBitmap`, `shareNodeId`, `shareUrl`, `shareJob`, `generateQRCode`, `exportConfigToClipboard`, `dismissDialog`) and unused `ShareQrMatrixEncoder`/`BarcodeUtils` imports now owned by `:shared`.

#### 27. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/subscription/SubscriptionUiLabels.kt`, `ConfigUiLabels.kt`, `SettingsUiLabels.kt`, `RememberUiLabels.kt` & 5 Locale `strings.xml` Files (Modify)
*   **Type / Scope**: Shared Localization & UI Labels (`values`, `values-zh-rCN`, `values-zh-rTW`, `values-ru-rRU`, `values-ko`)
*   **Proposed Changes**: Add localized strings across all 5 locales and wire into UI label holders:
    *   `scan_subscription_qr_title` / `scan_node_qr_title`
    *   `qr_generate_unavailable` (oversized/failed QR fallback hint)
    *   `scan_error_mismatched_node_link` (node QR scanned in Subscriptions)
    *   `scan_error_mismatched_subscription_link` (subscription QR scanned in Config)
    *   `scan_error_invalid_subscription_link` (invalid subscription QR)
    *   `scan_error_unsupported_node_link` / `scan_error_invalid_node_link` (replacing hardcoded `"Invalid share link"`)
    *   Expose `clipboardExport`, `cannotBeEmpty`, `qrUnavailable`, and scan error labels on `SubscriptionUiLabels` / `ConfigUiLabels`.

#### 28. Test Files (Create / Move / Modify)
*   **`shared/src/commonTest/kotlin/com/android/xrayfa/shared/subscription/SubscriptionShareCodecTest.kt` (Create)**: Unit tests covering `format` and `parse` round-trips, space -> `%20` (not `+`), literal `+` -> `%2B` round-trip, CJK/emoji UTF-8 encoding, blank mark omitting `#`, stale `#fragment` stripping, query tokens preserved verbatim, malformed `%` leniency (`#50% Off`), BOM/whitespace handling, non-HTTP node schemes classified as `MismatchedNodeLink`, and invalid/control-char URLs classified as `Invalid`.
*   **`shared/src/androidHostTest/kotlin/com/android/xrayfa/shared/platform/qr/AndroidQrEncoderTest.kt` (Create, replacing `androidApp/src/test/java/com/android/xrayfa/utils/ShareQrMatrixEncoderTest.kt` which is Deleted)**: Preserve all 3 existing ZXing quiet-zone/UTF-8/compact-version assertions, plus add subscription URL round-trip and >2,953-byte overflow returning `null` without throwing.
*   **`shared/src/commonTest/kotlin/com/android/xrayfa/shared/config/ConfigLinkImporterTest.kt` (Modify)**: Add tests for `importSingleLink` covering `https://` -> `MismatchedSubscription`, `http://host/sub?token=x` -> `MismatchedSubscription`, bare `http://user:pass@host:8080#proxy` -> `Imported`, unknown scheme -> `UnsupportedScheme`, and non-regression of multi-line mixed-text `importFromClipboard()`.
*   **`shared/src/commonTest/kotlin/com/android/xrayfa/shared/navigation/DefaultRootComponentStackTest.kt` & `FakeRootChildren.kt` (Modify)**: Update fakes for new `ConfigComponent` / `SubscriptionComponent` / `RootComponent` methods; test `openQrScanner(Subscription)` vs `openQrScanner(Node)`, `ACTION_OPEN_SCAN` while `Subscriptions` is active clearing `Subscriptions`, `sameDestination()` replacing active scanner without stacking two scanners, and `onQrScanResult` delivery to the live `SubscriptionComponent` vs `ConfigComponent`.
*   **`shared/src/commonTest/kotlin/com/android/xrayfa/shared/navigation/DefaultSubscriptionComponentTest.kt` & `SubscriptionSyncManagerTest.kt` (Modify)**: Test `onQrScanResult` opening pre-filled sheet with `id == 0` and `sheetOpenedFromScan == true`, `MismatchedNodeLink`/`Invalid` setting and dismissing `scanError`, and `SubscriptionSyncManager.saveSubscription` stripping `#fragment` cleanly.
*   **`androidApp/src/androidTest/java/com/android/xrayfa/ShareQrDialogInteractionTest.kt`, `XDriveBasicShareInteractionTest.kt` & `XDriveSharingInteractionTest.kt` (Modify)**: Update `ShareQrDialog` test call sites for `ShareQrState.Ready(bitmap)` and replace removed `AndroidPlatformRootHooks.ShareNode` calls in XDrive instrumentation tests with the unified `commonMain` node share dialog + `ConfigComponent.exportNodeShareLink`, preserving all XDrive storage-hint, QR decode, and clipboard assertions.

### Verification Plan

*   **Compilation & Unit Tests (JVM / KMP Host)**:
    *   `./gradlew :shared:testAndroidHostTest` (runs `SubscriptionShareCodecTest`, `AndroidQrEncoderTest`, `ConfigLinkImporterTest`, `DefaultRootComponentStackTest`, `DefaultSubscriptionComponentTest`, `SubscriptionSyncManagerTest`).
    *   `./gradlew :androidApp:testDebugUnitTest` (verifies `:androidApp` builds without `nayuki.qrcodegen` directly and passes `QrUtilsTest`, `AndroidRootActionCoordinatorTest`, and remaining ViewModel tests).
    *   `./gradlew :androidApp:compileDebugAndroidTestKotlin` (verifies updated `ShareQrDialogInteractionTest`, `XDriveBasicShareInteractionTest`, and `XDriveSharingInteractionTest` compile cleanly).
    *   `./gradlew :shared:compileKotlinIosSimulatorArm64` (on macOS, verifies `IosQrEncoder.kt`, `IosClipboardWriter.kt`, `IosPlatformRootHooks.kt`, and `SharedQrScannerScreen.ios.kt` compile cleanly for iOS).
*   **Manual / Cross-Client Integration Checks**:
    *   Generate a subscription QR code containing spaces and Chinese characters in the nickname on Android and iOS; scan it with `v2rayNG` and confirm both URL and decoded nickname import without `+` artifacts.
    *   Scan that same QR code from XrayFA Subscriptions screen on Android (camera + gallery) and iOS (camera); confirm pre-filled sheet opens with clean URL, decoded nickname, and zero network requests until Confirm is tapped.
    *   Scan a subscription QR with no `#fragment` and one with a duplicate nickname; verify immediate required/duplicate validation feedback and focus on Nickname.
    *   Scan an `https://` link and an `http://host/sub?token=abc` link from Config tab and Android `ACTION_OPEN_SCAN` shortcut (including while backgrounded on Subscriptions); verify localized mismatch dialog with no URL/token text and zero bogus HTTP proxy nodes created.
    *   Scan a `vless://` link from Subscriptions; verify localized mismatch dialog.
    *   Copy a subscription link from `ShareQrDialog`, verify Android 13+ clipboard preview masks sensitive content, paste into Add Subscription manually, and confirm `#fragment` is stripped from URL and populates blank Nickname.

--------------------------------------------------------------------------------

*Drafted with EGM*
