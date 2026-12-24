# Direct Xray JSON Config Editor & Node-to-JSON Forking

*   **Author:** q7df1
*   **Status:** Approved (EGM Audited)
*   **Date:** 2026-12-24
*   **Issue:** https://github.com/Q7DF1/XrayFA/issues/617

--------------------------------------------------------------------------------

## Overview

Power users in XrayFA often need direct access to native `xray-core` JSON capabilities that cannot be expressed through standard share-link URI formats or the manual node form—for example, adding a custom `freedom` outbound (for TLS fragmentation, UDP noise, `dialerProxy` chaining, or specialized direct routing), tweaking unsupported transport options, or authoring custom routing rules.

Today, XrayFA exposes two disconnected and incomplete surfaces:

1.  **Read-only Outbound Preview (`SharedEditScreen`)**: Ordinary share-link nodes offer a read-only "Preview outbound JSON" dialog that shows only a single outbound object and provides no path to fork the node into an editable full Xray JSON configuration.
2.  **Minimal JSON Import Form (`JsonConfigEditScreen` + `JsonVpnConfig`)**: Although XrayFA already stores full local JSON configs (`Node(protocolPrefix = "json-config")`) across Android and iOS, the screen is labeled "Import JSON file", uses a cramped `280.dp` proportional-font text field with no copy/paste/format toolbar, collapses distinct validation errors into a single generic message, rejects single-outbound snippets, and triggers false-positive `INBOUND_REQUIRED` errors whenever `routing.rules` contains any `inboundTag` (even when `inbounds` is empty or the tag belongs to a management inbound such as `api`).

This design closes Issue #617 with minimal complexity, zero Room schema migrations, and zero new third-party dependencies:

1.  **Fix `JsonVpnConfig` Inbound Resolution, Diagnostics & Wrapping (`:domain`)**: Ignore management/non-VPN inbounds (`dokodemo-door` / `api`) and unmatched rule tags during auto-adoption, auto-adopt unambiguous single client or `tun` inbounds, emit credential-free structural error details (`line:col`, offending key/tag/port, `MISSING_OUTBOUNDS`), and provide safe `formatPretty` and single-outbound wrapping helpers.
2.  **Single Canonical Node-to-JSON Fork Path (`:domain` + `:shared`)**: Add `AbstractConfigParser.buildEditableJsonTemplate(startOptions)` using `XrayJson` (identical across Android and iOS) without XrayFA-internal inbounds or internal `api`/`dns-out` rules, wired through a single Bundle-safe navigation route `RootStackConfig.JsonConfigEdit(nodeId, sourceNodeId)` from both `SharedEditScreen`'s Preview dialog and `SharedConfigNodeRow`'s action sheet.
3.  **Upgrade `JsonConfigEditScreen` into a Clean Plain-Text JSON Editor (`:shared`)**: Pinned top-bar Save button, responsive monospace editor with `imePadding()`, Paste / Copy (`sensitive = true`, hidden on managed XDRIVE fallback records) / Format / Import File toolbar, one-tap single-outbound Wrap banner, lenient inbound tag chips (hidden when empty), and localized diagnostic messages across all 5 locales.

## The Problem

Four concrete gaps currently block users trying to customize `xray-core` JSON in XrayFA:

1.  **Broken `inboundTag` requirement on JSON import**: `JsonVpnConfig.prepare()` fails with `INBOUND_REQUIRED` whenever `selected == null && rules.any { it.containsKey("inboundTag") }`. If a config omits `inbounds` or has an `api` rule without a matching VPN inbound, the UI shows zero tag chips while labeling the field `VPN inbound tag (optional)` and refusing to save. Additionally, `JsonVpnConfig.inboundTags(text)` invokes full `inspect(text)`, hiding chips whenever any unrelated field fails validation.
2.  **No path from an existing node to an editable JSON config**: Ordinary nodes only render a read-only outbound snippet. Naively dumping `AbstractConfigParser.parse()` into `JsonConfigEditScreen` would fail immediately because `parse()` emits `tun`/`socks`/`api` inbounds (triggering `CONFLICT`) and `api`/`dns-out` routing rules (triggering `INBOUND_REQUIRED`).
3.  **Single-outbound snippets and diagnostics are opaque**: Pasting a standalone `freedom` outbound (`{"protocol": "freedom", ...}`) fails with generic `INVALID_CONFIG`, and existing `JsonConfigError` codes (`INVALID_JSON`, `DUPLICATE_KEY`, `TOO_DEEP`) are all collapsed into `json_config_invalid` in `jsonConfigErrorText`.
4.  **Cramped editor UX and misleading entry name**: The Config tab menu item is labeled `"Import JSON file"` rather than `"JSON configuration"`, and `JsonConfigEditScreen` uses a fixed `280.dp` proportional-font text field with Save at the bottom of the scroll view and no Copy, Paste, or Format controls for PC clipboard-sync workflows (e.g., KDE Connect).

## Goals

*   Fix `JsonVpnConfig.prepare()` so configs with no matching client `inboundTag` (empty `inbounds`, unmatched tags, or `api`/`dokodemo-door` management rules) succeed by injecting `xrayfa-vpn`, while unambiguous single client inbounds or single `tun` inbounds (tagged or untagged) are auto-adopted and genuine multi-inbound ambiguities fail with the exact conflicting tag names.
*   Allow users to fork any saved ordinary node (non-`isJsonConfig`, non-`isManagedXDrive`, non-`isUnsupportedProtocol`) into a new, immediately savable `json-config` node from either `SharedEditScreen`'s Outbound Preview dialog or `SharedConfigNodeRow`'s action sheet.
*   Keep managed XDRIVE nodes (`node.isManagedXDrive`) strictly excluded from JSON forking, and hide the Copy button in `JsonConfigEditScreen` if a managed XDRIVE fallback record is ever opened there, preserving cloud credential isolation.
*   Upgrade `JsonConfigEditScreen` with a pinned Save action, responsive monospace text field, Paste / Copy (`sensitive = true`) / Format / Import File toolbar, single-outbound Wrap banner, lenient inbound tag chips (hidden when empty), and credential-free diagnostics across all 5 locales (`en`, `zh-rCN`, `zh-rTW`, `ru-rRU`, `ko`).
*   Preserve existing UI test locators, zero Room schema migrations, and zero new third-party or Material icon dependencies (`AGENT.md` R-1, R-9, R-10).

## Non-Goals

*   Building a visual tree-style JSON editor (the issue author confirmed plain-text JSON with copy/paste is sufficient).
*   Mutating ordinary share-link nodes in place into hybrid URL+JSON records, or forking unsaved in-progress forms (forking operates on saved nodes via Bundle-safe `sourceNodeId` so state survives Android configuration changes cleanly).
*   Adding a runtime-prepared JSON preview dialog (avoids exposing live local SOCKS credentials in UI/clipboard and keeps `ConfigComponent` minimal).
*   Adding a custom discard-confirmation dialog on Back (keeps navigation consistent with `SharedEditScreen` and preserves Android predictive-back animations).
*   Relaxing `JsonVpnConfig.prepare()` security/privacy boundaries (1 MiB limit, depth <= 64, duplicate-key rejection, external-file/file-log rejection, VPN inbound ownership, and app-controlled DNS servers).

## Critical User Journeys (CUJs)

### CUJ 1: Fork an Existing Saved Node to Add an Extra `freedom` Outbound

*   **Given**: The user has a saved ordinary node named `"Helsinki"` (e.g., VLESS from a subscription or manual entry).
*   **When**: The user taps `"Copy as JSON"` in `"Helsinki"`'s Config action sheet (or opens `"Helsinki"` in `SharedEditScreen`, taps `"Preview outbound JSON"`, and taps `"Edit as full JSON"`).
*   **Then**:
    *   `JsonConfigEditScreen` opens as a new JSON config (`id = 0`, `sourceNodeId = node.id`) pre-filled with name `"Helsinki (JSON)"` and a pretty-printed Xray JSON containing the primary proxy outbound at `outbounds[0]` (with Mux and optional pre/next proxy hops), `direct` (`freedom`), `block` (`blackhole`), and the user's current routing rules (without internal `tun`/`socks`/`api` inbounds or internal `api`/`dns-out` rules).
    *   The user edits inline or uses **Copy** / **Paste** / **Format** to append a custom `freedom` outbound (e.g., with `fragment` settings).
    *   Tapping top-bar **Save** validates via `JsonVpnConfig.prepare()`, saves a new `json-config` node without touching `"Helsinki"`, and returns to the Config list.

### CUJ 2: Paste a Standalone `freedom` Outbound Snippet

*   **Given**: The user opens `"JSON configuration"` from the Config tab menu with `{"protocol": "freedom", "tag": "direct", "settings": {"fragment": {"packets": "tlshello"}}}` on the clipboard.
*   **When**: The user taps **Paste**.
*   **Then**:
    *   The editor detects an outbound-shaped object missing top-level `outbounds` (while rejecting inbound-shaped objects carrying `listen`/`port`/`sniffing`/`allocate` or `tun`/`dokodemo-door`) and displays an inline banner with a **Wrap** button.
    *   Tapping **Wrap** converts the text to pretty-printed `{"outbounds": [ ... ]}`.
    *   The user names the config and taps **Save**; no `inboundTag` error blocks saving.

### CUJ 3: Import a Full Xray JSON Config Containing `routing.rules[].inboundTag`

*   **Given**: The user pastes or imports a full Xray JSON config.
*   **When**:
    *   **Case A**: `routing.rules` references `"api"` (or `inbounds` is empty, or `inbounds` contains `dokodemo-door` `"api"` plus an unreferenced `"socks"` inbound).
    *   **Case B**: `inbounds` contains a single client inbound `"socks-in"` referenced by `routing.rules` (or a single `tun` inbound, tagged or untagged).
    *   **Case C**: `inbounds` contains two client inbounds (`"socks-in"`, `"http-in"`) both referenced by `routing.rules`, and the user leaves `inboundTag` unselected.
*   **Then**:
    *   **Case A**: `prepare()` ignores management/unmatched rule tags and succeeds by injecting `xrayfa-vpn` (never hijacking `"api"`).
    *   **Case B**: `prepare()` unambiguously auto-adopts `"socks-in"` (or the single `tun` inbound) when `inboundTag` is left blank, and **Save** succeeds cleanly.
    *   **Case C**: **Save** fails with `INBOUND_REQUIRED` listing `"socks-in, http-in"`, and both tags appear as selectable `FilterChip`s below the editor.

### CUJ 4: Clear, Credential-Free Diagnostics & XDRIVE Secret Isolation

*   **Given**: The user enters invalid JSON, duplicate keys, missing `outbounds`, or port/TUN conflicts; or opens a managed XDRIVE node.
*   **Then**:
    *   Diagnostics report specific, credential-free structural details (`line:col` for syntax errors—never raw `SerializationException.message` snippets—plus offending key, field, port, or tag names).
    *   Managed XDRIVE nodes never show `"Copy as JSON"` or `"Edit as full JSON"`, and hide the editor's **Copy** button if opened via the non-editable Mux fallback path.

## Technical Plan (Architecture)

```mermaid
flowchart TD
    CfgMenu["ConfigTabScreen (Menu: JSON configuration)"] -->|"openJsonConfigEdit(0, 0)"| Root["DefaultRootComponent"]
    NodeRow["SharedConfigNodeRow (Copy as JSON row)"] -->|"openJsonConfigEdit(0, node.id)"| Root
    EditPreview["SharedEditScreen (Preview dialog -> Edit as full JSON)"] -->|"openJsonConfigEdit(0, nodeId)"| Root

    Root --> Stack["RootStackConfig.JsonConfigEdit(nodeId, sourceNodeId)"]
    Stack --> Screen["JsonConfigEditScreen (commonMain)"]

    Screen -->|"sourceNodeId > 0"| CfgFork["ConfigComponent.buildEditableJsonForNode(sourceNodeId)"]
    CfgFork -->|"VpnStartOptionsResolver + AbstractConfigParser"| Template["buildEditableJsonTemplate() via XrayJson"]

    Screen -->|"Paste / Copy / Format / File / Wrap"| Tools["ClipboardReader / ClipboardWriter / JsonVpnConfig"]
    Screen -->|"Debounced Dispatchers.Default"| Draft["JsonVpnConfig.analyzeDraft(text)"]
    Screen -->|"Top-bar Save"| Save["ConfigComponent.onSaveJsonConfig"]
    Save -->|"prepare() + JsonConfigEditor.save()"| Repo["Room NodeRepository (json-config://)"]
```

### Detailed File-by-File Plan

#### 1. `domain/src/commonMain/kotlin/com/android/xrayfa/config/JsonVpnConfig.kt` (Modify)
*   Add `MISSING_OUTBOUNDS` to `JsonConfigError`; add optional `val detail: String? = null` to `JsonConfigException`.
*   Add `data class JsonDraftAnalysis(val inboundTags: List<String> = emptyList(), val canWrapSingleOutbound: Boolean = false)` and `fun analyzeDraft(text: String): JsonDraftAnalysis` (single pass guarded by `MAX_BYTES` and depth `<= 64`, stripping BOM `\uFEFF`, parsing leniently via `Json.parseToJsonElement` so tag chips stay visible during editing).
*   Update `inboundTags(text: String)` to delegate to `analyzeDraft(text).inboundTags`.
*   Extract a shared structural scanner (`scanStructure(input)`) checking size, depth `<= 64`, unterminated strings (computing 1-based `line:col`), and duplicate keys (passing capped key name in `detail`). For `Json.parseToJsonElement` failures, extract only a numeric offset via `Regex("offset\\s+(\\d+)")` and convert to `"$line:$col"` (never passing `e.message`).
*   Update `inspect(text)`: emit `MISSING_OUTBOUNDS` when `outbounds` is absent/empty; include field name in `EXTERNAL_FILE`; include duplicate tag name in `CONFLICT`.
*   Update `prepare(text, transport, inboundTag)`:
    *   Identify management inbounds (`protocol == "dokodemo-door"` or `tag == "api"`).
    *   Collect `referencedClientRuleTags` from `routing.rules` excluding rules targeting `outboundTag == "api"`.
    *   Compute `matchedRuleTags = originalInbounds.filterNot(::isManagementInbound).mapNotNull { it.string("tag") }.filter { it in referencedClientRuleTags }`.
    *   Resolve `adoptedIndex: Int?` and `effectiveTag: String`:
        *   If `selected != null`: find matching index in `originalInbounds`, else throw `INBOUND_REQUIRED(selected)`.
        *   Else if `matchedRuleTags.size == 1`: adopt that single matching inbound index and tag.
        *   Else if `matchedRuleTags.size > 1`: throw `INBOUND_REQUIRED(matchedRuleTags.joinToString(", "))`.
        *   Else (`matchedRuleTags.isEmpty()`): if `originalInbounds` has exactly 1 inbound with `protocol == "tun"`, adopt that index (reusing its non-blank tag or assigning `unique("xrayfa-vpn")`); otherwise `adoptedIndex = null` and `effectiveTag = unique("xrayfa-vpn")`.
    *   Build `others` by index exclusion (`originalInbounds.filterIndexed { idx, _ -> idx != adoptedIndex }`) and `original` from `adoptedIndex`, handling untagged single `tun` inbounds cleanly. Include conflicting port or `"tun"` in `CONFLICT` `detail`.
*   Add `formatPretty(text: String): String` (runs `scanStructure` + `Json.parseToJsonElement` + 2-space pretty print) and `wrapOutboundSnippet(text: String): String` (rejects inbound-shaped objects containing `listen`, `port`, `sniffing`, `allocate`, or `protocol in setOf("tun", "dokodemo-door")`).

#### 2. `domain/src/commonMain/kotlin/com/android/xrayfa/parser/AbstractConfigParser.kt` (Modify)
*   Add `includeInternalRules: Boolean = true` parameter to `getBaseRoutingObject(settings, tcpOnlyProxy = false, includeInternalRules = true)` (omitting the internal `DNS Traffic` rule and `api` rule when `false`).
*   Add `suspend fun buildEditableJsonTemplate(startOptions: CoreStartOptions): String`:
    *   Builds `outbounds` with primary `"proxy"` outbound at index `0` (before `pre-node` so unmatched traffic never falls back to `pre-node`), ensuring `dialerProxy` creates `StreamSettingsObject(sockopt = Sockopt(dialerProxy = pre.tag))` when `outbound.streamSettings == null`, plus `pre?`, `next?`, `direct` (`freedom`), and `block` (`blackhole`). Omits `dns-out` and `api`.
    *   Builds `routing` with `includeInternalRules = false`, filtering out any custom user rules with `outboundTag in setOf("dns-out", "api")` and removing internal tags (`"tun"`, `"socks"`, `"http"`, `"api"`) from rule `inboundTag` arrays (dropping rules whose `inboundTag` becomes empty).
    *   Encodes `XrayConfiguration(inbounds = emptyList(), outbounds = outbounds, routing = routing, log = getBaseLogObject(settings))` directly with `XrayJson.encodeToString(XrayConfiguration.serializer(), ...)` (identical on Android and iOS), removes `"inbounds"` from the top-level `JsonObject`, and pretty-prints via `JsonVpnConfig.formatPretty(...)`.

#### 3. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/navigation/RootStackConfig.kt`, `RootComponent.kt` & `DefaultRootComponent.kt` (Modify)
*   Update `RootStackConfig.JsonConfigEdit(val nodeId: Int = 0, val sourceNodeId: Int = 0)`, `RootComponent.StackChild.JsonConfigEdit(val nodeId: Int, val sourceNodeId: Int = 0)`, `openJsonConfigEdit(nodeId: Int = 0, sourceNodeId: Int = 0)`, and `DefaultRootComponent` wiring (`childFactory`, `openJsonConfigEdit`, `openAgentScreen`).

#### 4. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/navigation/ConfigTabComponent.kt` & `DefaultConfigComponent.kt` (Modify)
*   Add `data class JsonConfigFailure(val reason: String, val detail: String? = null)` and update `ConfigComponent.onSaveJsonConfig` callback to `(JsonConfigFailure?) -> Unit`.
*   Promote `private val parserFactory: ParserFactory` in `DefaultConfigComponent` and add `suspend fun buildEditableJsonForNode(nodeId: Int): Result<Pair<String, String>>` (reusing `startOptionsResolver.resolveNode(node)` and `parserFactory.getParser(options.url).buildEditableJsonTemplate(options)`; rejecting `isJsonConfig`, `isManagedXDrive`, `isUnsupportedProtocol`).

#### 5. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/config/JsonConfigEditScreen.kt` (Modify)
*   Keep `jsonConfigErrorText(reason: String, detail: String? = null): String` (and 1-arg overload `jsonConfigErrorText(reason: String)`) so `ConfigTabScreen.kt` stays compatible while mapping `INVALID_JSON`, `DUPLICATE_KEY`, `TOO_DEEP`, `MISSING_OUTBOUNDS`, `TOO_LARGE`, `INBOUND_REQUIRED`, `CONFLICT`, `EXTERNAL_FILE`, etc., appending `" ($detail)"` when non-blank.
*   Keep existing positional parameter order and append optional parameters at the end: `JsonConfigEditScreen(id: Int, component: ConfigComponent, onBack: () -> Unit, modifier: Modifier = Modifier, sourceNodeId: Int = 0, onSaved: () -> Unit = onBack)`.
*   Load existing JSON node (`id > 0`, tracking `isManagedXDrive` to hide **Copy** on fallback XDRIVE records) or forked node (`sourceNodeId > 0`, surfacing errors inline if fork fails instead of stranding `loaded = false`).
*   Use `Scaffold(contentWindowInsets = WindowInsets.navigationBars.union(WindowInsets.ime), snackbarHost = { SnackbarHost(snackbarHostState) }, topBar = { TopAppBar(..., actions = { Save IconButton }) })`.
*   Inside `BoxWithConstraints` + scrollable `Column`, render:
    *   Name `OutlinedTextField`
    *   Compact toolbar: **Paste** (`ClipboardReader` via safe `runCatching`, no-op on blank, rejects > `MAX_BYTES` before setting Compose state), **Copy** (`ClipboardWriter` with `sensitive = true`, hidden if `isManagedXDrive`), **Format** (`JsonVpnConfig.formatPretty` on `Dispatchers.Default`), **Import file** (`rememberJsonConfigFilePicker`).
    *   Single-outbound wrap banner when `draftAnalysis.canWrapSingleOutbound` is true.
    *   Monospace `OutlinedTextField` (`FontFamily.Monospace`, `13.sp`) sized with `Modifier.fillMaxWidth().height((maxHeight - 230.dp).coerceAtLeast(220.dp))` keeping label `Res.string.json_config_content`.
    *   Inbound `FilterChip` `FlowRow` (hidden when `draftAnalysis.inboundTags.isEmpty()`, auto-clearing `inboundTag` if removed from tags, never auto-mutating `inboundTag` to avoid stale selections).
    *   Inline error text (`jsonConfigErrorText(error.reason, error.detail)`) and accurate hint/limits footer.

#### 6. `shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/config/SharedEditScreen.kt`, `EditUiLabels.kt`, `SharedConfigNodeRow.kt`, `SharedConfigSection.kt`, `ConfigUiLabels.kt` & `shared/src/commonMain/kotlin/com/android/xrayfa/shared/ui/{ConfigTabScreen.kt,RootContent.kt,RememberUiLabels.kt}` (Modify)
*   `SharedEditScreen`: add optional `onEditAsFullJson: ((Int) -> Unit)? = null`; in the Preview outbound JSON `SharedDialog`, when `nodeId > 0 && form.network != "xdrive" && onEditAsFullJson != null`, add `dismissAction` `"Edit as full JSON"` that dismisses the preview and invokes `onEditAsFullJson(nodeId)` (keeping `"Close"` `confirmAction` intact for `NodeEditorInteractionTest`).
*   `SharedConfigNodeRow` / `SharedConfigSection` / `ConfigTabScreen`: add optional `onCopyAsJson: ((Node) -> Unit)? = null` (shown for `!node.isJsonConfig && !node.isUnsupportedProtocol`), rendered as a full-width neutral action row above Delete in `SharedConfigNodeRow`'s sheet and included in the overflow button visibility check.
*   `ConfigTabScreen`: change menu label from `Res.string.json_config_import` to existing `Res.string.json_config_title` (`"JSON configuration"`), and update `onOpenJsonConfig: (Int, Int) -> Unit`.
*   `RootContent`: pass `sourceNodeId = instance.sourceNodeId` and `onSaved = { if (instance.sourceNodeId > 0) component.selectTab(RootTab.Config) else component.navigateBack() }` to `JsonConfigEditScreen`, and wire `onEditAsFullJson = { id -> component.openJsonConfigEdit(0, id) }` to `SharedEditScreen`.

#### 7. Localization (`shared/src/commonMain/composeResources/values*/strings.xml`) & `AGENT.md` (Modify)
*   Add localized strings across all 5 locales (`values`, `values-zh-rCN`, `values-zh-rTW`, `values-ru-rRU`, `values-ko`):
    *   `json_config_paste`, `json_config_copy`, `json_config_copied`, `json_config_format`
    *   `json_config_wrap_outbound_hint`, `json_config_wrap_outbound_action`
    *   `json_config_missing_outbounds`, `json_config_duplicate_key`, `json_config_too_deep`, `json_config_syntax_error`
    *   `edit_as_full_json`, `copy_as_json`
    *   Update `json_config_hint` across all 5 locales to accurately note that outbounds and routing are preserved while the app adapts the VPN inbound and manages DNS servers.
*   Update `AGENT.md` §6 item 6 to reflect the updated JSON editor, inbound auto-adoption, and node-to-JSON forking behavior.

#### 8. Tests (Modify)
*   `domain/src/commonTest/kotlin/com/android/xrayfa/config/JsonVpnConfigTest.kt`: update single-matched inbound test for auto-adoption; add tests for empty `inbounds` + `inboundTag` rule, `api`/`dokodemo-door` non-hijacking, single tagged/untagged `tun` adoption, multi-inbound ambiguity error with candidate tags, `MISSING_OUTBOUNDS` / `DUPLICATE_KEY` / `INVALID_JSON` credential-free details, `formatPretty`, and `analyzeDraft` / `wrapOutboundSnippet` (including rejecting inbound-shaped snippets).
*   `domain/src/commonTest/kotlin/com/android/xrayfa/parser/AbstractConfigParserGoldenTest.kt`: test `buildEditableJsonTemplate` across protocols (including Mux, pre-node at non-zero index with `dialerProxy`, and custom rules referencing `dns-out`/`api`) passes `JsonVpnConfig.prepare()` in both SOCKS and native TUN modes and accepts an appended custom `freedom` outbound.
*   `shared/src/commonTest/kotlin/com/android/xrayfa/shared/navigation/DefaultConfigComponentQrTest.kt`: test `DefaultConfigComponent.buildEditableJsonForNode` (ordinary node succeeds; `isJsonConfig`, `isManagedXDrive`, and `isUnsupportedProtocol` rejected) and `onSaveJsonConfig` structured `JsonConfigFailure` propagation.
*   `androidApp/src/main/AndroidManifest.xml`: set `android:windowSoftInputMode="adjustResize"` on `MainActivity` so edge-to-edge `WindowInsets.ime` resizes cleanly without `adjustPan` double-padding.
*   `shared/src/commonTest/kotlin/com/android/xrayfa/shared/navigation/FakeRootChildren.kt` & `DefaultRootComponentStackTest.kt`: update fakes and verify `openJsonConfigEdit(nodeId, sourceNodeId)` routing and deduplication.

### Verification Plan

*   `./gradlew :common:testAndroidHostTest :domain:testAndroidHostTest :shared:testAndroidHostTest`
*   `./gradlew :androidApp:compileDebugKotlin :androidApp:compileDebugAndroidTestKotlin`

--------------------------------------------------------------------------------

*Drafted and audited with EGM*
