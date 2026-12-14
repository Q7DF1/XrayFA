package com.android.xrayfa.shared.navigation

import com.android.xrayfa.common.utils.Logger
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.model.SubscriptionMeta
import com.android.xrayfa.repository.DuplicateSubscriptionMarkException
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.repository.SubscriptionRepository
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DefaultSubscriptionComponentTest {

    @Test
    fun failedAdd_doesNotMarkNameDuplicate_andRetryWithFixedUrlSucceeds() = runBlocking {
        val repo = FetchFirstFakeSubscriptionRepository()
        val lifecycle = LifecycleRegistry().apply { resume() }
        val component = DefaultSubscriptionComponent(
            componentContext = DefaultComponentContext(lifecycle),
            subscriptionRepository = repo,
            nodeRepository = EmptyNodeRepository(),
            logger = object : Logger {
                override fun i(tag: String, message: String) = Unit
                override fun e(tag: String, message: String, throwable: Throwable?) = Unit
            },
            mainContext = Dispatchers.Unconfined,
        )

        component.openAddSheet()

        // 1. Submit with wrong URL -> fails without touching storage.
        var appliedResult: Pair<Int, Int>? = null
        component.addOrUpdateSubscription(
            Subscription(id = 0, mark = "DemoSub", url = "https://example.com/wrong"),
        ) { id, stripped ->
            appliedResult = id to stripped
        }
        waitUntil { !component.state.value.requesting && component.state.value.subscribeError }

        assertEquals(null, appliedResult)
        assertTrue(component.state.value.subscribeError)
        assertTrue(repo.subscriptions.value.isEmpty())
        assertFalse(component.isMarkDuplicate("DemoSub", excludeSubscriptionId = 0))

        // 2. Retry with fixed URL and the exact same nickname -> succeeds cleanly.
        component.addOrUpdateSubscription(
            Subscription(id = 0, mark = "DemoSub", url = "https://example.com/good"),
        ) { id, stripped ->
            appliedResult = id to stripped
        }
        waitUntil { appliedResult != null }

        assertEquals(1 to 2, appliedResult)
        assertEquals(1, repo.subscriptions.value.size)
        assertEquals("DemoSub", repo.subscriptions.value.single().mark)
        assertEquals(null, component.state.value.sheetSubscription)
    }

    @Test
    fun closeSheet_cancelsInFlightAddRequest() = runBlocking {
        val repo = FetchFirstFakeSubscriptionRepository(suspendForever = true)
        val lifecycle = LifecycleRegistry().apply { resume() }
        val component = DefaultSubscriptionComponent(
            componentContext = DefaultComponentContext(lifecycle),
            subscriptionRepository = repo,
            nodeRepository = EmptyNodeRepository(),
            logger = object : Logger {
                override fun i(tag: String, message: String) = Unit
                override fun e(tag: String, message: String, throwable: Throwable?) = Unit
            },
            mainContext = Dispatchers.Unconfined,
        )

        component.openAddSheet()
        var applied = false
        component.addOrUpdateSubscription(
            Subscription(id = 0, mark = "SlowSub", url = "https://example.com/slow"),
        ) { _, _ -> applied = true }
        assertTrue(component.state.value.requesting)

        component.closeSheet()

        assertFalse(component.state.value.requesting)
        assertEquals(null, component.state.value.sheetSubscription)
        assertFalse(applied)
        assertTrue(repo.subscriptions.value.isEmpty())
    }

    private suspend fun waitUntil(predicate: () -> Boolean) {
        repeat(100) {
            if (predicate()) return
            kotlinx.coroutines.delay(10)
        }
        throw AssertionError("Timed out waiting for condition")
    }

    private class FetchFirstFakeSubscriptionRepository(
        private val suspendForever: Boolean = false,
    ) : SubscriptionRepository {
        val subscriptions = MutableStateFlow<List<Subscription>>(emptyList())
        private var nextId = 1

        override val allSubscriptions: Flow<List<Subscription>> = subscriptions
        override suspend fun addSubscription(subscription: Subscription): Long {
            val id = nextId++
            subscriptions.value = subscriptions.value + subscription.copy(id = id)
            return id.toLong()
        }
        override suspend fun deleteSubscription(subscription: Subscription) {
            subscriptions.value = subscriptions.value.filterNot { it.id == subscription.id }
        }
        override suspend fun updateSubscription(subscription: Subscription) {
            subscriptions.value = subscriptions.value.map { if (it.id == subscription.id) subscription else it }
        }
        override fun getSubscriptionById(id: Int): Flow<Subscription?> =
            subscriptions.map { list -> list.find { it.id == id } }
        override suspend fun fetchAndSaveNodes(
            url: String,
            subscriptionId: Int,
            extraHeaders: Map<String, String>,
        ): SubscriptionMeta = error("Unexpected direct fetchAndSaveNodes call")

        override suspend fun createSubscriptionWithNodes(
            subscription: Subscription,
            extraHeaders: Map<String, String>,
        ): Pair<Int, SubscriptionMeta> {
            if (suspendForever) {
                kotlinx.coroutines.awaitCancellation()
            }
            if (subscription.url.contains("wrong")) {
                throw IllegalStateException("HTTP 404")
            }
            if (subscriptions.value.any { it.mark.trim() == subscription.mark.trim() }) {
                throw DuplicateSubscriptionMarkException()
            }
            val id = addSubscription(subscription).toInt()
            return id to SubscriptionMeta(
                userInfo = null,
                profileTitle = null,
                profileWebPageUrl = null,
                supportUrl = null,
                announce = null,
                profileUpdateIntervalHours = null,
                routing = null,
                routingEnable = null,
                servedBy = null,
                strippedAllowInsecureCount = 2,
            )
        }
    }

    private class EmptyNodeRepository : NodeRepository {
        override val allNodes = flowOf(emptyList<Node>())
        override val favorites = flowOf(emptyList<Node>())
        override suspend fun addNode(vararg nodes: Node) = Unit
        override suspend fun deleteLink(link: Node) = Unit
        override fun loadLinksById(id: Int) = flowOf<Node?>(null)
        override suspend fun clearSelection() = Unit
        override fun querySelectedNode() = flowOf<Node?>(null)
        override fun queryPreNode() = flowOf<Node?>(null)
        override fun queryNextNode() = flowOf<Node?>(null)
        override suspend fun updateNode(id: Int, url: String, port: Int, remark: String?, address: String?, countryISO: String?) = Unit
        override suspend fun updateSelectById(id: Int, selected: Boolean) = Unit
        override suspend fun updateFavoriteById(id: Int, favorite: Boolean) = Unit
        override suspend fun deleteLinkById(id: Int) = Unit
        override suspend fun deleteLinkBySubscriptionId(subscriptionId: Int) = Unit
        override suspend fun deleteAllNodes() = Unit
    }
}
