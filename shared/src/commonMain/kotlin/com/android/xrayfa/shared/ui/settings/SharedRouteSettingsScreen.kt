package com.android.xrayfa.shared.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.android.xrayfa.common.routing.BuiltInRoutePreset
import com.android.xrayfa.common.routing.DomainStrategy
import com.android.xrayfa.common.routing.RoutePresetRules
import com.android.xrayfa.common.routing.RouteRuleEntry
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.common.routing.Rule
import com.android.xrayfa.common.routing.addCustomRouteRule
import com.android.xrayfa.common.routing.buildRouteRuleEntries
import com.android.xrayfa.common.routing.decodeRules
import com.android.xrayfa.common.routing.flattenRouteRuleEntries
import com.android.xrayfa.common.routing.moveRouteRuleEntry
import com.android.xrayfa.common.routing.removeCustomRouteRule
import com.android.xrayfa.common.routing.toggleCustomRouteRule
import com.android.xrayfa.common.routing.togglePresetRule
import com.android.xrayfa.common.routing.updateCustomRouteRule
import com.android.xrayfa.shared.navigation.SettingsComponent
import com.android.xrayfa.shared.ui.chrome.SharedListScaffold
import com.android.xrayfa.shared.ui.icons.Icons
import com.android.xrayfa.shared.ui.theme.danger
import com.android.xrayfa.shared.ui.widgets.SharedGlassToggle
import com.android.xrayfa.shared.ui.widgets.SharedModalBottomSheet
import com.android.xrayfa.shared.ui.widgets.SharedOptionPickerField
import com.arkivanov.decompose.extensions.compose.subscribeAsState

private data class CompletedRouteDrag(
    val sourceEntries: List<RouteRuleEntry>,
    val startIndex: Int,
    val targetIndex: Int,
    val landingTranslationY: Float,
)

private fun String?.toRouteRuleTitle(labels: RouteSettingsUiLabels): String =
    when (this) {
        null -> labels.customRuleFallbackTitle
        RoutePresetRules.TELEGRAM_TAG -> labels.proxyTelegramGoogleLabel
        RoutePresetRules.CHINA_TAG -> labels.bypassChinaLabel
        RoutePresetRules.AD_BLOCK_TAG -> labels.blockAdsLabel
        else -> this
    }

private fun BuiltInRoutePreset.displayText(labels: RouteSettingsUiLabels): Pair<String, String> =
    when (this) {
        BuiltInRoutePreset.BYPASS_CHINA -> labels.bypassChinaLabel to labels.bypassChinaDescription
        BuiltInRoutePreset.BYPASS_RUSSIA -> labels.bypassRussiaLabel to labels.bypassRussiaDescription
        BuiltInRoutePreset.PROXY_TELEGRAM_GOOGLE ->
            labels.proxyTelegramGoogleLabel to labels.proxyTelegramGoogleDescription
        BuiltInRoutePreset.BLOCK_ADS -> labels.blockAdsLabel to labels.blockAdsDescription
    }

private fun Rule.toSummaryText(labels: RouteSettingsUiLabels): String {
    val parts = buildList {
        domain?.takeIf { it.isNotEmpty() }?.let { add(it.joinToString(", ")) }
        ip?.takeIf { it.isNotEmpty() }?.let { add(it.joinToString(", ")) }
        port?.takeIf { it.isNotBlank() }?.let { add("${labels.portPrefix} $it") }
    }
    return parts.joinToString(" · ").ifEmpty { labels.customRuleFallbackTitle }
}

@Composable
fun SharedRouteSettingsScreen(
    component: SettingsComponent,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    labels: RouteSettingsUiLabels = RouteSettingsUiLabels(),
) {
    val settingsState by component.state.subscribeAsState()
    val haptic = LocalHapticFeedback.current

    var lastSyncedRoutingRules by remember { mutableStateOf(settingsState.routingRules) }
    val pendingPersistedRules = remember { mutableListOf<List<Rule>>() }
    var allRules by remember { mutableStateOf(decodeRules(settingsState.routingRules)) }
    if (settingsState.routingRules != lastSyncedRoutingRules) {
        lastSyncedRoutingRules = settingsState.routingRules
        val decoded = decodeRules(settingsState.routingRules)
        val pendingIndex = pendingPersistedRules.indexOf(decoded)
        if (pendingIndex >= 0) {
            pendingPersistedRules.subList(0, pendingIndex + 1).clear()
        } else if (pendingPersistedRules.isEmpty() && decoded != allRules) {
            allRules = decoded
        }
    }
    val displayedEntries by remember { derivedStateOf { buildRouteRuleEntries(allRules) } }
    var draggingStartIndex by remember { mutableIntStateOf(-1) }
    var draggingTargetIndex by remember { mutableIntStateOf(-1) }
    var draggedSlotHeight by remember { mutableFloatStateOf(0f) }
    var dragTranslationY by remember { mutableFloatStateOf(0f) }
    var isSettling by remember { mutableStateOf(false) }
    val settleAnimatable = remember { Animatable(0f) }
    val rowCoords = remember { mutableStateMapOf<String, LayoutCoordinates>() }
    val handleCoords = remember { mutableStateMapOf<String, LayoutCoordinates>() }
    var listColumnCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    var showAddSheet by remember { mutableStateOf(false) }
    var editingCustomIndex by remember { mutableStateOf<Int?>(null) }
    val isRouteMode = settingsState.routingMode == RoutingMode.ROUTE.code

    val persistRules = { updated: List<Rule> ->
        allRules = updated
        pendingPersistedRules.add(updated)
        component.onSetRoutingRules(updated)
    }

    SharedListScaffold(
        scrolledChromeShadowElevation = 4.dp,
        title = labels.title,
        modifier = modifier.fillMaxSize(),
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
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { if (isRouteMode) showAddSheet = true },
                icon = { Icon(Icons.Default.Add, contentDescription = labels.addCustomRuleLabel) },
                text = { Text(labels.addCustomRuleLabel) },
                containerColor =
                    if (isRouteMode) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                contentColor =
                    if (isRouteMode) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                    },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                SharedSettingsGroup(groupName = labels.routingModeSectionTitle) {
                    SharedRoutingModeSelector(
                        labels = labels,
                        currentMode = RoutingMode.fromCode(settingsState.routingMode),
                        onModeSelected = component::onSetRoutingMode,
                    )
                }
            }

            item {
                SharedSettingsGroup(groupName = labels.domainStrategySectionTitle) {
                    SharedDomainStrategySelector(
                        labels = labels,
                        currentStrategy = DomainStrategy.fromCode(settingsState.domainStrategy),
                        onStrategySelected = component::onSetDomainStrategy,
                    )
                }
            }

            item {
                val canDragAny = isRouteMode && displayedEntries.size > 1
                val isAnyDragging = draggingStartIndex >= 0
                SharedSettingsGroup(groupName = labels.routingRulesSectionTitle) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { listColumnCoords = it }
                                .pointerInput(isRouteMode) {
                                    if (!isRouteMode) return@pointerInput
                                    while (true) {
                                        val completedDrag =
                                            awaitPointerEventScope {
                                                val down = awaitFirstDown(
                                                    requireUnconsumed = false,
                                                    pass = PointerEventPass.Initial,
                                                )
                                                val parent = listColumnCoords?.takeIf { it.isAttached } ?: return@awaitPointerEventScope null
                                                val currentList = displayedEntries
                                                val currentCount = currentList.size
                                                if (currentCount <= 1) return@awaitPointerEventScope null
                                                val startIdx =
                                                    (0 until currentCount).firstOrNull { i ->
                                                        val coords = handleCoords[currentList[i].key]?.takeIf { it.isAttached }
                                                            ?: return@firstOrNull false
                                                        parent.localBoundingBoxOf(coords, clipBounds = false).contains(down.position)
                                                    } ?: return@awaitPointerEventScope null

                                                // Snapshot stationary pre-drag geometry of every row once.
                                                val slotTops = FloatArray(currentCount)
                                                val slotBottoms = FloatArray(currentCount)
                                                for (i in 0 until currentCount) {
                                                    val coords = rowCoords[currentList[i].key]?.takeIf { it.isAttached }
                                                        ?: return@awaitPointerEventScope null
                                                    val box = parent.localBoundingBoxOf(coords, clipBounds = false)
                                                    slotTops[i] = box.top
                                                    slotBottoms[i] = box.bottom
                                                }
                                                val slotHeight =
                                                    if (startIdx < currentCount - 1) {
                                                        (slotTops[startIdx + 1] - slotTops[startIdx]).coerceAtLeast(1f)
                                                    } else {
                                                        (slotBottoms[startIdx] - slotTops[startIdx]).coerceAtLeast(1f)
                                                    }
                                                val minTranslation = slotTops[0] - slotTops[startIdx]
                                                val maxTranslation = slotBottoms[currentCount - 1] - slotBottoms[startIdx]

                                                down.consume()
                                                var targetIdx = startIdx
                                                Snapshot.withMutableSnapshot {
                                                    draggingStartIndex = startIdx
                                                    draggingTargetIndex = startIdx
                                                    draggedSlotHeight = slotHeight
                                                    dragTranslationY = 0f
                                                    isSettling = false
                                                }
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                val startFingerY = down.position.y
                                                while (true) {
                                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                    if (!change.pressed) {
                                                        change.consume()
                                                        break
                                                    }
                                                    val rawDelta = (change.position.y - startFingerY)
                                                        .coerceIn(minTranslation, maxTranslation)
                                                    change.consume()
                                                    // Use leading edge (top when moving up, bottom when moving down) against
                                                    // each sibling's midpoint so tall rows can always swap past shorter rows.
                                                    var nextTarget = startIdx
                                                    if (rawDelta < 0f) {
                                                        val draggedTop = slotTops[startIdx] + rawDelta
                                                        for (j in startIdx - 1 downTo 0) {
                                                            if (draggedTop < (slotTops[j] + slotBottoms[j]) / 2f) {
                                                                nextTarget = j
                                                            } else {
                                                                break
                                                            }
                                                        }
                                                    } else if (rawDelta > 0f) {
                                                        val draggedBottom = slotBottoms[startIdx] + rawDelta
                                                        for (j in startIdx + 1 until currentCount) {
                                                            if (draggedBottom > (slotTops[j] + slotBottoms[j]) / 2f) {
                                                                nextTarget = j
                                                            } else {
                                                                break
                                                            }
                                                        }
                                                    }
                                                    dragTranslationY = rawDelta
                                                    if (nextTarget != targetIdx) {
                                                        targetIdx = nextTarget
                                                        draggingTargetIndex = nextTarget
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }
                                                val landingY =
                                                    when {
                                                        targetIdx < startIdx -> slotTops[targetIdx] - slotTops[startIdx]
                                                        targetIdx > startIdx -> slotBottoms[targetIdx] - slotBottoms[startIdx]
                                                        else -> 0f
                                                    }
                                                CompletedRouteDrag(
                                                    sourceEntries = currentList,
                                                    startIndex = startIdx,
                                                    targetIndex = targetIdx,
                                                    landingTranslationY = landingY,
                                                )
                                            } ?: continue

                                        var committed = false
                                        try {
                                            settleAnimatable.snapTo(dragTranslationY)
                                            isSettling = true
                                            // 165ms guarantees sibling 140ms tweens and 140ms lift fade have
                                            // completely settled at 0.0px error before the atomic layout swap.
                                            settleAnimatable.animateTo(
                                                targetValue = completedDrag.landingTranslationY,
                                                animationSpec = tween(durationMillis = 165, easing = FastOutSlowInEasing),
                                            )
                                            val previousAllRules = allRules
                                            val reordered =
                                                if (completedDrag.targetIndex != completedDrag.startIndex) {
                                                    moveRouteRuleEntry(
                                                        completedDrag.sourceEntries,
                                                        completedDrag.startIndex,
                                                        completedDrag.targetIndex,
                                                    )
                                                } else {
                                                    completedDrag.sourceEntries
                                                }
                                            val updated =
                                                if (reordered !== completedDrag.sourceEntries) {
                                                    flattenRouteRuleEntries(previousAllRules, reordered)
                                                } else {
                                                    previousAllRules
                                                }
                                            Snapshot.withMutableSnapshot {
                                                if (updated != previousAllRules) {
                                                    allRules = updated
                                                }
                                                draggingStartIndex = -1
                                                draggingTargetIndex = -1
                                                draggedSlotHeight = 0f
                                                dragTranslationY = 0f
                                                isSettling = false
                                            }
                                            settleAnimatable.snapTo(0f)
                                            committed = true
                                            if (updated != previousAllRules) {
                                                pendingPersistedRules.add(updated)
                                                component.onSetRoutingRules(updated)
                                            }
                                        } finally {
                                            if (!committed) {
                                                Snapshot.withMutableSnapshot {
                                                    draggingStartIndex = -1
                                                    draggingTargetIndex = -1
                                                    draggedSlotHeight = 0f
                                                    dragTranslationY = 0f
                                                    isSettling = false
                                                }
                                            }
                                        }
                                    }
                                },
                    ) {
                        displayedEntries.forEachIndexed { index, entry ->
                            key(entry.key) {
                                val isDragging = isAnyDragging && draggingStartIndex == index
                                val isLifted = isDragging && !isSettling
                                val dragRowShape = RoundedCornerShape(16.dp)
                                val scale by animateFloatAsState(
                                    targetValue = if (isLifted) 1.02f else 1f,
                                    animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                                    label = "route_drag_scale",
                                )
                                val liftElevation by animateFloatAsState(
                                    targetValue = if (isLifted) 12f else 0f,
                                    animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                                    label = "route_drag_elevation",
                                )
                                val borderAlpha by animateFloatAsState(
                                    targetValue = if (isLifted) 0.55f else 0f,
                                    animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                                    label = "route_drag_border",
                                )
                                val dividerAlpha by animateFloatAsState(
                                    targetValue = if (index < displayedEntries.lastIndex && !isLifted) 1f else 0f,
                                    animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
                                    label = "route_divider_alpha",
                                )
                                val siblingTargetOffset =
                                    when {
                                        !isAnyDragging || isDragging -> 0f
                                        draggingStartIndex > index && draggingTargetIndex <= index -> draggedSlotHeight
                                        draggingStartIndex < index && draggingTargetIndex >= index -> -draggedSlotHeight
                                        else -> 0f
                                    }
                                val animatedSiblingOffset by animateFloatAsState(
                                    targetValue = siblingTargetOffset,
                                    animationSpec =
                                        if (isAnyDragging) {
                                            tween(durationMillis = 140, easing = FastOutSlowInEasing)
                                        } else {
                                            snap()
                                        },
                                    label = "route_sibling_shift",
                                )
                                val rowTranslationY =
                                    when {
                                        !isAnyDragging -> 0f
                                        isDragging -> if (isSettling) settleAnimatable.value else dragTranslationY
                                        else -> animatedSiblingOffset
                                    }
                                val canDragThis = canDragAny

                                val dragHandleModifier =
                                    Modifier.onGloballyPositioned { coords ->
                                        if (coords.isAttached) {
                                            handleCoords[entry.key] = coords
                                        }
                                    }

                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .zIndex(if (isDragging) 1f else 0f)
                                            .onGloballyPositioned { coords ->
                                                if (coords.isAttached && !isAnyDragging) {
                                                    rowCoords[entry.key] = coords
                                                }
                                            }
                                            .graphicsLayer {
                                                translationY = rowTranslationY
                                                scaleX = scale
                                                scaleY = scale
                                                shadowElevation = liftElevation
                                                shape = dragRowShape
                                            }
                                            .background(
                                                color =
                                                    if (isDragging) {
                                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                                    } else {
                                                        Color.Transparent
                                                    },
                                                shape = dragRowShape,
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = borderAlpha),
                                                shape = dragRowShape,
                                            ),
                                ) {
                                    when (entry) {
                                        is RouteRuleEntry.Preset -> {
                                            val (label, description) = entry.preset.displayText(labels)
                                            SharedUnifiedPresetRuleRow(
                                                label = label,
                                                description = description,
                                                checked = entry.enabled,
                                                enabled = isRouteMode,
                                                draggable = canDragThis,
                                                dragHandleDescription = "${labels.dragToReorderLabel}: $label",
                                                dragHandleModifier = dragHandleModifier,
                                                onCheckedChange = { checked ->
                                                    persistRules(togglePresetRule(allRules, entry.preset, checked))
                                                },
                                            )
                                        }
                                        is RouteRuleEntry.Custom -> {
                                            val title = entry.rule.ruleTag.toRouteRuleTitle(labels)
                                            SharedUnifiedCustomRuleRow(
                                                rule = entry.rule,
                                                title = title,
                                                summary = entry.rule.toSummaryText(labels),
                                                checked = entry.enabled,
                                                enabled = isRouteMode,
                                                draggable = canDragThis,
                                                dragHandleDescription = "${labels.dragToReorderLabel}: $title",
                                                dragHandleModifier = dragHandleModifier,
                                                onCheckedChange = { checked ->
                                                    persistRules(
                                                        toggleCustomRouteRule(allRules, displayedEntries, index, checked),
                                                    )
                                                },
                                                onEdit = { editingCustomIndex = index },
                                            )
                                        }
                                    }

                                    // Keep divider permanently in layout so row height never shifts during or after drag.
                                    HorizontalDivider(
                                        modifier =
                                            Modifier
                                                .padding(horizontal = 16.dp)
                                                .alpha(dividerAlpha),
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    text = labels.routingRulesDragHint,
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        if (isRouteMode) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        },
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
                )
            }
        }
    }

    if (showAddSheet) {
        SharedRuleEditorBottomSheet(
            title = labels.createCustomRuleTitle,
            confirmLabel = labels.confirmAddLabel,
            labels = labels,
            initialRule = null,
            onDismiss = { showAddSheet = false },
            onConfirm = { newRule ->
                persistRules(addCustomRouteRule(allRules, newRule))
                showAddSheet = false
            },
        )
    }

    val editIdx = editingCustomIndex
    val editingEntry = editIdx?.let { displayedEntries.getOrNull(it) as? RouteRuleEntry.Custom }
    if (editIdx != null && editingEntry != null) {
        SharedRuleEditorBottomSheet(
            title = labels.editCustomRuleTitle,
            confirmLabel = labels.saveRuleLabel,
            labels = labels,
            initialRule = editingEntry.rule,
            onDismiss = { editingCustomIndex = null },
            onDelete = {
                persistRules(removeCustomRouteRule(allRules, displayedEntries, editIdx))
                editingCustomIndex = null
            },
            onConfirm = { updatedRule ->
                persistRules(updateCustomRouteRule(allRules, displayedEntries, editIdx, updatedRule))
                editingCustomIndex = null
            },
        )
    }
}

@Composable
private fun RouteDragHandle(
    visible: Boolean,
    enabled: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    if (visible) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                modifier
                    .size(width = 36.dp, height = 48.dp)
                    .semantics { this.contentDescription = contentDescription },
        ) {
            Icon(
                imageVector = Icons.Default.DragHandle,
                contentDescription = null,
                tint =
                    if (enabled) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f)
                    },
                modifier = Modifier.size(22.dp),
            )
        }
    } else {
        Spacer(modifier = Modifier.width(36.dp))
    }
}

@Composable
private fun SharedUnifiedPresetRuleRow(
    label: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    draggable: Boolean,
    dragHandleDescription: String,
    dragHandleModifier: Modifier,
    onCheckedChange: (Boolean) -> Unit,
) {
    val activeAlpha = if (enabled && checked) 1f else if (enabled) 0.72f else 0.38f
    ListItem(
        leadingContent = {
            RouteDragHandle(
                visible = true,
                enabled = draggable,
                contentDescription = dragHandleDescription,
                modifier = dragHandleModifier,
            )
        },
        headlineContent = {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = activeAlpha),
            )
        },
        supportingContent = {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = activeAlpha),
            )
        },
        trailingContent = {
            SharedGlassToggle(
                checked = checked,
                onCheckedChange = onCheckedChange,
                contentDescription = label,
                enabled = enabled,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
private fun SharedUnifiedCustomRuleRow(
    rule: Rule,
    title: String,
    summary: String,
    checked: Boolean,
    enabled: Boolean,
    draggable: Boolean,
    dragHandleDescription: String,
    dragHandleModifier: Modifier,
    onCheckedChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    val activeAlpha = if (enabled && checked) 1f else if (enabled) 0.72f else 0.38f
    val outboundTag = rule.outboundTag?.trim().orEmpty().ifEmpty { "proxy" }
    val danger = MaterialTheme.colorScheme.danger
    val (pillBg, pillFg) =
        when (outboundTag.lowercase()) {
            "direct" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
            "block" -> danger.tonalContainer to danger.onTonalContainer
            else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        }

    ListItem(
        modifier = Modifier.clickable(enabled = enabled, onClick = onEdit),
        leadingContent = {
            RouteDragHandle(
                visible = true,
                enabled = draggable,
                contentDescription = dragHandleDescription,
                modifier = dragHandleModifier,
            )
        },
        headlineContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = activeAlpha),
                    modifier = Modifier.weight(1f, fill = false),
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = pillBg.copy(alpha = activeAlpha),
                ) {
                    Text(
                        text = outboundTag,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = pillFg.copy(alpha = activeAlpha),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        },
        supportingContent = {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = activeAlpha),
            )
        },
        trailingContent = {
            SharedGlassToggle(
                checked = checked,
                onCheckedChange = onCheckedChange,
                contentDescription = title,
                enabled = enabled,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SharedRuleEditorBottomSheet(
    title: String,
    confirmLabel: String,
    labels: RouteSettingsUiLabels,
    initialRule: Rule?,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onConfirm: (Rule) -> Unit,
) {
    var ruleTag by remember(initialRule) { mutableStateOf(initialRule?.ruleTag.orEmpty()) }
    var outboundTag by remember(initialRule) { mutableStateOf(initialRule?.outboundTag ?: "proxy") }
    var domains by remember(initialRule) { mutableStateOf(initialRule?.domain?.joinToString(", ").orEmpty()) }
    var ips by remember(initialRule) { mutableStateOf(initialRule?.ip?.joinToString(", ").orEmpty()) }
    var port by remember(initialRule) { mutableStateOf(initialRule?.port.orEmpty()) }

    SharedModalBottomSheet(
        onDismissRequest = onDismiss,
        title = title,
        footer = {
            if (onDelete != null) {
                val danger = MaterialTheme.colorScheme.danger
                OutlinedButton(
                    onClick = onDelete,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = danger.content),
                    border = BorderStroke(1.dp, danger.content.copy(alpha = 0.5f)),
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(labels.deleteLabel)
                }
            }
            Button(
                onClick = {
                    val domainList = domains.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    val ipList = ips.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    val base = initialRule ?: Rule(type = "field")
                    onConfirm(
                        base.copy(
                            outboundTag = outboundTag.trim().ifEmpty { "proxy" },
                            domain = domainList.ifEmpty { null },
                            ip = ipList.ifEmpty { null },
                            port = port.trim().ifEmpty { null },
                            ruleTag = ruleTag.trim().ifBlank { null },
                        ),
                    )
                },
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(confirmLabel)
            }
        },
    ) {
        OutlinedTextField(
            value = ruleTag,
            onValueChange = { ruleTag = it },
            label = { Text(labels.ruleNameLabel) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Label, contentDescription = null) },
        )

        OutlinedTextField(
            value = outboundTag,
            onValueChange = { outboundTag = it },
            label = { Text(labels.outboundTagLabel) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        OutlinedTextField(
            value = domains,
            onValueChange = { domains = it },
            label = { Text(labels.domainsLabel) },
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = ips,
            onValueChange = { ips = it },
            label = { Text(labels.ipsLabel) },
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = port,
            onValueChange = { port = it },
            label = { Text(labels.portLabel) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
    }
}

@Composable
private fun SharedDomainStrategySelector(
    labels: RouteSettingsUiLabels,
    currentStrategy: DomainStrategy,
    onStrategySelected: (DomainStrategy) -> Unit,
) {
    val strategies =
        listOf(
            labels.domainStrategyAsIsLabel to DomainStrategy.ASIS,
            labels.domainStrategyIpIfNonMatchLabel to DomainStrategy.IP_IF_NON_MATCH,
            labels.domainStrategyIpOnDemandLabel to DomainStrategy.IP_ON_DEMAND,
        )
    Box(modifier = Modifier.padding(16.dp)) {
        SharedOptionPickerField(
            valueLabel = strategies.find { it.second == currentStrategy }?.first ?: labels.unknownLabel,
            label = labels.strategyFieldLabel,
            options = strategies,
            onSelected = onStrategySelected,
        )
    }
}

@Composable
private fun SharedRoutingModeSelector(
    labels: RouteSettingsUiLabels,
    currentMode: RoutingMode,
    onModeSelected: (RoutingMode) -> Unit,
) {
    val modes =
        listOf(
            labels.routingModeGlobalLabel to RoutingMode.GLOBAL,
            labels.routingModeRouteLabel to RoutingMode.ROUTE,
        )
    Box(modifier = Modifier.padding(16.dp)) {
        SharedOptionPickerField(
            valueLabel = modes.find { it.second == currentMode }?.first ?: labels.unknownLabel,
            label = labels.routingModeSectionTitle,
            options = modes,
            onSelected = onModeSelected,
        )
    }
}
