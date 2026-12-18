package com.android.xrayfa.shared.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.android.xrayfa.common.routing.PerAppProxyMode
import com.android.xrayfa.shared.navigation.SettingsComponent
import com.android.xrayfa.shared.ui.chrome.SharedListScaffold
import com.android.xrayfa.shared.ui.theme.AppRadius
import com.android.xrayfa.shared.ui.transitions.TransitionDestinations
import com.android.xrayfa.shared.ui.transitions.XrayMotion
import com.android.xrayfa.shared.ui.transitions.sharedContainer
import com.android.xrayfa.shared.ui.transitions.sharedIcon
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import kotlin.math.roundToInt

data class SharedAppListItem(
    val packageName: String,
    val appName: String,
    val selected: Boolean,
    val isSystemApp: Boolean = false,
)

@Composable
fun SharedAppsPickerScreen(
    items: List<SharedAppListItem>,
    labels: SettingsUiLabels = SettingsUiLabels(),
    appsLabels: AppsUiLabels = AppsUiLabels(),
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    searchQuery: String = "",
    onOpenSearch: (() -> Unit)? = null,
    onToggle: ((packageName: String, selected: Boolean) -> Unit)? = null,
    onClearAll: (() -> Unit)? = null,
    mode: PerAppProxyMode = PerAppProxyMode.PROXY_SELECTED,
    onModeChange: ((PerAppProxyMode) -> Unit)? = null,
    selectedCount: Int = items.count { it.selected },
    canClearAll: Boolean = selectedCount > 0,
    showSystemApps: Boolean = false,
    onToggleShowSystemApps: ((Boolean) -> Unit)? = null,
    onlySelected: Boolean = false,
    onToggleOnlySelected: ((Boolean) -> Unit)? = null,
    showPendingRestartHint: Boolean = false,
    onApplyNow: (() -> Unit)? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    isLoading: Boolean = false,
    showPermissionDenied: Boolean = false,
    permissionDeniedContent: (@Composable () -> Unit)? = null,
    readOnly: Boolean = false,
    extraActions: @Composable RowScope.() -> Unit = {},
    leadingContent: (@Composable (SharedAppListItem) -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(mode) {
        listState.scrollToItem(0)
    }

    val isAllMode = mode == PerAppProxyMode.ALL

    SharedListScaffold(
        title = labels.appsInfoTitle,
        scrolledChromeShadowElevation = 4.dp,
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = labels.cancelLabel,
                    )
                }
            }
        },
        actions = {
            if (onOpenSearch != null && !isAllMode && !showPermissionDenied) {
                IconButton(
                    onClick = onOpenSearch,
                    modifier = Modifier.sharedContainer(
                        destination = TransitionDestinations.APPS_SEARCH,
                        shape = CircleShape,
                        containerColor = Color.Transparent,
                    ),
                ) {
                    Icon(
                        Icons.Outlined.Search,
                        contentDescription = labels.appsSearchLabel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.sharedIcon(TransitionDestinations.APPS_SEARCH).size(24.dp),
                    )
                }
            }
            if (onClearAll != null && !readOnly && !isAllMode && canClearAll) {
                IconButton(onClick = onClearAll) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = labels.appsClearAllLabel,
                    )
                }
            }
            extraActions()
        },
    ) { innerPadding ->
        val emptyMessage =
            if (items.isEmpty() && onlySelected) {
                appsLabels.noSelectedInModeMessage
            } else {
                appsListEmptyMessage(
                    itemsEmpty = items.isEmpty(),
                    searchQuery = searchQuery,
                    noPackagesMessage = labels.appsNoPackagesMessage,
                    noMatchesMessage = labels.appsNoMatchesMessage,
                )
            }

        // Keep headers and body inside one LazyColumn so LargeTopAppBar collapses smoothly
        // on scroll and the sliding mode pill stays mounted across mode switches.
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        ) {
            if (onModeChange != null && !readOnly) {
                item(key = "header_mode") {
                    PerAppModeSegmentedPill(
                        mode = mode,
                        appsLabels = appsLabels,
                        onModeChange = onModeChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
            if (onModeChange != null) {
                item(key = "header_summary") {
                    PerAppRuleSummaryCard(
                        mode = mode,
                        selectedCount = selectedCount,
                        isLoading = isLoading,
                        showPendingRestartHint = showPendingRestartHint,
                        onApplyNow = onApplyNow,
                        appsLabels = appsLabels,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            when {
                isAllMode -> {
                    item(key = "state_all_mode") {
                        Box(
                            modifier = Modifier
                                .fillParentMaxHeight(0.6f)
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp),
                                )
                                Text(
                                    text = appsLabels.allModeHint,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
                showPermissionDenied && permissionDeniedContent != null -> {
                    item(key = "state_permission") {
                        Box(
                            modifier = Modifier
                                .fillParentMaxHeight(0.65f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            permissionDeniedContent()
                        }
                    }
                }
                isLoading -> {
                    item(key = "state_loading") {
                        Box(
                            modifier = Modifier
                                .fillParentMaxHeight(0.6f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(48.dp))
                        }
                    }
                }
                else -> {
                    if (onToggleOnlySelected != null || onToggleShowSystemApps != null) {
                        item(key = "header_filters") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (onToggleOnlySelected != null) {
                                    PerAppFilterChip(
                                        label = appsLabels.formatSelectedFilter(mode, selectedCount),
                                        selected = onlySelected,
                                        onToggle = onToggleOnlySelected,
                                    )
                                }
                                if (onToggleShowSystemApps != null) {
                                    PerAppFilterChip(
                                        label = appsLabels.filterSystemAppsLabel,
                                        selected = showSystemApps,
                                        onToggle = onToggleShowSystemApps,
                                    )
                                }
                            }
                        }
                    }

                    if (emptyMessage != null) {
                        item(key = "state_empty") {
                            Box(
                                modifier = Modifier
                                    .fillParentMaxHeight(0.55f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = emptyMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        itemsIndexed(items = items, key = { _, app -> app.packageName }) { index, app ->
                            SharedAppRow(app, readOnly, onToggle, appsLabels.systemBadgeLabel, leadingContent)
                            if (index < items.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Sliding-pill 3-way mode selector matching XrayFA's floating-nav and settings-card visual language
 * (`surfaceContainerLowest` capsule, hairline border, subtle `primary` 12% sliding selection pill).
 */
@Composable
private fun PerAppModeSegmentedPill(
    mode: PerAppProxyMode,
    appsLabels: AppsUiLabels,
    onModeChange: (PerAppProxyMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val options = remember(appsLabels) {
        listOf(
            PerAppProxyMode.ALL to appsLabels.modeAllLabel,
            PerAppProxyMode.PROXY_SELECTED to appsLabels.modeProxyLabel,
            PerAppProxyMode.BYPASS_SELECTED to appsLabels.modeBypassLabel,
        )
    }
    val selectedIndex = options.indexOfFirst { it.first == mode }.coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = XrayMotion.SpatialFloat,
        label = "perAppModeSelection",
    )

    Surface(
        modifier = modifier.heightIn(min = 44.dp),
        shape = CircleShape,
        color = colors.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.35f)),
        shadowElevation = 1.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
        ) {
            val itemWidth = maxWidth / options.size
            // Keep IntrinsicSize.Min inside BoxWithConstraints (SubcomposeLayout forbids intrinsic queries).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset((itemWidth.toPx() * animatedIndex).roundToInt(), 0) }
                        .width(itemWidth)
                        .fillMaxHeight()
                        .background(colors.primary.copy(alpha = 0.12f), CircleShape),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    options.forEach { (optionMode, label) ->
                        val selected = optionMode == mode
                        val contentColor by animateColorAsState(
                            targetValue = if (selected) colors.primary else colors.onSurfaceVariant,
                            animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
                            label = "perAppModeLabelColor",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onModeChange(optionMode) },
                                )
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = contentColor,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PerAppRuleSummaryCard(
    mode: PerAppProxyMode,
    selectedCount: Int,
    isLoading: Boolean,
    showPendingRestartHint: Boolean,
    onApplyNow: (() -> Unit)?,
    appsLabels: AppsUiLabels,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val showWarning = mode == PerAppProxyMode.PROXY_SELECTED && selectedCount == 0 && !isLoading
    val containerColor =
        if (showWarning) {
            colors.tertiaryContainer.copy(alpha = 0.8f)
        } else {
            colors.surfaceContainerLowest
        }
    val contentColor =
        if (showWarning) {
            colors.onTertiaryContainer
        } else {
            colors.onSurfaceVariant
        }
    val iconTint =
        if (showWarning) {
            colors.tertiary
        } else {
            colors.primary
        }
    val icon =
        when {
            showWarning -> Icons.Outlined.WarningAmber
            mode == PerAppProxyMode.ALL -> Icons.Outlined.Shield
            else -> Icons.Outlined.Info
        }
    val summaryText =
        if (isLoading && mode != PerAppProxyMode.ALL && selectedCount == 0) {
            appsLabels.modeLabel(mode)
        } else {
            appsLabels.formatRuleSummary(mode, selectedCount)
        }

    Surface(
        modifier = modifier,
        shape = AppRadius.shapeLarge,
        color = containerColor,
        border = if (showWarning) null else BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.35f)),
        shadowElevation = if (showWarning) 0.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp),
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor,
                )
            }
            if (showPendingRestartHint) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colors.outlineVariant.copy(alpha = 0.45f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = appsLabels.pendingRestartHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor,
                        modifier = Modifier.weight(1f),
                    )
                    if (onApplyNow != null) {
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = onApplyNow,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = appsLabels.applyNowLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** CMP-safe toggleable filter pill aligned with XrayFA's capsule & primary-tint style. */
@Composable
private fun PerAppFilterChip(
    label: String,
    selected: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .clip(CircleShape)
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = onToggle,
            ),
        shape = CircleShape,
        color = if (selected) {
            colors.primary.copy(alpha = 0.12f)
        } else {
            colors.surfaceContainerLowest
        },
        border = BorderStroke(
            width = 0.5.dp,
            color = if (selected) {
                colors.primary.copy(alpha = 0.35f)
            } else {
                colors.outlineVariant.copy(alpha = 0.45f)
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) colors.primary else colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The search results share row selection, spacing and accessibility with the main picker. */
@Composable
internal fun SharedAppsList(
    items: List<SharedAppListItem>,
    listState: LazyListState = rememberLazyListState(),
    readOnly: Boolean = false,
    onToggle: ((String, Boolean) -> Unit)? = null,
    systemBadgeLabel: String = "System",
    leadingContent: (@Composable (SharedAppListItem) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
    ) {
        itemsIndexed(items = items, key = { _, app -> app.packageName }) { index, app ->
            SharedAppRow(app, readOnly, onToggle, systemBadgeLabel, leadingContent)
            if (index < items.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                )
            }
        }
    }
}

@Composable
private fun SharedAppRow(
    item: SharedAppListItem,
    readOnly: Boolean,
    onToggle: ((String, Boolean) -> Unit)?,
    systemBadgeLabel: String,
    leadingContent: (@Composable (SharedAppListItem) -> Unit)?,
) {
    val selectable = !readOnly && onToggle != null
    val colors = MaterialTheme.colorScheme
    val rowContainerColor = if (selectable && item.selected) {
        colors.primary.copy(alpha = 0.06f)
    } else {
        colors.background
    }
    val displayName = item.appName.ifBlank { item.packageName }
    ListItem(
        modifier = Modifier.fillMaxWidth().then(
            if (selectable) {
                Modifier.toggleable(
                    value = item.selected,
                    role = Role.Checkbox,
                    onValueChange = { onToggle(item.packageName, it) },
                )
            } else {
                Modifier
            },
        ),
        headlineContent = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.isSystemApp) {
                    Surface(
                        shape = CircleShape,
                        color = colors.surfaceContainerHigh,
                    ) {
                        Text(
                            text = systemBadgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1,
                        )
                    }
                }
            }
        },
        supportingContent = {
            Text(
                item.packageName,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                if (leadingContent != null) {
                    leadingContent(item)
                } else {
                    Icon(
                        Icons.Outlined.Apps,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        },
        trailingContent = if (selectable) {
            { CircularSelectionIndicator(selected = item.selected) }
        } else {
            null
        },
        colors = ListItemDefaults.colors(containerColor = rowContainerColor),
    )
}

/** Lightweight circular selection indicator with spring check pop and hairline unselected ring. */
@Composable
private fun CircularSelectionIndicator(
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val fillColor by animateColorAsState(
        targetValue = if (selected) colors.primary else Color.Transparent,
        animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
        label = "circularCheckFill",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.outline.copy(alpha = 0.45f),
        animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
        label = "circularCheckBorder",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = XrayMotion.SpatialFloat,
        label = "circularCheckScale",
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = XrayMotion.EffectsFloat,
        label = "circularCheckAlpha",
    )

    Surface(
        modifier = modifier.size(24.dp),
        shape = CircleShape,
        color = fillColor,
        border = BorderStroke(1.5.dp, borderColor),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (checkAlpha > 0.01f) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier
                        .size(15.dp)
                        .graphicsLayer {
                            scaleX = checkScale
                            scaleY = checkScale
                            alpha = checkAlpha
                        },
                )
            }
        }
    }
}

@Composable
fun SharedAppsInfoScreen(
    component: SettingsComponent,
    onBack: () -> Unit,
    labels: SettingsUiLabels = SettingsUiLabels(),
    appsLabels: AppsUiLabels = AppsUiLabels(),
    modifier: Modifier = Modifier,
) {
    val state by component.state.subscribeAsState()
    val config = state.toPerAppProxyConfig()
    val activePackages = config.packagesFor().sorted()
    SharedAppsPickerScreen(
        items =
            activePackages.map { packageName ->
                SharedAppListItem(
                    packageName = packageName,
                    appName = packageName,
                    selected = true,
                )
            },
        labels = labels,
        appsLabels = appsLabels,
        mode = config.mode,
        selectedCount = activePackages.size,
        modifier = modifier,
        onBack = onBack,
        readOnly = true,
    )
}
