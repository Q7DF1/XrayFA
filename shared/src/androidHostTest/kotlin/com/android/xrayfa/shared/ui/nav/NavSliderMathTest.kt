package com.android.xrayfa.shared.ui.nav

import kotlin.test.Test
import kotlin.test.assertEquals

class NavSliderMathTest {
    @Test
    fun snapsToNearestTab() {
        assertEquals(0, snapTabIndex(0.4f, 2))
        assertEquals(1, snapTabIndex(0.5f, 2))
        assertEquals(1, snapTabIndex(1.4f, 2))
    }

    @Test
    fun clampsToRange() {
        assertEquals(0, snapTabIndex(-1f, 2))
        assertEquals(1, snapTabIndex(3f, 2))
    }

    @Test
    fun swipeLensProgressPeaksMidwayAndSettlesAtTabs() {
        assertEquals(0f, swipeLensProgress(0f), 1e-4f)
        assertEquals(0f, swipeLensProgress(1f), 1e-4f)
        assertEquals(0.65f, swipeLensProgress(0.5f), 1e-4f)
        assertEquals(0.325f, swipeLensProgress(0.25f), 1e-4f)
        assertEquals(0.325f, swipeLensProgress(0.75f), 1e-4f)
        assertEquals(0f, swipeLensProgress(-0.2f), 1e-4f)
    }
}
