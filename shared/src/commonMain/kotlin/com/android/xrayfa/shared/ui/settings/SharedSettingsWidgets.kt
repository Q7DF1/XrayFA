package com.android.xrayfa.shared.ui.settings

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.xrayfa.shared.ui.theme.AppRadius
import com.android.xrayfa.shared.ui.widgets.SharedGlassToggle

@Composable
fun SharedSettingsGroup(
    groupName: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
    ) {
        Text(
            text = groupName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        ElevatedCard(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            shape = RoundedCornerShape(24.dp),
            colors =
                CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ),
            elevation =
                CardDefaults.elevatedCardElevation(
                    defaultElevation = 1.dp,
                    pressedElevation = 1.dp,
                ),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                content()
            }
        }
    }
}

@Composable
fun SharedSettingsSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        leadingContent =
            icon?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
        trailingContent = {
            SharedGlassToggle(
                contentDescription = title,
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.alpha(if (enabled) 1f else 0.38f)
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
    )
}

@Composable
fun <T> SharedSettingsSelectRow(
    title: String,
    description: String,
    selectedLabel: String,
    options: Map<T, String>,
    onSelected: (T) -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onSelectedAt: ((T, Offset) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val menuExpanded = expanded && enabled
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        leadingContent =
            icon?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
        trailingContent = {
            Box {
                TextButton(
                    onClick = { if (enabled) expanded = !expanded },
                    enabled = enabled,
                    modifier = Modifier.clip(RoundedCornerShape(32.dp)),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = selectedLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector =
                                if (menuExpanded) {
                                    Icons.Default.KeyboardArrowUp
                                } else {
                                    Icons.Default.KeyboardArrowDown
                                },
                            contentDescription = null,
                        )
                    }
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { expanded = false },
                    shape = AppRadius.shapeMedium,
                ) {
                    options.forEach { (code, label) ->
                        var itemCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
                        var pressOnScreen by remember { mutableStateOf<Offset?>(null) }
                        DropdownMenuItem(
                            modifier = Modifier.onGloballyPositioned {
                                itemCoordinates = it
                            }.pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    pressOnScreen = itemCoordinates
                                        ?.takeIf { it.isAttached }
                                        ?.localToScreen(down.position)
                                }
                            },
                            text = { Text(label) },
                            onClick = {
                                val origin = pressOnScreen ?: itemCoordinates
                                    ?.takeIf { it.isAttached }
                                    ?.let { it.localToScreen(Offset(it.size.width / 2f, it.size.height / 2f)) }
                                pressOnScreen = null
                                expanded = false
                                if (onSelectedAt != null && origin != null && origin.x.isFinite() && origin.y.isFinite()) {
                                    onSelectedAt(code, origin)
                                } else {
                                    onSelected(code)
                                }
                            },
                        )
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.38f)
            .clickable(enabled = enabled) { expanded = !expanded },
    )
}

@Composable
fun SharedSettingsDownloadRow(
    title: String,
    description: String,
    installed: Boolean,
    downloading: Boolean,
    progress: Float,
    downloadEnabled: Boolean,
    downloadDisabledHint: String,
    onDownloadClick: () -> Unit,
    icon: ImageVector? = null,
    onCancelClick: (() -> Unit)? = null,
    cancelLabel: String = "",
) {
    val canCancel = downloading && onCancelClick != null
    val infiniteTransition = rememberInfiniteTransition(label = "geoLiteDownload")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (downloading) 360f else 0f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
            ),
        label = "geoLiteDownloadAngle",
    )
    val contentColor =
        if (installed) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        }
    val supportingColor =
        if (installed) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
        }
    ListItem(
        headlineContent = { Text(text = title, color = contentColor) },
        supportingContent = {
            Column {
                Text(text = description, color = supportingColor)
                if (downloading) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (!downloadEnabled && !downloading) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = downloadDisabledHint,
                            color = MaterialTheme.colorScheme.tertiary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        },
        leadingContent =
            icon?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = null,
                        tint =
                            if (installed) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
                            },
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
        trailingContent = {
            IconButton(
                onClick = { if (canCancel) onCancelClick.invoke() else onDownloadClick() },
                enabled = canCancel || downloadEnabled,
            ) {
                Icon(
                    imageVector = when {
                        canCancel -> Icons.Filled.Close
                        downloading -> Icons.Filled.Refresh
                        else -> Icons.Outlined.Download
                    },
                    contentDescription = if (canCancel) cancelLabel else title,
                    modifier =
                        Modifier
                            .size(24.dp)
                            .rotate(if (canCancel) 0f else angle),
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
