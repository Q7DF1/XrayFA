package com.android.xrayfa.ui.component

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.android.xrayfa.core.LogCaptureEvent
import com.android.xrayfa.shared.navigation.SettingsComponent
import com.android.xrayfa.shared.ui.rememberLogUiLabels
import com.android.xrayfa.shared.ui.settings.LogCaptureUiState
import com.android.xrayfa.shared.ui.settings.LogRecordingControls
import com.android.xrayfa.shared.ui.settings.SharedAppLogScreen
import com.android.xrayfa.viewmodel.XrayViewmodel
import kotlinx.coroutines.launch

@Composable
fun AndroidLogcatScreen(
    viewmodel: XrayViewmodel,
    settingsComponent: SettingsComponent,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries by viewmodel.logEntries.collectAsState()
    val captureState by viewmodel.logCaptureState.collectAsState()
    val durationSeconds by viewmodel.logcatDuration.collectAsState()
    val isExporting by viewmodel.isExportingLog.collectAsState()
    val context = LocalContext.current
    val labels = rememberLogUiLabels()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Auto-grab recent UID-scoped logs once on entry when idle & empty so export is 1-tap ready.
    LaunchedEffect(viewmodel) {
        if (viewmodel.logCaptureState.value is LogCaptureUiState.Idle &&
            viewmodel.logEntries.value.isEmpty()
        ) {
            viewmodel.captureRecentLogs()
        }
    }

    LaunchedEffect(viewmodel, labels) {
        viewmodel.logCaptureEvents.collect { event ->
            val message =
                when (event) {
                    LogCaptureEvent.RECENT_EMPTY -> labels.recentEmptySnackbar
                    LogCaptureEvent.CAPTURE_FAILED -> labels.captureFailedSnackbar
                }
            snackbarHostState.showSnackbar(message)
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        viewmodel.commitSaveLogToUri(context, uri) { result ->
            when (result) {
                true -> scope.launch { snackbarHostState.showSnackbar(labels.savedSnackbar) }
                false -> scope.launch { snackbarHostState.showSnackbar(labels.saveFailedSnackbar) }
                null -> Unit
            }
        }
    }

    val isRecording = captureState is LogCaptureUiState.Recording

    SharedAppLogScreen(
        component = settingsComponent,
        entries = entries,
        captureSourceLabel = "Android logcat",
        modifier = modifier.fillMaxSize(),
        labels = labels,
        onBack = onBack,
        recording = LogRecordingControls(
            captureState = captureState,
            durationSeconds = durationSeconds,
            onSelectDuration = viewmodel::setLogcatDuration,
            onToggleRecording = {
                if (isRecording) {
                    viewmodel.stopLogcatRecording()
                } else {
                    viewmodel.startLogcatRecording()
                }
            },
            onGrabRecent = viewmodel::captureRecentLogs,
        ),
        isExporting = isExporting,
        onSaveFile = { payload, fileName ->
            viewmodel.stageSaveLogPayload(payload)
            runCatching {
                createDocumentLauncher.launch(fileName)
            }.onFailure {
                viewmodel.commitSaveLogToUri(context, null) {}
                scope.launch { snackbarHostState.showSnackbar(labels.saveFailedSnackbar) }
            }
        },
        onShareFile = { payload, fileName ->
            viewmodel.shareLogFile(
                context = context,
                fileName = fileName,
                payload = payload,
                chooserTitle = labels.exportShareTitle,
                onFailed = {
                    scope.launch { snackbarHostState.showSnackbar(labels.shareFailedSnackbar) }
                },
            )
        },
        onClear = viewmodel::clearLogs,
        snackbarHostState = snackbarHostState,
    )
}
