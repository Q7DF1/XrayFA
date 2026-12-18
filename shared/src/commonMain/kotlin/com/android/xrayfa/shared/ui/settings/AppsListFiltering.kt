package com.android.xrayfa.shared.ui.settings

/**
 * Pure filtering and session-pinned sorting for per-app proxy lists.
 *
 * - When [searchQuery] is non-blank, matches across all apps (including system apps) so an
 *   explicit search never silently hides system packages.
 * - When browsing without search and [showSystemApps] is false, unselected system apps are
 *   hidden while already-selected system apps remain visible so users can always uncheck them.
 * - [pinnedPackages] pins the initial selection to the top without jumping rows mid-session.
 */
fun filterAndSortApps(
    apps: List<SharedAppListItem>,
    pinnedPackages: Set<String>,
    searchQuery: String,
    showSystemApps: Boolean,
    onlySelected: Boolean,
): List<SharedAppListItem> {
    val query = searchQuery.trim()
    val isSearching = query.isNotEmpty()
    return apps
        .asSequence()
        .filter { item ->
            if (onlySelected) {
                item.selected
            } else if (!isSearching && !showSystemApps && item.isSystemApp && !item.selected) {
                false
            } else {
                true
            }
        }
        .filter { item ->
            if (!isSearching) {
                true
            } else {
                item.appName.contains(query, ignoreCase = true) ||
                    item.packageName.contains(query, ignoreCase = true)
            }
        }
        .sortedWith(
            compareBy<SharedAppListItem>(
                { if (it.packageName in pinnedPackages) 0 else 1 },
                { it.appName.lowercase() },
                { it.packageName },
            ),
        )
        .toList()
}
