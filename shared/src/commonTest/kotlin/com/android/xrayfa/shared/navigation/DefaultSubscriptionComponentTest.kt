package com.android.xrayfa.shared.navigation

import com.android.xrayfa.common.utils.Logger
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.model.SubscriptionMeta
import com.android.xrayfa.model.SubscriptionUserInfo
import com.android.xrayfa.network.SubscriptionFetchException
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.repository.SubscriptionFailure
import com.android.xrayfa.repository.SubscriptionRepository
import com.android.xrayfa.shared.subscription.SubscriptionErrorKind
import com.android.xrayfa.shared.subscription.SubscriptionSyncManager
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.destroy
import com.arkivanov.essenty.lifecycle.resume
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

class DefaultSubscriptionComponentTest {

    private val noopLogger = object : Logger {
        override fun i(tag: String, message: String) = Unit
        override fun e(tag: String, message: String, throwable: Throwable?) = Unit
    }

    @Test
    fun addSubscription_closesSheetImmediatelyAndRefreshesInBackground() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val repo = FakeAsyncSubscriptionRepository(fetchGate = gate)
        val nodes = RecordingNodeRepository()
        val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val syncManager = SubscriptionSyncManager(repo, nodes, noopLogger, backgroundScope)
        val lifecycle = LifecycleRegistry().apply { resume() }
        val component = createComponent(lifecycle, repo, nodes, syncManager)

        component.openAddSheet()
        component.addOrUpdateSubscription(
            Subscription(id = 0, mark = "DemoSub", url = "https://example.com/good"),
        )

        waitUntil { component.state.value.sheetSubscription == null }
        assertEquals(1, repo.subscriptions.value.size)
        val addedId = repo.subscriptions.value.single().id
        assertTrue(addedId in component.state.value.refreshingIds)
        assertNull(syncManager.state.value.latestNotice)

        gate.complete(Unit)
        waitUntil { addedId !in component.state.value.refreshingIds }

        assertTrue(component.state.value.errorsById.isEmpty())
        val notice = syncManager.state.value.latestNotice
        assertNotNull(notice)
        assertTrue(notice.isSuccess)
        assertEquals("DemoSub", notice.label)
        assertEquals(2, syncManager.state.value.pendingAllowInsecureStrippedCount)

        backgroundScope.cancel()
    }

    @Test
    fun failedAddRefresh_keepsSubscriptionWithStructuredError_andUrlEditClearsOldNodesAndSucceeds() = runBlocking {
        val repo = FakeAsyncSubscriptionRepository()
        val nodes = RecordingNodeRepository()
        val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val syncManager = SubscriptionSyncManager(repo, nodes, noopLogger, backgroundScope)
        val lifecycle = LifecycleRegistry().apply { resume() }
        val component = createComponent(lifecycle, repo, nodes, syncManager)

        component.openAddSheet()
        component.addOrUpdateSubscription(
            Subscription(id = 0, mark = "DemoSub", url = "https://example.com/wrong"),
        )

        waitUntil {
            val id = repo.subscriptions.value.singleOrNull()?.id
            id != null && id in component.state.value.errorsById
        }
        val added = repo.subscriptions.value.single()
        assertNull(component.state.value.sheetSubscription)
        assertEquals(SubscriptionErrorKind.HTTP, component.state.value.errorsById[added.id]?.kind)
        assertEquals(403, component.state.value.errorsById[added.id]?.httpStatus)

        val failNotice = syncManager.state.value.latestNotice
        assertNotNull(failNotice)
        assertFalse(failNotice.isSuccess)
        assertEquals("DemoSub", failNotice.label)

        // Edit URL -> clears old nodes, clears error/meta, closes sheet, triggers refresh.
        component.openEditSheet(added.id)
        waitUntil { component.state.value.sheetSubscription?.id == added.id }
        component.addOrUpdateSubscription(added.copy(url = "https://example.com/good"))

        waitUntil {
            component.state.value.sheetSubscription == null &&
                added.id !in component.state.value.refreshingIds &&
                syncManager.state.value.latestNotice?.isSuccess == true
        }
        assertTrue(added.id in nodes.deletedSubscriptionIds)
        assertTrue(added.id !in component.state.value.errorsById)
        assertEquals("https://example.com/good", repo.subscriptions.value.single().url)

        backgroundScope.cancel()
    }

    @Test
    fun destroyingSubscriptionScreen_doesNotCancelBackgroundRefresh_andReenteringShowsState() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val repo = FakeAsyncSubscriptionRepository(fetchGate = gate)
        val nodes = RecordingNodeRepository()
        val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val syncManager = SubscriptionSyncManager(repo, nodes, noopLogger, backgroundScope)
        val lifecycle1 = LifecycleRegistry().apply { resume() }
        val component1 = createComponent(lifecycle1, repo, nodes, syncManager)

        component1.openAddSheet()
        component1.addOrUpdateSubscription(
            Subscription(id = 0, mark = "SurviveNav", url = "https://example.com/good"),
        )
        waitUntil { component1.state.value.sheetSubscription == null }
        val addedId = repo.subscriptions.value.single().id
        assertTrue(addedId in syncManager.state.value.refreshingIds)

        // User leaves Subscriptions screen.
        lifecycle1.destroy()

        // Re-entering Subscriptions screen immediately sees in-flight refreshing state.
        val lifecycle2 = LifecycleRegistry().apply { resume() }
        val component2 = createComponent(lifecycle2, repo, nodes, syncManager)
        assertTrue(addedId in component2.state.value.refreshingIds)

        gate.complete(Unit)
        waitUntil { addedId !in component2.state.value.refreshingIds }

        val notice = syncManager.state.value.latestNotice
        assertNotNull(notice)
        assertTrue(notice.isSuccess)
        assertEquals("SurviveNav", notice.label)
        assertEquals(1, repo.fetchCalls.size)

        backgroundScope.cancel()
    }

    @Test
    fun deleteDuringInFlightRefresh_cancelsRefreshAndClearsNotice() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val repo = FakeAsyncSubscriptionRepository(fetchGate = gate)
        val nodes = RecordingNodeRepository()
        val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val syncManager = SubscriptionSyncManager(repo, nodes, noopLogger, backgroundScope)
        val lifecycle = LifecycleRegistry().apply { resume() }
        val component = createComponent(lifecycle, repo, nodes, syncManager)

        component.openAddSheet()
        component.addOrUpdateSubscription(
            Subscription(id = 0, mark = "DeleteMe", url = "https://example.com/good"),
        )
        waitUntil { component.state.value.sheetSubscription == null }
        val added = repo.subscriptions.value.single()
        assertTrue(added.id in syncManager.state.value.refreshingIds)

        component.showDeleteDialog(added)
        component.confirmDelete()
        waitUntil { repo.subscriptions.value.isEmpty() }

        assertFalse(added.id in syncManager.state.value.refreshingIds)
        assertTrue(syncManager.state.value.errorsById.isEmpty())
        assertNull(syncManager.state.value.latestNotice)

        gate.complete(Unit)
        assertNull(syncManager.state.value.latestNotice)

        backgroundScope.cancel()
    }

    @Test
    fun editUrlDuringInFlightRefresh_cancelsOldRefreshAndStartsNewOne() = runBlocking {
        val firstGate = CompletableDeferred<Unit>()
        val repo = FakeAsyncSubscriptionRepository(
            perUrlGate = mapOf("https://example.com/slow" to firstGate),
        )
        val nodes = RecordingNodeRepository()
        val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val syncManager = SubscriptionSyncManager(repo, nodes, noopLogger, backgroundScope)
        val lifecycle = LifecycleRegistry().apply { resume() }
        val component = createComponent(lifecycle, repo, nodes, syncManager)

        component.openAddSheet()
        component.addOrUpdateSubscription(
            Subscription(id = 0, mark = "SwitchUrl", url = "https://example.com/slow"),
        )
        waitUntil { component.state.value.sheetSubscription == null }
        val added = repo.subscriptions.value.single()
        assertTrue(added.id in syncManager.state.value.refreshingIds)

        component.openEditSheet(added.id)
        waitUntil { component.state.value.sheetSubscription?.id == added.id }
        component.addOrUpdateSubscription(added.copy(url = "https://example.com/good"))

        waitUntil {
            component.state.value.sheetSubscription == null &&
                added.id !in syncManager.state.value.refreshingIds &&
                syncManager.state.value.latestNotice?.isSuccess == true
        }
        assertEquals(
            listOf(added.id to "https://example.com/slow", added.id to "https://example.com/good"),
            repo.fetchCalls,
        )
        assertTrue(added.id in nodes.deletedSubscriptionIds)

        firstGate.complete(Unit)
        backgroundScope.cancel()
    }

    @Test
    fun editMarkOnly_preservesMetadataFetchedWhileSheetWasOpen() = runBlocking {
        val repo = FakeAsyncSubscriptionRepository()
        val nodes = RecordingNodeRepository()
        val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val syncManager = SubscriptionSyncManager(repo, nodes, noopLogger, backgroundScope)
        val lifecycle = LifecycleRegistry().apply { resume() }
        val component = createComponent(lifecycle, repo, nodes, syncManager)

        val initialId = repo.addSubscription(
            Subscription(id = 0, mark = "OldName", url = "https://example.com/good"),
        ).toInt()

        component.openEditSheet(initialId)
        waitUntil { component.state.value.sheetSubscription?.id == initialId }
        val sheetSnapshot = component.state.value.sheetSubscription!!

        repo.updateSubscription(
            repo.subscriptions.value.single().copy(
                uploadBytes = 100L,
                downloadBytes = 200L,
                totalBytes = 1000L,
                announce = "Fresh announcement",
            ),
        )

        component.addOrUpdateSubscription(sheetSnapshot.copy(mark = "NewName"))
        waitUntil { component.state.value.sheetSubscription == null }

        val saved = repo.subscriptions.value.single()
        assertEquals("NewName", saved.mark)
        assertEquals("Fresh announcement", saved.announce)
        assertEquals(1000L, saved.totalBytes)
        assertTrue(repo.fetchCalls.isEmpty())

        backgroundScope.cancel()
    }

    @Test
    fun duplicateMarkOnAddAndEdit_andSaveError_keepSheetOpenWithTypedError() = runBlocking {
        val repo = FakeAsyncSubscriptionRepository()
        val nodes = RecordingNodeRepository()
        val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val syncManager = SubscriptionSyncManager(repo, nodes, noopLogger, backgroundScope)
        val lifecycle = LifecycleRegistry().apply { resume() }
        val component = createComponent(lifecycle, repo, nodes, syncManager)

        val id1 = repo.addSubscription(Subscription(id = 0, mark = "Existing", url = "https://example.com/a")).toInt()
        val id2 = repo.addSubscription(Subscription(id = 0, mark = "Second", url = "https://example.com/b")).toInt()

        // Duplicate on add
        component.openAddSheet()
        component.addOrUpdateSubscription(Subscription(id = 0, mark = "Existing", url = "https://example.com/c"))
        waitUntil { !component.state.value.savingSheet && component.state.value.sheetErrorKind != null }
        assertNotNull(component.state.value.sheetSubscription)
        assertEquals(SubscriptionErrorKind.DUPLICATE, component.state.value.sheetErrorKind)

        // Duplicate on edit
        component.openEditSheet(id2)
        waitUntil { component.state.value.sheetSubscription?.id == id2 }
        component.addOrUpdateSubscription(Subscription(id = id2, mark = "Existing", url = "https://example.com/b"))
        waitUntil { !component.state.value.savingSheet && component.state.value.sheetErrorKind != null }
        assertNotNull(component.state.value.sheetSubscription)
        assertEquals(SubscriptionErrorKind.DUPLICATE, component.state.value.sheetErrorKind)

        // Storage write failure
        repo.failWrites = true
        component.openEditSheet(id1)
        waitUntil { component.state.value.sheetSubscription?.id == id1 }
        component.addOrUpdateSubscription(Subscription(id = id1, mark = "Renamed", url = "https://example.com/a"))
        waitUntil { !component.state.value.savingSheet && component.state.value.sheetErrorKind != null }
        assertNotNull(component.state.value.sheetSubscription)
        assertEquals(SubscriptionErrorKind.SAVE, component.state.value.sheetErrorKind)

        backgroundScope.cancel()
    }

    @Test
    fun onQrScanResult_opensPreFilledSheetWithZeroIdAndSurfacesTypedScanErrors() = runBlocking {
        val repo = FakeAsyncSubscriptionRepository()
        val nodes = RecordingNodeRepository()
        val logs = mutableListOf<String>()
        val recordingLogger = object : Logger {
            override fun i(tag: String, message: String) { logs += message }
            override fun e(tag: String, message: String, throwable: Throwable?) { logs += message }
        }
        val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val syncManager = SubscriptionSyncManager(repo, nodes, recordingLogger, backgroundScope)
        val lifecycle = LifecycleRegistry().apply { resume() }
        val component = DefaultSubscriptionComponent(
            componentContext = DefaultComponentContext(lifecycle),
            subscriptionRepository = repo,
            nodeRepository = nodes,
            subscriptionSyncManager = syncManager,
            logger = recordingLogger,
            mainContext = Dispatchers.Unconfined,
        )

        component.onQrScanResult("https://sub.example.com/api?token=abc#My%20Airport")
        val draft = component.state.value.sheetSubscription
        assertNotNull(draft)
        assertEquals(0, draft.id)
        assertEquals("https://sub.example.com/api?token=abc", draft.url)
        assertEquals("My Airport", draft.mark)
        assertTrue(component.state.value.sheetOpenedFromScan)
        assertNull(component.state.value.scanError)

        // Blank fragment leaves title empty with sheetOpenedFromScan=true for required-title prompt.
        component.onQrScanResult("https://sub.example.com/no-title")
        val blankDraft = component.state.value.sheetSubscription
        assertNotNull(blankDraft)
        assertEquals(0, blankDraft.id)
        assertEquals("", blankDraft.mark)
        assertEquals("https://sub.example.com/no-title", blankDraft.url)
        assertTrue(component.state.value.sheetOpenedFromScan)

        // Confirming inserts new row cleanly and clears sheetOpenedFromScan.
        component.addOrUpdateSubscription(draft)
        waitUntil { component.state.value.sheetSubscription == null }
        assertFalse(component.state.value.sheetOpenedFromScan)
        assertEquals("https://sub.example.com/api?token=abc", repo.subscriptions.value.single().url)

        // Mismatched node link & invalid link surface typed errors without leaking payload in logs.
        component.onQrScanResult("vless://secret-uuid-1234@example.com:443#Node")
        assertEquals(SubscriptionScanError.MismatchedNodeLink, component.state.value.scanError)
        assertNull(component.state.value.sheetSubscription)
        component.dismissScanError()
        assertNull(component.state.value.scanError)

        component.onQrScanResult("plain-secret-invalid-text")
        assertEquals(SubscriptionScanError.InvalidLink, component.state.value.scanError)
        component.dismissScanError()
        assertNull(component.state.value.scanError)

        assertTrue(logs.any { "detectedFormat=node_link" in it })
        assertTrue(logs.any { "detectedFormat=invalid" in it })
        assertTrue(logs.none { "secret-uuid-1234" in it || "plain-secret-invalid-text" in it })

        backgroundScope.cancel()
    }

    @Test
    fun editMarkOnlyOnLegacyFragmentRow_stripsFragmentWithoutWipingNodesOrMetadata() = runBlocking {
        val repo = FakeAsyncSubscriptionRepository()
        val nodes = RecordingNodeRepository()
        val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val syncManager = SubscriptionSyncManager(repo, nodes, noopLogger, backgroundScope)
        val lifecycle = LifecycleRegistry().apply { resume() }
        val component = createComponent(lifecycle, repo, nodes, syncManager)

        val legacyId = repo.addSubscription(
            Subscription(
                id = 0,
                mark = "Legacy",
                url = "https://example.com/good#OldTag",
                totalBytes = 5000L,
                announce = "Keep me",
            ),
        ).toInt()

        component.openEditSheet(legacyId)
        waitUntil { component.state.value.sheetSubscription?.id == legacyId }
        val sheet = component.state.value.sheetSubscription!!

        component.addOrUpdateSubscription(sheet.copy(mark = "RenamedLegacy"))
        waitUntil { component.state.value.sheetSubscription == null }

        val saved = repo.subscriptions.value.single()
        assertEquals("RenamedLegacy", saved.mark)
        assertEquals("https://example.com/good", saved.url)
        assertEquals(5000L, saved.totalBytes)
        assertEquals("Keep me", saved.announce)
        assertTrue(nodes.deletedSubscriptionIds.isEmpty())
        assertTrue(repo.fetchCalls.isEmpty())

        backgroundScope.cancel()
    }

    private fun createComponent(
        lifecycle: LifecycleRegistry,
        repo: SubscriptionRepository,
        nodes: NodeRepository,
        syncManager: SubscriptionSyncManager,
    ) = DefaultSubscriptionComponent(
        componentContext = DefaultComponentContext(lifecycle),
        subscriptionRepository = repo,
        nodeRepository = nodes,
        subscriptionSyncManager = syncManager,
        logger = noopLogger,
        mainContext = Dispatchers.Unconfined,
    )

    private suspend fun waitUntil(predicate: () -> Boolean) {
        repeat(100) {
            if (predicate()) return
            delay(10)
        }
        throw AssertionError("Timed out waiting for condition")
    }

    private class FakeAsyncSubscriptionRepository(
        private val fetchGate: CompletableDeferred<Unit>? = null,
        private val perUrlGate: Map<String, CompletableDeferred<Unit>> = emptyMap(),
    ) : SubscriptionRepository {
        val subscriptions = MutableStateFlow<List<Subscription>>(emptyList())
        val fetchCalls = mutableListOf<Pair<Int, String>>()
        var failWrites = false
        private var nextId = 1

        override val allSubscriptions: Flow<List<Subscription>> = subscriptions

        override suspend fun addSubscription(subscription: Subscription): Long {
            if (failWrites) throw IllegalStateException("disk full")
            val id = nextId++
            subscriptions.value = subscriptions.value + subscription.copy(id = id)
            return id.toLong()
        }

        override suspend fun deleteSubscription(subscription: Subscription) {
            subscriptions.value = subscriptions.value.filterNot { it.id == subscription.id }
        }

        override suspend fun updateSubscription(subscription: Subscription) {
            if (failWrites) throw IllegalStateException("disk full")
            subscriptions.value = subscriptions.value.map { if (it.id == subscription.id) subscription else it }
        }

        override fun getSubscriptionById(id: Int): Flow<Subscription?> =
            subscriptions.map { list -> list.find { it.id == id } }

        override suspend fun fetchAndSaveNodes(
            url: String,
            subscriptionId: Int,
            extraHeaders: Map<String, String>,
        ): SubscriptionMeta {
            fetchCalls += subscriptionId to url
            (perUrlGate[url] ?: fetchGate)?.await()
            if (url.contains("wrong")) {
                throw SubscriptionFailure(
                    SubscriptionFailure.Stage.FETCH,
                    SubscriptionFetchException("HTTP error: 403"),
                )
            }
            val meta = SubscriptionMeta(
                userInfo = SubscriptionUserInfo(upload = 10L, download = 20L, total = 100L, expire = null),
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
            subscriptions.value = subscriptions.value.map {
                if (it.id == subscriptionId) it.withMeta(meta) else it
            }
            return meta
        }
    }

    private class RecordingNodeRepository : NodeRepository {
        val deletedSubscriptionIds = mutableListOf<Int>()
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
        override suspend fun deleteLinkBySubscriptionId(subscriptionId: Int) {
            deletedSubscriptionIds += subscriptionId
        }
        override suspend fun deleteAllNodes() = Unit
    }
}
