package com.android.xrayfa.shared.ui.nav

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.launch

/**
 * Follows the app theme (AppShell/XrayTheme resolve Settings `darkMode` into MaterialTheme),
 * not the raw system dark-mode flag.
 */
@Composable
internal fun isLiquidNavLightTheme(): Boolean =
    MaterialTheme.colorScheme.surface.luminance() > 0.5f

internal fun liquidNavContainerColor(isLightTheme: Boolean): Color =
    if (isLightTheme) Color(0xFFFAFAFA).copy(0.45f)
    else Color(0xFF121212).copy(0.45f)

/**
 * Adapted from Backdrop 2.0.1 catalog `LiquidBottomTabs`.
 */
@Composable
internal fun LiquidNavBar(
    selectedIndex: Int,
    onIndexSettled: (Int) -> Unit,
    tabsCount: Int,
    backdrop: Backdrop,
    pagerProgress: Float? = null,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val isLightTheme = isLiquidNavLightTheme()
    val accentColor = MaterialTheme.colorScheme.primary
    val containerColor = liquidNavContainerColor(isLightTheme)

    val tabsBackdrop = rememberLayerBackdrop()
    val currentOnIndexSettled by rememberUpdatedState(onIndexSettled)

    BoxWithConstraints(
        modifier,
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val tabWidth = with(density) {
            (constraints.maxWidth.toFloat() - 8f.dp.toPx()) / tabsCount
        }

        val maxWidthPx by rememberUpdatedState(constraints.maxWidth)
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val currentTabWidth by rememberUpdatedState(tabWidth)
        val currentIsLtr by rememberUpdatedState(isLtr)

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / maxWidthPx).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val animationScope = rememberCoroutineScope()
        lateinit var dampedDragAnimation: DampedDragAnimation
        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        if (currentIsLtr) (dampedDragAnimation.value + 0.5f) * currentTabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 0.5f) * currentTabWidth + panelOffset,
                        size.height / 2f,
                    )
                },
            )
        }

        dampedDragAnimation = remember(animationScope, tabsCount) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedIndex.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = { startPos ->
                    interactiveHighlight.start(startPos)
                },
                onDragStopped = {
                    interactiveHighlight.stop()
                    val targetIndex = snapTabIndex(settledTargetValue, tabsCount)
                    settleToValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(
                            0f,
                            spring(1f, 300f, 0.5f),
                        )
                    }
                    currentOnIndexSettled(targetIndex)
                },
                onDrag = { _, dragAmount ->
                    interactiveHighlight.moveBy(dragAmount)
                    updateValue(
                        (settledTargetValue + dragAmount.x / currentTabWidth * if (currentIsLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat()),
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                },
                onTap = {
                    currentOnIndexSettled(snapTabIndex(settledTargetValue, tabsCount))
                },
            )
        }

        // Sync 1:1 with live page swipe progress when user is not dragging the nav slider directly.
        LaunchedEffect(dampedDragAnimation, pagerProgress) {
            if (pagerProgress != null && !dampedDragAnimation.isDragging) {
                dampedDragAnimation.snapToValue(pagerProgress)
            }
        }
        LaunchedEffect(dampedDragAnimation, selectedIndex, pagerProgress == null) {
            if (pagerProgress == null && !dampedDragAnimation.isDragging &&
                dampedDragAnimation.settledTargetValue != selectedIndex.toFloat()
            ) {
                dampedDragAnimation.animateToValue(selectedIndex.toFloat())
            }
        }

        val swipeLens =
            if (pagerProgress != null && !dampedDragAnimation.isDragging) {
                swipeLensProgress(pagerProgress)
            } else {
                0f
            }
        val effectiveProgress = maxOf(dampedDragAnimation.pressProgress, swipeLens)

        Row(
            Modifier
                .graphicsLayer {
                    translationX = panelOffset
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur(8f.dp.toPx())
                        lens(24f.dp.toPx(), 24f.dp.toPx())
                    },
                    layerBlock = {
                        val progress = dampedDragAnimation.pressProgress
                        val scale = lerp(1f, 1f + 16f.dp.toPx() / size.width, progress)
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = { drawRect(containerColor) },
                )
                .then(interactiveHighlight.modifier)
                .height(FloatingNavBarHeight)
                .fillMaxWidth()
                .padding(4f.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )

        CompositionLocalProvider(
            LocalLiquidNavPassive provides true,
            LocalLiquidNavTabScale provides {
                lerp(1f, 1.15f, effectiveProgress)
            },
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer {
                        translationX = panelOffset
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            val progress = effectiveProgress
                            vibrancy()
                            blur(8f.dp.toPx())
                            if (progress > 0f) {
                                lens(
                                    24f.dp.toPx() * progress,
                                    24f.dp.toPx() * progress,
                                )
                            }
                        },
                        highlight = {
                            Highlight.Default.copy(alpha = effectiveProgress)
                        },
                        onDrawSurface = { drawRect(containerColor) },
                    )
                    .then(interactiveHighlight.modifier)
                    .height(FloatingNavBarHeight - 8.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4f.dp)
                    .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }

        Box(
            Modifier
                .padding(horizontal = 4f.dp)
                .graphicsLayer {
                    translationX =
                        if (isLtr) dampedDragAnimation.value * tabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 1f) * tabWidth + panelOffset
                }
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { Capsule() },
                    effects = {
                        val progress = effectiveProgress
                        if (progress > 0f) {
                            lens(
                                10f.dp.toPx() * progress,
                                14f.dp.toPx() * progress,
                                chromaticAberration = true,
                            )
                        }
                    },
                    highlight = {
                        Highlight.Default.copy(alpha = effectiveProgress)
                    },
                    shadow = {
                        Shadow(alpha = effectiveProgress)
                    },
                    innerShadow = {
                        InnerShadow(
                            radius = 8f.dp * effectiveProgress,
                            alpha = effectiveProgress,
                        )
                    },
                    layerBlock = {
                        val swipeScale = lerp(1f, 1.08f, swipeLens)
                        scaleX = maxOf(dampedDragAnimation.scaleX, swipeScale)
                        scaleY = maxOf(dampedDragAnimation.scaleY, swipeScale)
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = effectiveProgress
                        drawRect(
                            if (isLightTheme) Color.Black.copy(0.08f)
                            else Color.White.copy(0.11f),
                            alpha = 1f - progress,
                        )
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    },
                )
                .height(FloatingNavBarHeight - 8.dp)
                .fillMaxWidth(1f / tabsCount),
        )
    }
}
