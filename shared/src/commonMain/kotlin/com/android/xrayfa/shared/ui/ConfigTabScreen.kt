package com.android.xrayfa.shared.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.android.xrayfa.shared.ui.theme.AppRadius
import com.android.xrayfa.shared.ui.theme.danger
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.isJsonConfig
import com.android.xrayfa.model.isManagedXDrive
import com.android.xrayfa.model.canShareConfiguration
import com.android.xrayfa.shared.ui.config.jsonConfigErrorText
import com.android.xrayfa.shared.navigation.ConfigComponent
import com.android.xrayfa.shared.resources.*
import com.android.xrayfa.shared.ui.chrome.SharedListScaffold
import com.android.xrayfa.shared.ui.config.ConfigTabChromeState
import com.android.xrayfa.shared.ui.config.SharedConfigFilterBar
import com.android.xrayfa.shared.ui.config.SharedConfigImportMenu
import com.android.xrayfa.shared.ui.config.SharedConfigSection
import com.android.xrayfa.shared.ui.config.shouldCommitOverlayScroll
import com.android.xrayfa.shared.ui.nav.rememberFloatingNavClearance
import com.android.xrayfa.shared.ui.platform.LocalPlatformRootHooks
import com.android.xrayfa.shared.ui.transitions.TransitionDestinations
import com.android.xrayfa.shared.ui.transitions.sharedContainer
import com.android.xrayfa.shared.ui.transitions.sharedIcon
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import kotlinx.coroutines.flow.distinctUntilChanged
import com.android.xrayfa.shared.ui.config.selectedNodeViewport
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ConfigTabScreen(
    component: ConfigComponent,
    chromeState: ConfigTabChromeState,
    onNodeSelectedNavigateHome: () -> Unit,
    onOpenNodeEdit: (Int) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenJsonConfig: (Int) -> Unit,
) {
    val platformHooks = LocalPlatformRootHooks.current
    val configLabels = rememberConfigUiLabels()
    val settingsLabels = rememberSettingsUiLabels()
    val configState by component.state.subscribeAsState()
    val configBottomClearance = rememberFloatingNavClearance()
    var shareNode by remember { mutableStateOf<Node?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    val selectedIndex = configState.nodes.indexOfFirst { it.selected }
    LaunchedEffect(selectedIndex, configState.nodes) {
        snapshotFlow {
            selectedNodeViewport(selectedIndex, chromeState.listState.layoutInfo.visibleItemsInfo.map { it.index })
        }.distinctUntilChanged().collect { chromeState.selectedNodeViewport = it }
    }
    LaunchedEffect(chromeState.requestLocateSelected) {
        if (chromeState.requestLocateSelected) {
            if (selectedIndex >= 0) chromeState.listState.animateScrollToItem(selectedIndex)
            chromeState.requestLocateSelected = false
        }
    }

    LaunchedEffect(chromeState.pendingOverlayScroll, configState.searchQuery, configState.nodes) {
        val pending = chromeState.pendingOverlayScroll ?: return@LaunchedEffect
        if (!shouldCommitOverlayScroll(pending, configState.searchQuery, configState.nodes)) {
            return@LaunchedEffect
        }
        val index = configState.nodes.indexOfFirst { it.id == pending.nodeId }
        if (index >= 0) {
            chromeState.listState.animateScrollToItem(index)
        }
        chromeState.pendingOverlayScroll = null
    }

    SharedListScaffold(
        title = stringResource(Res.string.config),
        largeTitle = false,
        collapseTitleOnScroll = true,
        titleExpandKey = configState.selectedFilterId,
        titleCollapseState = chromeState.titleCollapseState,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        footerUnderBar = {
            SharedConfigFilterBar(
                component = component,
                trailingContent = {
                    Row {
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Sort,
                                    contentDescription = stringResource(Res.string.config_sort),
                                    tint = if (configState.sortByDelay) MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                shape = AppRadius.shapeMedium,
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.config_sort_default)) },
                                    leadingIcon = { if (!configState.sortByDelay) Icon(Icons.Filled.Check, contentDescription = null) },
                                    onClick = { showSortMenu = false; component.onSetSortByDelay(false) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.config_sort_delay)) },
                                    leadingIcon = { if (configState.sortByDelay) Icon(Icons.Filled.Check, contentDescription = null) },
                                    onClick = { showSortMenu = false; component.onSetSortByDelay(true) },
                                )
                            }
                        }
                        IconButton(onClick = component::onTestAllDelays) {
                            Icon(
                                imageVector = Icons.Outlined.Speed,
                                contentDescription = configLabels.speedTestAllLabel,
                                tint =
                                    if (configState.testingAll) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
            )
        },
        actions = {
            IconButton(
                onClick = onOpenSearch,
                modifier = Modifier.sharedContainer(
                    destination = TransitionDestinations.SEARCH,
                    shape = CircleShape,
                    containerColor = Color.Transparent,
                ),
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = configLabels.searchLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.sharedIcon(TransitionDestinations.SEARCH).size(24.dp),
                )
            }
            IconButton(
                onClick = { onOpenNodeEdit(0) },
                modifier =
                    Modifier.sharedContainer(
                        destination = TransitionDestinations.NODE_EDIT_NEW,
                        shape = CircleShape,
                        containerColor = Color.Transparent,
                    ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = configLabels.createConfigLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.sharedIcon(
                        destination = TransitionDestinations.NODE_EDIT_NEW,
                        crossfadeContent = true,
                    ).size(24.dp),
                )
            }
            SharedConfigImportMenu(
                onImportFromClipboard = component::onImportFromClipboard,
                modifier =
                    Modifier
                        .sharedContainer(
                            destination = TransitionDestinations.QR,
                            shape = CircleShape,
                            containerColor = Color.Transparent,
                        ),
                onScanQr = onOpenQrScanner,
                importFromClipboardLabel = stringResource(Res.string.clipboard_import),
                scanQrLabel = settingsLabels.scanQrLabel,
                additionalMenuItems = { dismiss ->
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.json_config_import)) },
                        leadingIcon = {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null)
                        },
                        onClick = { dismiss(); onOpenJsonConfig(0) },
                    )
                    val danger = MaterialTheme.colorScheme.danger
                    DropdownMenuItem(
                        text = { Text(configLabels.deleteAllLabel, color = danger.content) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = danger.content,
                            )
                        },
                        onClick = {
                            dismiss()
                            component.onShowDeleteAll()
                        },
                    )
                },
            )
        },
    ) { innerPadding ->
        SharedConfigSection(
            component = component,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            labels = configLabels,
            listState = chromeState.listState,
            showFilterBar = false,
            listContentPadding = PaddingValues(bottom = configBottomClearance),
            nodeDelayMap = configState.nodeDelayMap,
            onNodeSelected = { node ->
                component.onSelectNode(node.id, onNodeSelectedNavigateHome)
            },
            rowModifier = { node ->
                Modifier.sharedContainer(
                    destination = TransitionDestinations.nodeEdit(node.id),
                    shape = RectangleShape,
                    containerColor = Color.Transparent,
                )
            },
            onEmptyAddClick = { onOpenNodeEdit(0) },
            onEditNode = { node -> if (node.isJsonConfig && !node.isManagedXDrive) onOpenJsonConfig(node.id) else onOpenNodeEdit(node.id) },
            onDeleteNode = component::onShowDeleteNode,
            onShareNode = { node -> if (node.canShareConfiguration) shareNode = node },
        )
    }

    configState.configError?.let { reason ->
        AlertDialog(onDismissRequest = component::onDismissConfigError, text = { Text(jsonConfigErrorText(reason)) }, confirmButton = { TextButton(onClick = component::onDismissConfigError) { Text(configLabels.cancelLabel) } })
    }
    configState.linkImportError?.let { message ->
        AlertDialog(
            onDismissRequest = component::onDismissConfigError,
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = component::onDismissConfigError) { Text(configLabels.cancelLabel) }
            },
        )
    }
    configState.deleteTarget?.let { node ->
        val danger = MaterialTheme.colorScheme.danger
        AlertDialog(
            onDismissRequest = component::onDismissDeleteNode,
            title = { Text(configLabels.deleteNodeTitle) },
            text = { Text(node.remark?.ifBlank { node.url } ?: node.url) },
            confirmButton = {
                TextButton(
                    onClick = component::onConfirmDeleteNode,
                    colors = ButtonDefaults.textButtonColors(contentColor = danger.content),
                ) {
                    Text(configLabels.deleteLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = component::onDismissDeleteNode) {
                    Text(configLabels.cancelLabel)
                }
            },
        )
    }

    if (configState.pendingDeleteAll) {
        val danger = MaterialTheme.colorScheme.danger
        AlertDialog(
            onDismissRequest = component::onDismissDeleteAll,
            title = { Text(configLabels.deleteAllTitle) },
            text = { Text(configLabels.deleteAllConfirm) },
            confirmButton = {
                Button(
                    onClick = component::onConfirmDeleteAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = danger.container,
                        contentColor = danger.onContainer,
                    ),
                ) {
                    Text(configLabels.deleteLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = component::onDismissDeleteAll) {
                    Text(configLabels.cancelLabel)
                }
            },
        )
    }

    shareNode?.takeIf { it.canShareConfiguration }?.let { node ->
        platformHooks.ShareNode(node = node, onDismiss = { shareNode = null })
    }
}
