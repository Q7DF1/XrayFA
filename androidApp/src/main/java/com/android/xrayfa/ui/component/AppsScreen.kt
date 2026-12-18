package com.android.xrayfa.ui.component

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.android.xrayfa.R
import com.android.xrayfa.common.routing.PerAppProxyMode
import com.android.xrayfa.repository.AppInfoRepository.PermissionState
import com.android.xrayfa.shared.ui.rememberAppsUiLabels
import com.android.xrayfa.shared.ui.rememberSettingsUiLabels
import com.android.xrayfa.shared.ui.settings.SharedAppListItem
import com.android.xrayfa.shared.ui.settings.SharedAppsPickerScreen
import com.android.xrayfa.shared.ui.settings.SharedAppsSearchScreen
import com.android.xrayfa.viewmodel.AppsViewmodel

@Composable
fun AndroidAppsScreen(
    viewmodel: AppsViewmodel,
    onOpenSearch: () -> Unit,
    onBack: () -> Unit,
) {
    AppsScreen(viewmodel = viewmodel, onBack = onBack, onOpenSearch = onOpenSearch)
}

@Composable
fun AndroidAppsSearchScreen(
    viewmodel: AppsViewmodel,
    onBack: () -> Unit,
) {
    AppsScreen(viewmodel = viewmodel, onBack = onBack, searchMode = true)
}

@Composable
fun AppsScreen(
    viewmodel: AppsViewmodel,
    onBack: () -> Unit,
    onOpenSearch: (() -> Unit)? = null,
    searchMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val config by viewmodel.config.collectAsState()
    val isLoading by viewmodel.loading.collectAsState()
    val hasLoadedApps by viewmodel.hasLoadedApps.collectAsState()
    val permissionState by viewmodel.permissionState.collectAsState()
    val pickerItems by viewmodel.pickerApps.collectAsState()
    val searchItems by viewmodel.searchApps.collectAsState()
    val icons by viewmodel.appIcons.collectAsState()
    val searchQuery by viewmodel.searchQuery.collectAsState()
    val selectedCount by viewmodel.selectedCount.collectAsState()
    val canClearAll by viewmodel.canClearAll.collectAsState()
    val showSystemApps by viewmodel.showSystemApps.collectAsState()
    val onlySelected by viewmodel.onlySelected.collectAsState()
    val showPendingRestartHint by viewmodel.showPendingRestartHint.collectAsState()

    val mode = config?.mode ?: PerAppProxyMode.ALL
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, activity) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> viewmodel.recheckPermission()
                    Lifecycle.Event.ON_STOP -> {
                        if (activity?.isChangingConfigurations != true) {
                            viewmodel.onAppBackgrounded()
                        }
                    }
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(config, permissionState) {
        val activeMode = config?.mode ?: return@LaunchedEffect
        if (activeMode != PerAppProxyMode.ALL && permissionState != PermissionState.DENIED) {
            viewmodel.load()
        }
    }

    val labels = rememberSettingsUiLabels()
    val appsLabels = rememberAppsUiLabels()
    val snackbarHostState = remember { SnackbarHostState() }

    if (!searchMode) {
        LaunchedEffect(viewmodel, appsLabels) {
            viewmodel.clearedEvent.collect { snapshot ->
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = appsLabels.clearedSnackbarMessage,
                    actionLabel = appsLabels.undoLabel,
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewmodel.restoreClearedSelection(snapshot)
                }
            }
        }
    }

    val appIcon: @Composable (SharedAppListItem) -> Unit = { item ->
        icons[item.packageName]?.let { painter ->
            Image(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
            )
        }
    }
    val effectiveLoading =
        config == null ||
            (mode != PerAppProxyMode.ALL && permissionState != PermissionState.DENIED && (isLoading || !hasLoadedApps))

    if (searchMode) {
        SharedAppsSearchScreen(
            items = searchItems,
            searchQuery = searchQuery,
            onSearchQueryChange = viewmodel::onSearch,
            onToggle = viewmodel::togglePackage,
            onBack = {
                viewmodel.onSearchScreenExited()
                onBack()
            },
            labels = labels,
            appsLabels = appsLabels,
            mode = mode,
            selectedCount = selectedCount,
            showModeBanner = true,
            isLoading = effectiveLoading,
            leadingContent = appIcon,
            modifier = modifier,
        )
    } else {
        SharedAppsPickerScreen(
            items = pickerItems,
            labels = labels,
            appsLabels = appsLabels,
            modifier = modifier.fillMaxSize(),
            onBack = onBack,
            searchQuery = "",
            onOpenSearch = onOpenSearch,
            onToggle = viewmodel::togglePackage,
            onClearAll = viewmodel::clearActiveModePackages,
            mode = mode,
            onModeChange = viewmodel::setMode,
            selectedCount = selectedCount,
            canClearAll = canClearAll,
            showSystemApps = showSystemApps,
            onToggleShowSystemApps = viewmodel::setShowSystemApps,
            onlySelected = onlySelected,
            onToggleOnlySelected = viewmodel::setOnlySelected,
            showPendingRestartHint = showPendingRestartHint,
            onApplyNow = viewmodel::applyPendingChangesNow,
            snackbarHostState = snackbarHostState,
            isLoading = effectiveLoading,
            showPermissionDenied = mode != PerAppProxyMode.ALL && permissionState == PermissionState.DENIED,
            permissionDeniedContent = {
                PermissionRequiredContent(onRetry = { viewmodel.recheckPermission() })
            },
            leadingContent = appIcon,
        )
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

@Composable
private fun PermissionRequiredContent(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appName = stringResource(R.string.app_name)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.PrivacyTip,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.apps_permission_required_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.apps_permission_required_desc, appName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                val intent =
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                runCatching { context.startActivity(intent) }
            },
        ) {
            Text(stringResource(R.string.apps_permission_open_settings))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onRetry) {
            Text(stringResource(R.string.apps_permission_retry))
        }
    }
}
