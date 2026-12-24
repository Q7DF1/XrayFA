package com.android.xrayfa.shared.ui.config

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
    var draftAnalysis by remember(id, sourceNodeId) { mutableStateOf(JsonDraftAnalysis()) }
    var error by remember(id, sourceNodeId) { mutableStateOf<JsonConfigFailure?>(null) }
    var busy by remember(id, sourceNodeId) { mutableStateOf(false) }
    var loaded by remember(id, sourceNodeId) { mutableStateOf(id == 0 && sourceNodeId == 0) }
    var managedXDrive by remember(id, sourceNodeId) { mutableStateOf(false) }
    var active by remember { mutableStateOf(true) }
    val currentOnSaved by rememberUpdatedState(onSaved)

    DisposableEffect(Unit) {
        onDispose { active = false }
    }

    LaunchedEffect(id, sourceNodeId) {
        when {
            id > 0 -> {
                val node = repository?.loadLinksById(id)?.first()
                if (node?.jsonData != null) {
                    name = node.remark.orEmpty()
                    text = node.jsonData.orEmpty()
                    inboundTag = node.jsonInboundTag
                    managedXDrive = node.isManagedXDrive
                    loaded = true
                } else {
                    error = JsonConfigFailure("INVALID_CONFIG")
                }
            }
            sourceNodeId > 0 -> {
                component.buildEditableJsonForNode(sourceNodeId)
                    .onSuccess { (suggestedName, prettyJson) ->
                        name = suggestedName
                        text = prettyJson
                        inboundTag = null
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

    LaunchedEffect(text) {
        delay(250)
        val analyzed = withContext(Dispatchers.Default) { JsonVpnConfig.analyzeDraft(text) }
        draftAnalysis = analyzed
        if (analyzed.parsed && inboundTag != null && inboundTag !in analyzed.inboundTags) {
            inboundTag = null
        }
    }

    val pickFile = rememberJsonConfigFilePicker { file, failure ->
        if (failure != null) error = JsonConfigFailure(failure)
        if (file != null) {
            text = file.text
            if (name.isBlank()) name = file.name.substringBeforeLast('.', file.name)
            inboundTag = null
            draftAnalysis = JsonDraftAnalysis()
            error = null
        }
    }

    val canSave = !busy && loaded && text.isNotBlank() && name.isNotBlank()
    val saveAction = {
        if (canSave) {
            busy = true
            component.onSaveJsonConfig(id, name, text, inboundTag) { failure ->
                if (!active) return@onSaveJsonConfig
                busy = false
                error = failure
                if (failure == null) currentOnSaved()
            }
        }
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets.navigationBars.union(WindowInsets.ime),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.json_config_title)) },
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
                                        text = pasted
                                        inboundTag = null
                                        draftAnalysis = JsonDraftAnalysis()
                                        error = null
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
