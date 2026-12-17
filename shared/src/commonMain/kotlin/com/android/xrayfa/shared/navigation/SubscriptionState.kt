package com.android.xrayfa.shared.navigation

import com.android.xrayfa.model.Node
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.shared.subscription.SubscriptionErrorKind
import com.android.xrayfa.shared.subscription.SubscriptionSyncError

val EmptySubscription = Subscription(id = 0, mark = "", url = "", preNodeId = -1, nextNodeId = -1)

data class SubscriptionState(
    val subscriptions: List<Subscription> = emptyList(),
    val allNodes: List<Node> = emptyList(),
    val sheetSubscription: Subscription? = null,
    val deleteTarget: Subscription? = null,
    val savingSheet: Boolean = false,
    val sheetErrorKind: SubscriptionErrorKind? = null,
    val refreshingIds: Set<Int> = emptySet(),
    val errorsById: Map<Int, SubscriptionSyncError> = emptyMap(),
)
