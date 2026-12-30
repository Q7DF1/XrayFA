package com.android.xrayfa.shared.ui.config

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.xrayfa.config.*
import com.android.xrayfa.model.isManagedXDrive
import com.android.xrayfa.model.jsonFollowAppDns
import com.android.xrayfa.model.jsonFollowAppRouting
import com.android.xrayfa.model.jsonInboundTag
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.shared.navigation.ConfigComponent
import com.android.xrayfa.shared.navigation.JsonConfigFailure
import com.android.xrayfa.shared.platform.ClipboardReader
import com.android.xrayfa.shared.platform.ClipboardWriter
import com.android.xrayfa.shared.platform.rememberJsonConfigFilePicker
import com.android.xrayfa.shared.resources.*
import com.android.xrayfa.shared.ui.icons.Icons
import com.android.xrayfa.shared.ui.theme.AppRadius
import com.android.xrayfa.shared.ui.widgets.SharedGlassToggle
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform

@Composable
fun jsonConfigErrorText(reason: String, detail: String? = null): String {
    val base = stringResource(
        when (reason) {
            "INVALID_JSON" -> Res.string.json_config_syntax_error
            "MISSING_OUTBOUNDS" -> Res.string.json_config_missing_outbounds
            "DUPLICATE_KEY" -> Res.string.json_config_duplicate_key
            "TOO_DEEP" -> Res.string.json_config_too_deep
            "TOO_LARGE" -> Res.string.json_config_too_large
            "INBOUND_REQUIRED" -> Res.string.json_config_mapping_error
            "CONFLICT" -> Res.string.json_config_conflict
            "EXTERNAL_FILE" -> Res.string.json_config_external_file
            "READ" -> Res.string.json_config_read_error
            "XDRIVE_SETUP_REQUIRED" -> Res.string.xdrive_setup_required
            "PRE_NODE_INVALID", "PRE_NODE_UNAVAILABLE" -> Res.string.node_pre_error
            "XDRIVE_CHAIN" -> Res.string.xdrive_chain_error
            else -> Res.string.json_config_invalid
        },
    )
    return if (detail.isNullOrBlank()) base else "$base ($detail)"
}

private fun Throwable.toJsonConfigFailure(): JsonConfigFailure =
    when (this) {
        is JsonConfigException -> JsonConfigFailure(reason.name, detail)
        is NodePreProxyException -> JsonConfigFailure(reason.code)
        else -> JsonConfigFailure("INVALID_CONFIG")
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JsonConfigEditScreen(
    id: Int,
    component: ConfigComponent,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    sourceNodeId: Int = 0,
    onSaved: () -> Unit = onBack,
) {
    val repository = remember { runCatching { KoinPlatform.getKoin().get<NodeRepository>() }.getOrNull() }
    val clipboardReader = remember { runCatching { KoinPlatform.getKoin().get<ClipboardReader>() }.getOrNull() }
    val clipboardWriter = remember { runCatching { KoinPlatform.getKoin().get<ClipboardWriter>() }.getOrNull() }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val copiedMessage = stringResource(Res.string.json_config_copied)

    var name by remember(id, sourceNodeId) { mutableStateOf("") }
    var text by remember(id, sourceNodeId) { mutableStateOf("") }
    var inboundTag by remember(id, sourceNodeId) { mutableStateOf<String?>(null) }
    var followAppRouting by remember(id, sourceNodeId) { mutableStateOf(true) }
    var followAppDns by remember(id, sourceNodeId) { mutableStateOf(true) }
    var userTouchedRouting by remember(id, sourceNodeId) { mutableStateOf(false) }
    var userTouchedDns by remember(id, sourceNodeId) { mutableStateOf(false) }
    var lastParsedHasRouting by remember(id, sourceNodeId) { mutableStateOf(false) }
    var lastParsedHasDnsServers by remember(id, sourceNodeId) { mutableStateOf(false) }
    var lastParsedUsesXDrive by remember(id, sourceNodeId) { mutableStateOf(false) }
    var analysisNonce by remember(id, sourceNodeId) { mutableIntStateOf(0) }
    var draftAnalysis by remember(id, sourceNodeId) { mutableStateOf(JsonDraftAnalysis()) }
    var error by remember(id, sourceNodeId) { mutableStateOf<JsonConfigFailure?>(null) }
    var busy by remember(id, sourceNodeId) { mutableStateOf(false) }
    var loaded by remember(id, sourceNodeId) { mutableStateOf(id == 0 && sourceNodeId == 0) }
    var managedXDrive by remember(id, sourceNodeId) { mutableStateOf(false) }
    var active by remember(id, sourceNodeId) { mutableStateOf(true) }
    val currentOnSaved by rememberUpdatedState(onSaved)

    DisposableEffect(id, sourceNodeId) {
        onDispose { active = false }
    }

    fun replaceDraftText(newText: String) {
        text = newText
        inboundTag = null
        followAppRouting = true
        followAppDns = true
        userTouchedRouting = false
        userTouchedDns = false
        lastParsedHasRouting = false
        lastParsedHasDnsServers = false
        lastParsedUsesXDrive = false
        draftAnalysis = JsonDraftAnalysis()
        error = null
        analysisNonce++
    }

    LaunchedEffect(id, sourceNodeId) {
        when {
            id > 0 -> {
                val node = repository?.loadLinksById(id)?.first()
                if (node?.jsonData != null) {
                    val initialText = node.jsonData.orEmpty()
                    val initialAnalysis = withContext(Dispatchers.Default) { JsonVpnConfig.analyzeDraft(initialText) }
                    name = node.remark.orEmpty()
                    text = initialText
                    inboundTag = node.jsonInboundTag
                    followAppRouting = node.jsonFollowAppRouting
                    followAppDns = node.jsonFollowAppDns
                    draftAnalysis = initialAnalysis
                    if (initialAnalysis.parsed) {
                        lastParsedHasRouting = initialAnalysis.hasRouting
                        lastParsedHasDnsServers = initialAnalysis.hasDnsServers
                        lastParsedUsesXDrive = initialAnalysis.usesXDrive
                        userTouchedRouting = initialAnalysis.hasRouting
                        userTouchedDns = initialAnalysis.hasDnsServers && !initialAnalysis.usesXDrive
                    } else {
                        userTouchedRouting = true
                        userTouchedDns = true
                    }
                    managedXDrive = node.isManagedXDrive
                    loaded = true
                } else {
                    error = JsonConfigFailure("INVALID_CONFIG")
                }
            }
            sourceNodeId > 0 -> {
                component.buildEditableJsonForNode(sourceNodeId)
                    .onSuccess { (suggestedName, prettyJson) ->
                        val initialAnalysis = withContext(Dispatchers.Default) { JsonVpnConfig.analyzeDraft(prettyJson) }
                        name = suggestedName
                        text = prettyJson
                        inboundTag = null
                        followAppRouting = !initialAnalysis.hasRouting
                        followAppDns = !initialAnalysis.hasDnsServers || initialAnalysis.usesXDrive
                        userTouchedRouting = false
                        userTouchedDns = false
                        draftAnalysis = initialAnalysis
                        lastParsedHasRouting = initialAnalysis.hasRouting
                        lastParsedHasDnsServers = initialAnalysis.hasDnsServers
                        lastParsedUsesXDrive = initialAnalysis.usesXDrive
                        error = null
                        loaded = true
                    }
                    .onFailure { failure ->
                        error = failure.toJsonConfigFailure()
                        loaded = true
                    }
            }
        }
    }

    LaunchedEffect(text, analysisNonce) {
        if (text.isBlank()) {
            draftAnalysis = JsonDraftAnalysis()
            inboundTag = null
            followAppRouting = true
            followAppDns = true
            userTouchedRouting = false
            userTouchedDns = false
            lastParsedHasRouting = false
            lastParsedHasDnsServers = false
            lastParsedUsesXDrive = false
            return@LaunchedEffect
        }
        delay(250)
        val analyzed = withContext(Dispatchers.Default) { JsonVpnConfig.analyzeDraft(text) }
        draftAnalysis = analyzed
        if (analyzed.parsed) {
            if (inboundTag != null && inboundTag !in analyzed.inboundTags) {
                inboundTag = null
            }
            val prevHasRouting = lastParsedHasRouting
            val prevCanToggleDns = lastParsedHasDnsServers && !lastParsedUsesXDrive
            val nextCanToggleDns = analyzed.hasDnsServers && !analyzed.usesXDrive
            lastParsedHasRouting = analyzed.hasRouting
            lastParsedHasDnsServers = analyzed.hasDnsServers
            lastParsedUsesXDrive = analyzed.usesXDrive
            if (analyzed.hasRouting && !prevHasRouting && !userTouchedRouting) {
                followAppRouting = false
            }
            if (nextCanToggleDns && !prevCanToggleDns && !userTouchedDns) {
                followAppDns = false
            }
        }
    }

    val pickFile = rememberJsonConfigFilePicker { file, failure ->
        if (failure != null) error = JsonConfigFailure(failure)
        if (file != null) {
            if (name.isBlank()) name = file.name.substringBeforeLast('.', file.name)
            replaceDraftText(file.text)
        }
    }

    val canToggleRouting = lastParsedHasRouting
    val canToggleDns = lastParsedHasDnsServers && !lastParsedUsesXDrive
    val effectiveFollowAppRouting = if (canToggleRouting) followAppRouting else true
    val effectiveFollowAppDns = if (canToggleDns) followAppDns else true

    val canSave = !busy && loaded && text.isNotBlank() && name.isNotBlank()
    val saveAction = {
        if (canSave) {
            busy = true
            scope.launch {
                val analyzed = withContext(Dispatchers.Default) { JsonVpnConfig.analyzeDraft(text) }
                val hasRouting = if (analyzed.parsed) analyzed.hasRouting else lastParsedHasRouting
                val hasDnsToggleable = if (analyzed.parsed) {
                    analyzed.hasDnsServers && !analyzed.usesXDrive
                } else {
                    canToggleDns
                }
                val saveInboundTag = inboundTag?.takeIf { !analyzed.parsed || it in analyzed.inboundTags }
                val saveFollowRouting = when {
                    !hasRouting -> true
                    !lastParsedHasRouting && !userTouchedRouting -> false
                    else -> followAppRouting
                }
                val saveFollowDns = when {
                    !hasDnsToggleable -> true
                    !canToggleDns && !userTouchedDns -> false
                    else -> followAppDns
                }
                component.onSaveJsonConfig(id, name, text, saveInboundTag, saveFollowRouting, saveFollowDns) { failure ->
                    if (!active) return@onSaveJsonConfig
                    busy = false
                    error = failure
                    if (failure == null) currentOnSaved()
                }
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.navigationBars.union(WindowInsets.ime),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.json_config_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !busy) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.cancel))
                    }
                },
                actions = {
                    IconButton(onClick = saveAction, enabled = canSave) {
                        Icon(Icons.Filled.Done, stringResource(Res.string.save))
                    }
                },
            )
        },
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding),
        ) {
            val editorHeight = (maxHeight - 230.dp).coerceAtLeast(220.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.json_config_name)) },
                    singleLine = true,
                    enabled = !busy && loaded,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (clipboardReader != null) {
                        FilledTonalButton(
                            onClick = {
                                val pasted = runCatching { clipboardReader.readText() }.getOrNull()
                                if (!pasted.isNullOrBlank()) {
                                    if (pasted.length > JsonVpnConfig.MAX_BYTES || pasted.encodeToByteArray().size > JsonVpnConfig.MAX_BYTES) {
                                        error = JsonConfigFailure(JsonConfigError.TOO_LARGE.name)
                                    } else {
                                        replaceDraftText(pasted)
                                    }
                                }
                            },
                            enabled = !busy && loaded,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Filled.ContentPaste, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(Res.string.json_config_paste))
                        }
                    }

                    if (!managedXDrive && (id == 0 || loaded) && clipboardWriter != null) {
                        OutlinedButton(
                            onClick = {
                                runCatching { clipboardWriter.writeText(text, sensitive = true) }
                                    .onSuccess {
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar(copiedMessage)
                                        }
                                    }
                            },
                            enabled = !busy && loaded && text.isNotBlank(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(Res.string.json_config_copy))
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            busy = true
                            scope.launch {
                                try {
                                    text = withContext(Dispatchers.Default) { JsonVpnConfig.formatPretty(text) }
                                    error = null
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    error = e.toJsonConfigFailure()
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy && loaded && text.isNotBlank(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Outlined.Tune, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(Res.string.json_config_format))
                    }

                    OutlinedButton(
                        onClick = pickFile,
                        enabled = !busy && loaded,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Outlined.UploadFile, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(Res.string.json_config_import))
                    }
                }

                if (draftAnalysis.canWrapSingleOutbound) {
                    Surface(
                        shape = AppRadius.shapeMedium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.json_config_wrap_outbound_hint),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                enabled = !busy && loaded,
                                onClick = {
                                    busy = true
                                    scope.launch {
                                        try {
                                            text = withContext(Dispatchers.Default) {
                                                JsonVpnConfig.wrapOutboundSnippet(text)
                                            }
                                            inboundTag = null
                                            draftAnalysis = draftAnalysis.copy(canWrapSingleOutbound = false)
                                            error = null
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            error = e.toJsonConfigFailure()
                                        } finally {
                                            busy = false
                                        }
                                    }
                                },
                            ) {
                                Text(stringResource(Res.string.json_config_wrap_outbound_action))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        error = null
                    },
                    label = { Text(stringResource(Res.string.json_config_content)) },
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    ),
                    enabled = !busy && loaded,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(editorHeight),
                )

                error?.let { failure ->
                    Text(
                        text = jsonConfigErrorText(failure.reason, failure.detail),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                if (!managedXDrive && (id == 0 || loaded)) {
                    val routingTitle = stringResource(Res.string.json_config_follow_app_routing)
                    val routingSubtitle = stringResource(
                        when {
                            !canToggleRouting -> Res.string.json_config_follow_app_routing_required_desc
                            effectiveFollowAppRouting -> Res.string.json_config_follow_app_routing_override_desc
                            else -> Res.string.json_config_custom_routing_desc
                        },
                    )
                    val dnsTitle = stringResource(Res.string.json_config_follow_app_dns)
                    val dnsSubtitle = stringResource(
                        when {
                            !canToggleDns -> Res.string.json_config_follow_app_dns_required_desc
                            effectiveFollowAppDns -> Res.string.json_config_follow_app_dns_override_desc
                            else -> Res.string.json_config_custom_dns_desc
                        },
                    )
                    Surface(
                        shape = AppRadius.shapeMedium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            JsonFollowSettingRow(
                                title = routingTitle,
                                subtitle = routingSubtitle,
                                checked = effectiveFollowAppRouting,
                                enabled = !busy && loaded && canToggleRouting,
                                highlightOverride = canToggleRouting && effectiveFollowAppRouting,
                                onCheckedChange = {
                                    userTouchedRouting = true
                                    followAppRouting = it
                                    error = null
                                },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            )
                            JsonFollowSettingRow(
                                title = dnsTitle,
                                subtitle = dnsSubtitle,
                                checked = effectiveFollowAppDns,
                                enabled = !busy && loaded && canToggleDns,
                                highlightOverride = canToggleDns && effectiveFollowAppDns,
                                onCheckedChange = {
                                    userTouchedDns = true
                                    followAppDns = it
                                    error = null
                                },
                            )
                        }
                    }
                }

                if (draftAnalysis.inboundTags.isNotEmpty()) {
                    Text(
                        text = stringResource(Res.string.json_config_mapping_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        draftAnalysis.inboundTags.forEach { tag ->
                            val selected = inboundTag == tag
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    inboundTag = if (selected) null else tag
                                    error = null
                                },
                                enabled = !busy && loaded,
                                label = { Text(tag) },
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(Res.string.json_config_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(Res.string.json_config_limits),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun JsonFollowSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    highlightOverride: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (highlightOverride) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        }
        SharedGlassToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDescription = title,
            enabled = enabled,
        )
    }
}
