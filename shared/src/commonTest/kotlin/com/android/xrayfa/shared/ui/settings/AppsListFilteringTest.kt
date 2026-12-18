package com.android.xrayfa.shared.ui.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class AppsListFilteringTest {
    private val sample = listOf(
        SharedAppListItem("com.example.zeta", "Zeta", selected = false, isSystemApp = false),
        SharedAppListItem("com.example.alpha", "Alpha", selected = true, isSystemApp = false),
        SharedAppListItem("com.android.sys.hidden", "Download Provider", selected = false, isSystemApp = true),
        SharedAppListItem("com.android.sys.picked", "Carrier Services", selected = true, isSystemApp = true),
        SharedAppListItem("com.example.beta", "Beta", selected = false, isSystemApp = false),
    )

    @Test
    fun hidesUnselectedSystemAppsByDefault_butKeepsSelectedSystemAppsVisible() {
        val result = filterAndSortApps(
            apps = sample,
            pinnedPackages = emptySet(),
            searchQuery = "",
            showSystemApps = false,
            onlySelected = false,
        )
        assertEquals(
            listOf("com.example.alpha", "com.example.beta", "com.android.sys.picked", "com.example.zeta"),
            result.map { it.packageName },
        )
    }

    @Test
    fun showSystemApps_revealsUnselectedSystemApps() {
        val result = filterAndSortApps(
            apps = sample,
            pinnedPackages = emptySet(),
            searchQuery = "",
            showSystemApps = true,
            onlySelected = false,
        )
        assertEquals(5, result.size)
        assertEquals("com.android.sys.hidden", result[3].packageName)
    }

    @Test
    fun onlySelected_returnsOnlySelectedIncludingSystemApps() {
        val result = filterAndSortApps(
            apps = sample,
            pinnedPackages = emptySet(),
            searchQuery = "",
            showSystemApps = false,
            onlySelected = true,
        )
        assertEquals(
            listOf("com.example.alpha", "com.android.sys.picked"),
            result.map { it.packageName },
        )
    }

    @Test
    fun pinnedPackages_sortsSessionPinnedFirstWithoutMovingNewlySelectedItems() {
        val withNewSelection = sample.map {
            if (it.packageName == "com.example.zeta") it.copy(selected = true) else it
        }
        val result = filterAndSortApps(
            apps = withNewSelection,
            pinnedPackages = setOf("com.android.sys.picked"),
            searchQuery = "",
            showSystemApps = false,
            onlySelected = false,
        )
        // Only session-pinned app is at index 0; newly checked Zeta stays in alphabetical order.
        assertEquals(
            listOf("com.android.sys.picked", "com.example.alpha", "com.example.beta", "com.example.zeta"),
            result.map { it.packageName },
        )
    }

    @Test
    fun searchQuery_matchesAllAppsIncludingHiddenSystemAppsByNameOrPackage() {
        val byName = filterAndSortApps(
            apps = sample,
            pinnedPackages = emptySet(),
            searchQuery = "  download ",
            showSystemApps = false,
            onlySelected = false,
        )
        assertEquals(listOf("com.android.sys.hidden"), byName.map { it.packageName })

        val byPkg = filterAndSortApps(
            apps = sample,
            pinnedPackages = emptySet(),
            searchQuery = "sys.",
            showSystemApps = false,
            onlySelected = false,
        )
        assertEquals(
            listOf("com.android.sys.picked", "com.android.sys.hidden"),
            byPkg.map { it.packageName },
        )
    }
}
