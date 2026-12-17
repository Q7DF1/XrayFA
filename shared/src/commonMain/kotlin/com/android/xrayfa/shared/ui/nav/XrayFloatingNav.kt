package com.android.xrayfa.shared.ui.nav

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.xrayfa.shared.navigation.RootTab
import com.android.xrayfa.shared.ui.transitions.XrayMotion

/** Match the native iOS floating capsule while exceeding the 48dp touch target. */
val FloatingNavBarHeight = 62.dp
val FloatingNavBottomMargin = 8.dp
/** Extra space so the last Config row can rest above the pill. */
val FloatingNavExtraContentPadding = 24.dp
private val BottomFadeExtra = 36.dp

@Composable
fun rememberFloatingNavClearance(extraAboveBar: Dp = FloatingNavExtraContentPadding): Dp {
    val systemBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return systemBottom + FloatingNavBarHeight + FloatingNavBottomMargin + extraAboveBar
}

@Composable
fun FloatingNavBottomFade(modifier: Modifier = Modifier) {
    if (!floatingNavNeedsBottomFade()) return
    val fadeHeight = rememberFloatingNavClearance(extraAboveBar = BottomFadeExtra)
    val background = MaterialTheme.colorScheme.background
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(fadeHeight)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.4f to background.copy(alpha = 0.55f),
                        0.72f to background.copy(alpha = 0.88f),
                        1f to background,
                    ),
                ),
    )
}

data class FloatingNavItem(
    val id: String,
    val icon: ImageVector,
    val label: String,
)

fun RootTab.toFloatingNavItem(): FloatingNavItem =
    when (this) {
        RootTab.Config -> FloatingNavItem(id = name, icon = Icons.Default.Tune, label = "Config")
        RootTab.Home -> FloatingNavItem(id = name, icon = Icons.Default.Language, label = "Home")
    }

/** Floating pill bottom nav shared by Android and iOS. */
@Composable
fun XrayFloatingNav(
    items: List<FloatingNavItem>,
    selectedId: String,
    onItemSelected: (FloatingNavItem) -> Unit,
    modifier: Modifier = Modifier,
    pagerProgress: Float? = null,
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    unselectedColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trailingContent: @Composable (() -> Unit)? = null,
    onTrailingClick: (() -> Unit)? = null,
    trailingContentDescription: String = "",
    trailingNativeSystemImage: String? = null,
) {
    val itemCount = items.size.coerceAtLeast(1)
    val selectedIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
    ) {
        // Share UIKit's compact item geometry across platforms: two 90dp
        // items plus the capsule's 4dp padding on each side = 188dp.
        val preferredBarWidth = 90.dp * itemCount + 8.dp
        val barWidth =
            if (constraints.maxWidth <= 0 || constraints.maxWidth == Constraints.Infinity) {
                preferredBarWidth
            } else {
                val actionWidth = if (trailingContent != null) FloatingNavBarHeight + 12.dp else 0.dp
                preferredBarWidth.coerceAtMost((maxWidth - actionWidth).coerceAtLeast(0.dp))
            }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FloatingNavChrome(
                selectedIndex = selectedIndex,
                onIndexSettled = { index ->
                    items.getOrNull(index)?.let(onItemSelected)
                },
                tabsCount = itemCount,
                nativeItems = items,
                pagerProgress = pagerProgress,
                modifier = Modifier.width(barWidth).height(FloatingNavBarHeight),
            ) {
                val passive = LocalLiquidNavPassive.current
                val tabScale = LocalLiquidNavTabScale.current
                Row(
                    modifier =
                        if (passive) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier.fillMaxSize().selectableGroup()
                        },
                ) {
                    items.forEachIndexed { index, item ->
                        val selected = index == selectedIndex
                        val iconScale by
                            animateFloatAsState(
                                targetValue = if (selected) 1.06f else 1f,
                                animationSpec = XrayMotion.SpatialFloat,
                                label = "floatingNavIconScale",
                            )
                        val contentColor by
                            animateColorAsState(
                                targetValue = if (selected) selectedColor else unselectedColor,
                                animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
                                label = "floatingNavContentColor",
                            )

                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .then(
                                        if (passive) {
                                            Modifier
                                        } else {
                                            Modifier.selectable(
                                                selected = selected,
                                                role = Role.Tab,
                                                indication = null,
                                                interactionSource = remember { MutableInteractionSource() },
                                                onClick = { onItemSelected(item) },
                                            )
                                        },
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                                modifier =
                                    Modifier
                                        .padding(horizontal = 4.dp)
                                        .graphicsLayer {
                                            val lensScale = tabScale()
                                            scaleX = lensScale
                                            scaleY = lensScale
                                        },
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier =
                                        Modifier
                                            .size(22.dp)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            },
                                )
                                Text(
                                    text = item.label,
                                    color = contentColor,
                                    fontSize = 11.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            if (trailingContent != null) {
                Box(modifier = Modifier.width(12.dp).height(FloatingNavBarHeight))
                FloatingNavSearchChrome(
                    nativeSystemImage = trailingNativeSystemImage,
                    nativeContentDescription = trailingContentDescription,
                    onClick = { onTrailingClick?.invoke() },
                    modifier = Modifier.size(FloatingNavBarHeight),
                ) {
                    trailingContent()
                }
            }
        }
    }
}
