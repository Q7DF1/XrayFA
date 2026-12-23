package com.android.xrayfa.shared.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** Scale applied to tab content while the Liquid Glass lens is pressed or sliding. */
internal val LocalLiquidNavTabScale = staticCompositionLocalOf { { 1f } }

/** True inside hidden backdrop sampling passes so duplicated content skips touch/semantics. */
internal val LocalLiquidNavPassive = staticCompositionLocalOf { false }

@Composable
expect fun FloatingNavChrome(
    selectedIndex: Int,
    onIndexSettled: (Int) -> Unit,
    tabsCount: Int,
    nativeItems: List<FloatingNavItem> = emptyList(),
    pagerProgress: Float? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
)

/**
 * Installs the backdrop that [FloatingNavChrome] and [FloatingNavSearchChrome] sample.
 *
 * Wrap both the tab pages (via [FloatingNavBackdropSource]) and the nav in this, so the nav
 * can read the backdrop while the pages record into it. Android only; iOS is a no-op.
 */
@Composable
expect fun ProvideFloatingNavBackdrop(
    content: @Composable () -> Unit,
)

/** Marks [content] as the pixels the floating nav samples. Must be under [ProvideFloatingNavBackdrop]. */
@Composable
expect fun FloatingNavBackdropSource(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
)

@Composable
expect fun FloatingNavSearchChrome(
    onClick: () -> Unit,
    nativeSystemImage: String? = null,
    nativeContentDescription: String = "",
    modifier: Modifier = Modifier,
    showShadow: Boolean = true,
    content: @Composable () -> Unit,
)

/** Native iOS glass needs unpainted page content beneath the floating controls. */
internal expect fun floatingNavNeedsBottomFade(): Boolean
