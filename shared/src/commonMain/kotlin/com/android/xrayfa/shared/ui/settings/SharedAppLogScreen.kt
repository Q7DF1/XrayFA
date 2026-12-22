package com.android.xrayfa.shared.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.xrayfa.common.config.XrayLogLevel
import com.android.xrayfa.common.utils.AppLogStore
import com.android.xrayfa.common.utils.DiagnosticLogFormatter
import com.android.xrayfa.common.utils.DiagnosticLogMetadata
import com.android.xrayfa.common.utils.LogLineSeverity
import com.android.xrayfa.common.utils.classifyLogLineSeverity
import com.android.xrayfa.shared.navigation.SettingsComponent
import com.android.xrayfa.shared.platform.AppMetadataProvider
import com.android.xrayfa.shared.platform.ClipboardWriter
import com.android.xrayfa.shared.platform.currentEpochSeconds
import com.android.xrayfa.shared.ui.chrome.SharedListScaffold
import com.android.xrayfa.shared.ui.platform.LocalPlatformRootHooks
import com.android.xrayfa.shared.ui.rememberLogUiLabels
import com.android.xrayfa.shared.ui.theme.AppRadius
import com.android.xrayfa.shared.ui.theme.danger
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

private const val MAX_PREVIEW_LINES = 500

data class LogEntryItem(
    val id: Long,
    val text: String,
)

sealed interface LogCaptureUiState {
    data object Idle : LogCaptureUiState
    data object CapturingRecent : LogCaptureUiState
    data class Recording(
        val remainingSeconds: Long?,
    ) : LogCaptureUiState
    data object Captured : LogCaptureUiState
}

data class LogRecordingControls(
    val captureState: LogCaptureUiState,
    val durationSeconds: Long,
    val durationOptions: List<Long> = listOf(30L, 60L, 300L, 0L),
    val onSelectDuration: (Long) -> Unit,
    val onToggleRecording: () -> Unit,
    val onGrabRecent: () -> Unit,
)

@Composable
fun SharedAppLogScreen(
    component: SettingsComponent,
    entries: List<LogEntryItem>,
    captureSourceLabel: String,
    modifier: Modifier = Modifier,
    labels: LogUiLabels = rememberLogUiLabels(),
    onBack: (() -> Unit)? = null,
    recording: LogRecordingControls? = null,
    isExporting: Boolean = false,
    isInProcessOnly: Boolean = false,
    onSaveFile: ((payload: String, fileName: String) -> Unit)? = null,
    onShareFile: ((payload: String, fileName: String) -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    appMetadataProvider: AppMetadataProvider? = remember { runCatching { KoinPlatform.getKoin().get<AppMetadataProvider>() }.getOrNull() },
    clipboardWriter: ClipboardWriter? = remember { runCatching { KoinPlatform.getKoin().get<ClipboardWriter>() }.getOrNull() },
) {
    val settingsState by component.state.subscribeAsState()
    val platformHooks = LocalPlatformRootHooks.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var previewExpanded by remember { mutableStateOf(false) }
    var showBugReport by remember { mutableStateOf(false) }

    LaunchedEffect(entries.isEmpty()) {
        if (entries.isEmpty()) previewExpanded = false
    }

    val isRecording = recording?.captureState is LogCaptureUiState.Recording
    val isCapturingRecent = recording?.captureState is LogCaptureUiState.CapturingRecent
    val isBusyCapturing = isRecording || isCapturingRecent

    val previewEntries = remember(entries) {
        if (entries.size > MAX_PREVIEW_LINES) entries.takeLast(MAX_PREVIEW_LINES) else entries
    }

    LaunchedEffect(previewExpanded, isRecording, previewEntries.size) {
        if (!previewExpanded || !isRecording || previewEntries.isEmpty()) return@LaunchedEffect
        val layoutInfo = listState.layoutInfo
        val visible = layoutInfo.visibleItemsInfo
        if (visible.isNotEmpty() && visible.last().index >= layoutInfo.totalItemsCount - 4) {
            listState.animateScrollToItem((layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
        }
    }

    fun buildMetadata(nowEpochSeconds: Long): DiagnosticLogMetadata =
        DiagnosticLogMetadata(
            appVersion = appMetadataProvider?.getAppVersion() ?: settingsState.version,
            xrayCoreVersion = settingsState.xrayCoreVersion,
            osName = appMetadataProvider?.getOsName() ?: "Unknown",
            osVersion = appMetadataProvider?.getOsVersion() ?: "unknown",
            deviceModel = appMetadataProvider?.getDeviceModel() ?: "unknown",
            xrayLogLevel = settingsState.xrayLogLevel,
            xrayDnsLog = settingsState.xrayDnsLog && settingsState.xrayLogLevel != XrayLogLevel.NONE,
            capturedAtEpochSeconds = nowEpochSeconds,
            captureSource = captureSourceLabel,
        )

    fun triggerSaveFile() {
        val save = onSaveFile ?: return
        if (entries.isEmpty() || isExporting) return
        val now = currentEpochSeconds()
        val payload = DiagnosticLogFormatter.formatExport(buildMetadata(now), entries.map { it.text })
        save(payload, DiagnosticLogFormatter.buildFileName(now))
    }

    fun triggerShareFile() {
        val share = onShareFile ?: return
        if (entries.isEmpty() || isExporting) return
        val now = currentEpochSeconds()
        val payload = DiagnosticLogFormatter.formatExport(buildMetadata(now), entries.map { it.text })
        share(payload, DiagnosticLogFormatter.buildFileName(now))
    }

    fun triggerCopy() {
        val writer = clipboardWriter
        if (entries.isEmpty() || writer == null) {
            scope.launch { snackbarHostState.showSnackbar(labels.copyFailedSnackbar) }
            return
        }
        val now = currentEpochSeconds()
        val result = DiagnosticLogFormatter.formatClipboardSafe(
            metadata = buildMetadata(now),
            lines = entries.map { it.text },
        )
        val ok = runCatching { writer.writeText(result.text) }.isSuccess
        scope.launch {
            val message =
                when {
                    !ok -> labels.copyFailedSnackbar
                    result.truncated -> labels.formatCopiedTruncated(result.includedLineCount, result.totalLineCount)
                    else -> labels.copiedSnackbar
                }
            snackbarHostState.showSnackbar(message)
        }
    }

    val hasFileExport = onSaveFile != null || onShareFile != null
    val captureSectionTitle =
        if (recording != null || hasFileExport) labels.sectionCaptureExport else labels.sectionAppLogs
    val statusText =
        when (val state = recording?.captureState) {
            null -> labels.formatInProcess(entries.size)
            LogCaptureUiState.Idle -> labels.statusIdle
            LogCaptureUiState.CapturingRecent -> labels.statusCapturingRecent
            is LogCaptureUiState.Recording ->
                if (state.remainingSeconds != null) {
                    labels.formatRecordingTimed(state.remainingSeconds, entries.size)
                } else {
                    labels.formatRecordingContinuous(entries.size)
                }
            LogCaptureUiState.Captured -> labels.formatCaptured(entries.size)
        }

    SharedListScaffold(
        title = labels.title,
        expandedTitleExtraStartPadding = 8.dp,
        scrolledChromeShadowElevation = 4.dp,
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = labels.backLabel,
                    )
                }
            }
        },
        actions = {
            if (onClear != null && entries.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = labels.clearLabel,
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "group_capture_export") {
                SharedSettingsGroup(groupName = captureSectionTitle) {
                    LogStatusRow(
                        statusText = statusText,
                        isRecording = isRecording,
                        isCapturingRecent = isCapturingRecent,
                    )
                    if (recording != null) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )
                        val durationMap = remember(recording.durationOptions, labels) {
                            recording.durationOptions.associateWith { labels.formatDurationOption(it) }
                        }
                        SharedSettingsSelectRow(
                            title = labels.durationTitle,
                            description = labels.durationDescription,
                            selectedLabel = labels.formatDurationOption(recording.durationSeconds),
                            options = durationMap,
                            onSelected = recording.onSelectDuration,
                            icon = Icons.Outlined.Timer,
                            enabled = !isBusyCapturing,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val danger = MaterialTheme.colorScheme.danger
                            val buttonColors =
                                if (isRecording) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = danger.tonalContainer,
                                        contentColor = danger.onTonalContainer,
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            Button(
                                onClick = recording.onToggleRecording,
                                enabled = !isCapturingRecent,
                                modifier = Modifier.weight(1f),
                                shape = CircleShape,
                                colors = buttonColors,
                            ) {
                                Icon(
                                    imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isRecording) labels.actionStopRecording else labels.actionStartRecording,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = recording.onGrabRecent,
                                enabled = !isBusyCapturing,
                                shape = CircleShape,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.History,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = labels.actionGrabRecent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                    if (onSaveFile != null) {
                        SharedSettingsFieldRow(
                            title = labels.exportSaveTitle,
                            content = labels.exportSaveDescription,
                            icon = Icons.Outlined.Download,
                            trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            enabled = entries.isNotEmpty() && !isExporting,
                            onClick = ::triggerSaveFile,
                        )
                    }
                    if (onShareFile != null) {
                        SharedSettingsFieldRow(
                            title = labels.exportShareTitle,
                            content = labels.exportShareDescription,
                            icon = Icons.Outlined.Share,
                            trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            enabled = entries.isNotEmpty() && !isExporting,
                            onClick = ::triggerShareFile,
                        )
                    }
                    SharedSettingsFieldRow(
                        title = labels.exportCopyTitle,
                        content = labels.exportCopyDescription,
                        icon = Icons.Outlined.ContentCopy,
                        enabled = entries.isNotEmpty() && clipboardWriter != null,
                        onClick = ::triggerCopy,
                    )
                    LogNoteRow(
                        icon = Icons.Outlined.Shield,
                        text = labels.privacyNote,
                    )
                }
            }

            item(key = "group_xray_settings") {
                val levelOptions = remember(labels) {
                    XrayLogLevel.entries.associateWith { labels.levelLabel(it) }
                }
                val dnsEnabled = settingsState.xrayLogLevel != XrayLogLevel.NONE
                SharedSettingsGroup(groupName = labels.sectionXraySettings) {
                    SharedSettingsSelectRow(
                        title = labels.xrayLevelTitle,
                        description = labels.xrayLevelDescription,
                        selectedLabel = labels.levelLabel(settingsState.xrayLogLevel),
                        options = levelOptions,
                        onSelected = component::onSetXrayLogLevel,
                        icon = Icons.Outlined.Tune,
                    )
                    SharedSettingsSwitchRow(
                        title = labels.xrayDnsTitle,
                        description = if (dnsEnabled) labels.xrayDnsDescription else labels.xrayDnsDisabledDescription,
                        checked = settingsState.xrayDnsLog && dnsEnabled,
                        onCheckedChange = component::onSetXrayDnsLog,
                        icon = Icons.Outlined.Dns,
                        enabled = dnsEnabled,
                    )
                    LogNoteRow(
                        icon = Icons.Outlined.Info,
                        text = if (isInProcessOnly) {
                            "${labels.xrayRestartNote}\n${labels.iosExtensionNote}"
                        } else {
                            labels.xrayRestartNote
                        },
                    )
                }
            }

            item(key = "group_feedback") {
                SharedSettingsGroup(groupName = labels.sectionFeedback) {
                    SharedSettingsFieldRow(
                        title = labels.bugReportTitle,
                        content = if (hasFileExport) {
                            labels.bugReportDescriptionExport
                        } else {
                            labels.bugReportDescriptionCopy
                        },
                        icon = Icons.Outlined.BugReport,
                        trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        onClick = { showBugReport = true },
                    )
                }
            }

            item(key = "group_preview_header") {
                val canExpand = entries.isNotEmpty()
                SharedSettingsGroup(groupName = labels.sectionPreview) {
                    ListItem(
                        headlineContent = { Text(labels.formatPreviewTitle(entries.size)) },
                        supportingContent = {
                            Text(
                                when {
                                    !canExpand -> labels.previewEmpty
                                    previewExpanded -> labels.previewCollapse
                                    else -> labels.previewExpand
                                },
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Outlined.Terminal,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                        trailingContent = {
                            if (canExpand) {
                                Icon(
                                    imageVector = if (previewExpanded) {
                                        Icons.Outlined.ExpandLess
                                    } else {
                                        Icons.Outlined.ExpandMore
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .alpha(if (canExpand) 1f else 0.6f)
                            .clickable(enabled = canExpand) { previewExpanded = !previewExpanded },
                    )
                }
            }

            if (previewExpanded && previewEntries.isNotEmpty()) {
                if (entries.size > previewEntries.size) {
                    item(key = "preview_truncated_notice") {
                        Text(
                            text = labels.formatPreviewTruncatedNotice(previewEntries.size, entries.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                        )
                    }
                }
                itemsIndexed(
                    items = previewEntries,
                    key = { _, entry -> "log_${entry.id}" },
                ) { index, entry ->
                    val isFirst = index == 0
                    val isLast = index == previewEntries.lastIndex
                    val shape = RoundedCornerShape(
                        topStart = if (isFirst) AppRadius.medium else 0.dp,
                        topEnd = if (isFirst) AppRadius.medium else 0.dp,
                        bottomStart = if (isLast) AppRadius.medium else 0.dp,
                        bottomEnd = if (isLast) AppRadius.medium else 0.dp,
                    )
                    LogPreviewLineRow(
                        text = entry.text,
                        shape = shape,
                        showDivider = !isLast,
                    )
                }
            }
        }
    }

    platformHooks.BugReport(
        visible = showBugReport,
        onDismiss = { showBugReport = false },
    )
}

@Composable
private fun LogStatusRow(
    statusText: String,
    isRecording: Boolean,
    isCapturingRecent: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when {
            isCapturingRecent -> CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
            )
            isRecording -> Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(MaterialTheme.colorScheme.error, CircleShape),
            )
            else -> Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), CircleShape),
            )
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun LogNoteRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(16.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LogPreviewLineRow(
    text: String,
    shape: RoundedCornerShape,
    showDivider: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val severity = remember(text) { classifyLogLineSeverity(text) }
    val bgColor =
        when (severity) {
            LogLineSeverity.ERROR -> colors.errorContainer.copy(alpha = 0.25f)
            LogLineSeverity.WARNING -> colors.tertiaryContainer.copy(alpha = 0.2f)
            LogLineSeverity.NORMAL -> colors.surfaceContainerLowest
        }
    val textColor =
        when (severity) {
            LogLineSeverity.ERROR -> colors.error
            LogLineSeverity.WARNING -> colors.tertiary
            LogLineSeverity.NORMAL -> colors.onSurface
        }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = shape,
        color = bgColor,
        border = BorderStroke(0.25.dp, colors.outlineVariant.copy(alpha = 0.2f)),
    ) {
        Column {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = textColor,
                softWrap = true,
                maxLines = 12,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
            if (showDivider) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colors.outlineVariant.copy(alpha = 0.25f),
                )
            }
        }
    }
}

@Composable
fun SharedInProcessAppLogScreen(
    component: SettingsComponent,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rawLines by AppLogStore.lines.collectAsState()
    val entries = remember(rawLines) {
        rawLines.mapIndexed { idx, line -> LogEntryItem(id = idx.toLong(), text = line) }
    }
    SharedAppLogScreen(
        component = component,
        entries = entries,
        captureSourceLabel = "In-process AppLogStore",
        modifier = modifier,
        onBack = onBack,
        isInProcessOnly = true,
        onClear = AppLogStore::clear,
    )
}
