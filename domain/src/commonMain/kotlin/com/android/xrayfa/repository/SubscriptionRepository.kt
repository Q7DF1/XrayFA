package com.android.xrayfa.repository

import com.android.xrayfa.model.Subscription
import com.android.xrayfa.model.SubscriptionMeta
import kotlinx.coroutines.flow.Flow

class DuplicateSubscriptionMarkException : IllegalStateException("Duplicate subscription mark")

interface SubscriptionRepository {
    val allSubscriptions: Flow<List<Subscription>>

    suspend fun addSubscription(subscription: Subscription): Long
    suspend fun deleteSubscription(subscription: Subscription)
    suspend fun updateSubscription(subscription: Subscription)
    fun getSubscriptionById(id: Int): Flow<Subscription?>
    suspend fun fetchAndSaveNodes(
        url: String,
        subscriptionId: Int,
        extraHeaders: Map<String, String> = emptyMap(),
    ): SubscriptionMeta

    /**
     * Fetches and parses [subscription]'s nodes before inserting into storage so a
     * failed fetch/parse or duplicate mark never leaves a dirty subscription row behind.
     * Throws [DuplicateSubscriptionMarkException] if the resolved mark collides with an
     * existing subscription.
     */
    suspend fun createSubscriptionWithNodes(
        subscription: Subscription,
        extraHeaders: Map<String, String> = emptyMap(),
    ): Pair<Int, SubscriptionMeta>
}
