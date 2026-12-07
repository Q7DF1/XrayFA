package com.android.xrayfa.shared.ui.chrome

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.android.xrayfa.shared.ui.transitions.XrayMotion
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private val TabDividerThickness = 0.75.dp
private val TabIndicatorHeight = 3.dp
private val TabIndicatorShape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)
private val TabMinHeight = 48.dp

private data class TabBounds(
    val leftPx: Float,
    val widthPx: Float,
)

@Composable
fun <T> SharedUnderlineTabBar(
    items: List<T>,
    selectedKey: Any?,
    itemKey: (T) -> Any,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    itemEnabled: (T) -> Boolean = { true },
    trailingContent: @Composable (() -> Unit)? = null,
) {
    val scroll = rememberScrollState()
    val tabBounds = remember { mutableStateMapOf<Any, TabBounds>() }
    val targetBounds = selectedKey?.let { tabBounds[it] }
    val indicatorLeftPx = remember { Animatable(0f) }
    val indicatorWidthPx = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(items) {
        val validKeys = items.mapTo(mutableSetOf(), itemKey)
        tabBounds.keys.retainAll(validKeys)
    }

    LaunchedEffect(targetBounds) {
        if (targetBounds == null) return@LaunchedEffect
        if (!initialized) {
            indicatorLeftPx.snapTo(targetBounds.leftPx)
            indicatorWidthPx.snapTo(targetBounds.widthPx)
            initialized = true
        } else {
            coroutineScope {
                launch { indicatorLeftPx.animateTo(targetBounds.leftPx, XrayMotion.SpatialFloat) }
                launch { indicatorWidthPx.animateTo(targetBounds.widthPx, XrayMotion.SpatialFloat) }
            }
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        // Fine bottom hairline divider; the thicker active indicator sits flush on this baseline
        // and protrudes slightly upward as it slides across tabs.
        Box(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(TabDividerThickness)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .clipToBounds(),
            ) {
                Box(modifier = Modifier.horizontalScroll(scroll)) {
                    Row(
                        modifier =
                            Modifier
                                .padding(bottom = TabIndicatorHeight)
                                .heightIn(min = TabMinHeight),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Spacer(modifier = Modifier.width(8.dp))
                        items.forEach { item ->
                            val itemId = itemKey(item)
                            key(itemId) {
                                val selected = itemId == selectedKey
                                val enabled = itemEnabled(item)
                                Box(
                                    modifier =
                                        Modifier
                                            .onPlaced { coordinates ->
                                                tabBounds[itemId] =
                                                    TabBounds(
                                                        leftPx = coordinates.positionInParent().x,
                                                        widthPx = coordinates.size.width.toFloat(),
                                                    )
                                            }
                                            .clickable(
                                                enabled = enabled,
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                            ) { onSelect(item) }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label(item),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color =
                                            when {
                                                selected -> MaterialTheme.colorScheme.primary
                                                enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                            },
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    if (initialized && targetBounds != null) {
                        Box(
                            modifier =
                                Modifier
                                    .align(AbsoluteAlignment.BottomLeft)
                                    .absoluteOffset { IntOffset(indicatorLeftPx.value.roundToInt(), 0) }
                                    .height(TabIndicatorHeight)
                                    .layout { measurable, constraints ->
                                        val width = indicatorWidthPx.value.roundToInt().coerceAtLeast(0)
                                        val placeable =
                                            measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                                        layout(width, placeable.height) { placeable.place(0, 0) }
                                    }
                                    .background(MaterialTheme.colorScheme.primary, TabIndicatorShape),
                        )
                    }
                }
            }
            if (trailingContent != null) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.CenterVertically)
                            .padding(bottom = TabIndicatorHeight),
                ) {
                    trailingContent()
                }
            }
        }
    }
}
