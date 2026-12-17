package com.android.xrayfa.shared.ui.nav

import kotlin.math.abs
import kotlin.math.roundToInt

fun snapTabIndex(value: Float, tabsCount: Int): Int {
    val last = (tabsCount - 1).coerceAtLeast(0)
    return value.roundToInt().coerceIn(0, last)
}

/** Smooth 0..[peak] optical lens progress that peaks midway between adjacent tabs. */
fun swipeLensProgress(pagerProgress: Float, peak: Float = 0.65f): Float {
    val clamped = pagerProgress.coerceAtLeast(0f)
    val fraction = clamped - clamped.toInt()
    return (1f - abs(2f * fraction - 1f)).coerceIn(0f, 1f) * peak
}
