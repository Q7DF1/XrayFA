package com.android.xrayfa.shared.subscription

import com.android.xrayfa.common.utils.Logger
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.model.SubscriptionMeta
import com.android.xrayfa.network.SubscriptionFetchException
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.repository.SubscriptionFailure
import com.android.xrayfa.repository.SubscriptionRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubscriptionSyncManagerTest {

    private val noopLogger = object : Logger {
        override fun i(tag: String, message: String) = Unit
        override fun e(tag: String, message: String, throwable: Throwable?) = Unit
    }

    @Test
    fun refresh_coalescesDuplicateCallsWhileInFlight() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val repo = ScriptedSubscriptionRepository { _, _ ->
            gate.await()
            emptyMeta()
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = SubscriptionSyncManager(repo, EmptyNodes(), noopLogger, scope)
        val sub = Subscription(id = 1, mark = "Alpha", url = "https://alpha.example/sub")

        manager.refresh(sub)
        manager.refresh(sub)
        assertTrue(1 in manager.state.value.refreshingIds)

        gate.complete(Unit)
        waitUntil { 1 !in manager.state.value.refreshingIds }

        assertEquals(1, repo.fetchCalls.size)
        scope.cancel()
    }

    @Test
    fun concurrentRefreshes_preserveErrorInFifoQueueAndIsolatePerCardState() = runBlocking {
        val gateB = CompletableDeferred<Unit>()
        val repo = ScriptedSubscriptionRepository { url, _ ->
            if (url.contains("fail")) {
                throw SubscriptionFailure(
                    SubscriptionFailure.Stage.FETCH,
                    SubscriptionFetchException("HTTP error: 403"),
                )
            }
            gateB.await()
            emptyMeta(strippedAllowInsecureCount = 3)
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = SubscriptionSyncManager(repo, EmptyNodes(), noopLogger, scope)
        val subA = Subscription(id = 1, mark = "SubA", url = "https://a.example/fail")
        val subB = Subscription(id = 2, mark = "SubB", url = "https://b.example/ok")

        manager.refresh(subA)
        manager.refresh(subB)
        waitUntil { 1 !in manager.state.value.refreshingIds }

        assertEquals(SubscriptionSyncError(SubscriptionErrorKind.HTTP, 403), manager.state.value.errorsById[1])
        assertTrue(2 in manager.state.value.refreshingIds)

        gateB.complete(Unit)
        waitUntil { 2 !in manager.state.value.refreshingIds }

        // FIFO queue keeps SubA's error notice first so SubB's success does not swallow it.
        val firstNotice = manager.state.value.latestNotice
        assertNotNull(firstNotice)
        assertEquals(1, firstNotice.subscriptionId)
        assertFalse(firstNotice.isSuccess)
        assertEquals(SubscriptionErrorKind.HTTP, firstNotice.error?.kind)
        assertEquals(403, firstNotice.error?.httpStatus)

        // Stale dismiss ID is ignored; dismissing firstNotice advances to SubB's success notice.
        manager.dismissNotice(9999L)
        assertEquals(firstNotice.id, manager.state.value.latestNotice?.id)

        manager.dismissNotice(firstNotice.id)
        val secondNotice = manager.state.value.latestNotice
        assertNotNull(secondNotice)
        assertEquals(2, secondNotice.subscriptionId)
        assertTrue(secondNotice.isSuccess)

        manager.dismissNotice(secondNotice.id)
        assertNull(manager.state.value.latestNotice)

        // AllowInsecure notice decrement does not drop concurrent arrivals.
        assertEquals(3, manager.state.value.pendingAllowInsecureStrippedCount)
        manager.dismissAllowInsecureNotice(acknowledgedCount = 2)
        assertEquals(1, manager.state.value.pendingAllowInsecureStrippedCount)
        manager.dismissAllowInsecureNotice(acknowledgedCount = 1)
        assertEquals(0, manager.state.value.pendingAllowInsecureStrippedCount)

        scope.cancel()
    }

    @Test
    fun timeout_producesTimeoutErrorInsteadOfSilentCancellation() = runBlocking {
        val repo = ScriptedSubscriptionRepository { _, _ ->
            awaitCancellation()
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val manager = SubscriptionSyncManager(repo, EmptyNodes(), noopLogger, scope, refreshTimeoutMs = 50L)

        manager.refresh(Subscription(id = 7, mark = "SlowSub", url = "https://slow.example/sub"))
        waitUntil { 7 !in manager.state.value.refreshingIds && manager.state.value.errorsById[7] != null }

        assertEquals(SubscriptionErrorKind.TIMEOUT, manager.state.value.errorsById[7]?.kind)
        assertEquals(SubscriptionErrorKind.TIMEOUT, manager.state.value.latestNotice?.error?.kind)
        scope.cancel()
    }

    @Test
    fun sanitizeNoticeLabel_neverExposesUrlPathOrQueryTokens() {
        assertEquals(
            "MySub",
            sanitizeNoticeLabel(Subscription(id = 1, mark = " MySub ", url = "https://host.example/sub?token=secret")),
        )
        assertEquals(
            "host.example:8443",
            sanitizeNoticeLabel(
                Subscription(id = 2, mark = "  ", url = "https://user:pass@host.example:8443/private/path?token=secret#frag"),
            ),
        )
        assertEquals(
            "",
            sanitizeNoticeLabel(Subscription(id = 3, mark = "", url = "not-a-url")),
        )
    }

    @Test
    fun saveSubscription_insertStripsFragmentBeforePersistingAndFetching() = runBlocking {
        val repo = ScriptedSubscriptionRepository { _, _ -> emptyMeta() }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = SubscriptionSyncManager(repo, EmptyNodes(), noopLogger, scope)

        val result = manager.saveSubscription(
            Subscription(id = 0, mark = "Airport", url = "https://sub.example.com/api?token=1#My%20Airport"),
        )

        assertTrue(result is SaveSubscriptionResult.Saved)
        assertEquals("https://sub.example.com/api?token=1", repo.addedSubscriptions.single().url)
        assertEquals(listOf(1 to "https://sub.example.com/api?token=1"), repo.fetchCalls)
        scope.cancel()
    }

    @Test
    fun cancelledScopeAndInvalidId_doNotLeakRefreshingState() = runBlocking {
        val repo = ScriptedSubscriptionRepository { _, _ -> emptyMeta() }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = SubscriptionSyncManager(repo, EmptyNodes(), noopLogger, scope)

        manager.refresh(Subscription(id = 0, mark = "Invalid", url = "https://example.com"))
        assertTrue(manager.state.value.refreshingIds.isEmpty())

        scope.cancel()
        manager.refresh(Subscription(id = 5, mark = "AfterCancel", url = "https://example.com"))
        assertTrue(manager.state.value.refreshingIds.isEmpty())
        assertEquals(SaveSubscriptionResult.Failed, manager.saveSubscription(Subscription(id = 0, mark = "X", url = "https://example.com")))
    }

    private suspend fun waitUntil(predicate: () -> Boolean) {
        repeat(200) {
            if (predicate()) return
            delay(10)
        }
        throw AssertionError("Timed out waiting for condition")
    }

    private fun emptyMeta(strippedAllowInsecureCount: Int = 0) = SubscriptionMeta(
        announce = null,
        profileTitle = null,
        profileUpdateIntervalHours = null,
        profileWebPageUrl = null,
        routing = null,
        routingEnable = null,
        supportUrl = null,
        servedBy = null,
        userInfo = null,
        strippedAllowInsecureCount = strippedAllowInsecureCount,
    )

    private class ScriptedSubscriptionRepository(
        private val onFetch: suspend (url: String, subscriptionId: Int) -> SubscriptionMeta,
    ) : SubscriptionRepository {
        val subscriptions = MutableStateFlow<List<Subscription>>(emptyList())
        val addedSubscriptions = mutableListOf<Subscription>()
        val fetchCalls = mutableListOf<Pair<Int, String>>()

        override val allSubscriptions: Flow<List<Subscription>> = subscriptions
        override suspend fun addSubscription(subscription: Subscription): Long {
            val saved = subscription.copy(id = addedSubscriptions.size + 1)
            addedSubscriptions += saved
            subscriptions.value = subscriptions.value + saved
            return saved.id.toLong()
        }
        override suspend fun deleteSubscription(subscription: Subscription) = Unit
        override suspend fun updateSubscription(subscription: Subscription) = Unit
        override fun getSubscriptionById(id: Int): Flow<Subscription?> =
            subscriptions.map { list -> list.find { it.id == id } }

        override suspend fun fetchAndSaveNodes(
            url: String,
            subscriptionId: Int,
            extraHeaders: Map<String, String>,
        ): SubscriptionMeta {
            fetchCalls += subscriptionId to url
            return onFetch(url, subscriptionId)
        }
    }

    private class EmptyNodes : NodeRepository {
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
