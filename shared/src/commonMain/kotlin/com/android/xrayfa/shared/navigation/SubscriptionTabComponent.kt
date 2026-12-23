package com.android.xrayfa.shared.navigation

import com.android.xrayfa.model.Subscription
import com.arkivanov.decompose.value.Value

interface SubscriptionComponent {
    val state: Value<SubscriptionState>

    fun openAddSheet()

    fun openEditSheet(subscriptionId: Int)

    fun closeSheet()

    fun showDeleteDialog(subscription: Subscription)

    fun dismissDeleteDialog()

    fun confirmDelete()

    fun addOrUpdateSubscription(subscription: Subscription)

    fun refreshSubscription(subscription: Subscription)

    fun onQrScanResult(rawText: String)

    fun dismissScanError()
}

/** Typealias for tab naming consistency with other Decompose components. */
typealias SubscriptionTabComponent = SubscriptionComponent
