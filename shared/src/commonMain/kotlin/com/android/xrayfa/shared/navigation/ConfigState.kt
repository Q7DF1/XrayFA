package com.android.xrayfa.shared.navigation

import com.android.xrayfa.model.Node
import com.android.xrayfa.model.Subscription

data class ConfigFilterOption(
    val id: Int,
    val label: String,
)

enum class LinkImportErrorKind {
    MismatchedSubscription,
    UnsupportedScheme,
    InvalidLink,
}

/** Config tab presentation state owned by [ConfigComponent]. */
data class ConfigState(
    val nodes: List<Node> = emptyList(),
    val subscriptions: List<Subscription> = emptyList(),
    val selectedNodeSubscriptionId: Int = 0,
    val filters: List<ConfigFilterOption> = emptyList(),
    val selectedFilterId: Int = ConfigFilterIds.SUB_ALL,
    val deleteTarget: Node? = null,
    val nodeDelayMap: Map<Int, Long> = emptyMap(),
    val testingAll: Boolean = false,
    val sortByDelay: Boolean = false,
    val searchQuery: String = "",
    val pendingDeleteAll: Boolean = false,
    val configError: String? = null,
    val linkImportErrorKind: LinkImportErrorKind? = null,
    val allowInsecureStrippedCount: Int = 0,
)
