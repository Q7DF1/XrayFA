package com.android.xrayfa.shared.navigation

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.android.xrayfa.common.core.CoreStartOptions
import com.android.xrayfa.common.core.XrayCore
import com.android.xrayfa.common.utils.Logger
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.repository.SubscriptionRepository
import com.android.xrayfa.shared.config.ConfigLinkImporter
import com.android.xrayfa.shared.config.NodeEditor
import com.android.xrayfa.shared.config.NodeFormEditor
import com.android.xrayfa.shared.config.testParserFactory
import com.android.xrayfa.shared.platform.ClipboardReader
import com.android.xrayfa.shared.platform.ClipboardWriter
import com.android.xrayfa.vpn.VpnController
import com.android.xrayfa.vpn.VpnState
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DefaultConfigComponentQrTest {

    private val noopLogger = object : Logger {
        override fun i(tag: String, message: String) = Unit
        override fun e(tag: String, message: String, throwable: Throwable?) = Unit
    }

    private val noopVpn = object : VpnController {
        override val state = MutableStateFlow<VpnState>(VpnState.Disconnected)
        override val connectError = MutableStateFlow<String?>(null)
        override suspend fun connect() = false
        override fun disconnect() = Unit
        override suspend fun restartIfNeeded() = Unit
    }

    private val noopXrayCore = object : XrayCore {
        override val trafficFlow: SharedFlow<Pair<Double, Double>> = MutableSharedFlow()
        override suspend fun startXrayCore(startOptions: CoreStartOptions, tunFd: Int?): Boolean = false
        override fun stopXrayCore() = Unit
        override fun measureDelaySync(url: String): Long = -1L
        override fun measureOutboundDelay(config: String, url: String): Long = -1L
        override fun startTrafficDetection() = Unit
        override fun stopTrafficDetection() = Unit
    }

    private val inMemoryDataStore = object : DataStore<Preferences> {
        private val flow = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = flow
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val next = transform(flow.value)
            flow.value = next
            return next
        }
    }

    @Test
    fun onImportFromQr_mapsSubscriptionUnsupportedAndInvalidToTypedErrorKinds() = runBlocking {
        val repo = InMemoryNodeRepository()
        val component = createComponent(repo)

        component.onImportFromQr("https://sub.example.com/api?token=secret#Sub")
        waitUntil { component.state.value.linkImportErrorKind != null }
        assertEquals(LinkImportErrorKind.MismatchedSubscription, component.state.value.linkImportErrorKind)
        component.onDismissConfigError()
        assertNull(component.state.value.linkImportErrorKind)

        component.onImportFromQr("http://sub.example.com/api/sub?token=secret")
        waitUntil { component.state.value.linkImportErrorKind != null }
        assertEquals(LinkImportErrorKind.MismatchedSubscription, component.state.value.linkImportErrorKind)
        component.onDismissConfigError()

        component.onImportFromQr("https://bad host/sub")
        waitUntil { component.state.value.linkImportErrorKind != null }
        assertEquals(LinkImportErrorKind.UnsupportedScheme, component.state.value.linkImportErrorKind)
        component.onDismissConfigError()

        component.onImportFromQr("plain-random-qr-text")
        waitUntil { component.state.value.linkImportErrorKind != null }
        assertEquals(LinkImportErrorKind.UnsupportedScheme, component.state.value.linkImportErrorKind)
        component.onDismissConfigError()

        component.onImportFromQr("trojan://pw@:999999#Bad")
        waitUntil { component.state.value.linkImportErrorKind != null }
        assertEquals(LinkImportErrorKind.InvalidLink, component.state.value.linkImportErrorKind)
        component.onDismissConfigError()

        component.onImportFromQr("TROJAN://pw@hk.example.com:443?security=tls&allowInsecure=1#HK")
        waitUntil { repo.nodes.value.size == 1 }
        assertNull(component.state.value.linkImportErrorKind)
        assertEquals(1, component.state.value.allowInsecureStrippedCount)
    }

    @Test
    fun onImportFromClipboard_setsInvalidLinkOnParseFailure() = runBlocking {
        val repo = InMemoryNodeRepository()
        val component = createComponent(repo, clipboardText = "trojan://pw@:999999#Broken")

        component.onImportFromClipboard()
        waitUntil { component.state.value.linkImportErrorKind != null }
        assertEquals(LinkImportErrorKind.InvalidLink, component.state.value.linkImportErrorKind)
    }

    @Test
    fun onExportShareLink_verifiesPersistenceWritesSensitiveClipboardAndHandlesErrors() = runBlocking {
        val repo = InMemoryNodeRepository()
        val written = mutableListOf<Pair<String, Boolean>>()
        val clipboardWriter = object : ClipboardWriter {
            override fun writeText(text: String, sensitive: Boolean) {
                written += text to sensitive
            }
        }
        val originalUrl = "vless://00000000-0000-0000-0000-000000000001@example.com:443?security=tls#HK"
        repo.nodes.value = listOf(
            Node(
                id = 7,
                protocolPrefix = "vless",
                address = "example.com",
                port = 443,
                subscriptionId = -1,
                remark = "HK",
                url = originalUrl,
            ),
        )
        val component = createComponent(repo, clipboardWriter = clipboardWriter)

        var doneCount = 0
        component.onExportShareLink(7, originalUrl) { doneCount++ }
        assertEquals(1, doneCount)
        assertEquals(listOf(originalUrl to true), written)

        // Mismatched link does not write clipboard but still completes onDone.
        component.onExportShareLink(7, "vless://other@example.com:443") { doneCount++ }
        assertEquals(2, doneCount)
        assertEquals(1, written.size)

        // Replaced with custom JSON profile -> rejected.
        repo.nodes.value = listOf(
            repo.nodes.value.single().copy(protocolPrefix = "json", jsonData = "{}"),
        )
        component.onExportShareLink(7, originalUrl) { doneCount++ }
        assertEquals(3, doneCount)
        assertEquals(1, written.size)

        // Deleted node -> rejected.
        repo.nodes.value = emptyList()
        component.onExportShareLink(7, originalUrl) { doneCount++ }
        assertEquals(4, doneCount)
        assertEquals(1, written.size)

        // Repository exception is caught and onDone still runs without crashing.
        repo.failLoadById = true
        component.onExportShareLink(7, originalUrl) { doneCount++ }
        assertEquals(5, doneCount)
        assertEquals(1, written.size)
    }

    private fun createComponent(
        repo: InMemoryNodeRepository,
        clipboardText: String = "",
        clipboardWriter: ClipboardWriter? = null,
    ): DefaultConfigComponent {
        val parserFactory = testParserFactory()
        val subscriptions = object : SubscriptionRepository {
            override val allSubscriptions = MutableStateFlow<List<Subscription>>(emptyList())
            override fun getSubscriptionById(id: Int) = flowOf<Subscription?>(null)
            override suspend fun addSubscription(subscription: Subscription): Long = 0L
            override suspend fun deleteSubscription(subscription: Subscription) = Unit
            override suspend fun updateSubscription(subscription: Subscription) = Unit
            override suspend fun fetchAndSaveNodes(url: String, subscriptionId: Int, extraHeaders: Map<String, String>) =
                error("unused")
        }
        val settingsRepo = SettingsRepository(inMemoryDataStore, noopLogger)
        val importer = ConfigLinkImporter(
            nodeRepository = repo,
            parserFactory = parserFactory,
            clipboardReader = object : ClipboardReader { override fun readText() = clipboardText },
            logger = noopLogger,
        )
        val nodeEditor = NodeEditor(repo, parserFactory, noopVpn, noopLogger)
        val formEditor = NodeFormEditor(parserFactory, repo, noopVpn, noopLogger, subscriptions)
        val lifecycle = LifecycleRegistry().apply { resume() }
        return DefaultConfigComponent(
            componentContext = DefaultComponentContext(lifecycle),
            nodeRepository = repo,
            subscriptionRepository = subscriptions,
            vpnController = noopVpn,
            configLinkImporter = importer,
            nodeEditor = nodeEditor,
            nodeFormEditor = formEditor,
            settingsRepository = settingsRepo,
            xrayCore = noopXrayCore,
            parserFactory = parserFactory,
            clipboardWriter = clipboardWriter,
            logger = noopLogger,
            mainContext = Dispatchers.Unconfined,
        )
    }

    private suspend fun waitUntil(predicate: () -> Boolean) {
        repeat(100) {
            if (predicate()) return
            delay(10)
        }
        throw AssertionError("Timed out waiting for condition")
    }

    private class InMemoryNodeRepository : NodeRepository {
        val nodes = MutableStateFlow<List<Node>>(emptyList())
        var failLoadById = false
        override val allNodes = nodes
        override val favorites = nodes.map { it.filter(Node::favorite) }
        override suspend fun addNode(vararg nodes: Node) { this.nodes.value += nodes }
        override suspend fun deleteLink(link: Node) = Unit
        override fun loadLinksById(id: Int): Flow<Node?> =
            if (failLoadById) kotlinx.coroutines.flow.flow { throw IllegalStateException("db error") }
            else nodes.map { list -> list.find { it.id == id } }
        override suspend fun clearSelection() = Unit
        override fun querySelectedNode() = nodes.map { it.find(Node::selected) }
        override fun queryPreNode() = flowOf<Node?>(null)
        override fun queryNextNode() = flowOf<Node?>(null)
        override suspend fun updateNode(id: Int, url: String, port: Int, remark: String?, address: String?, countryISO: String?) = Unit
        override suspend fun updateSelectById(id: Int, selected: Boolean) = Unit
        override suspend fun updateFavoriteById(id: Int, favorite: Boolean) = Unit
        override suspend fun deleteLinkById(id: Int) = Unit
        override suspend fun deleteLinkBySubscriptionId(subscriptionId: Int) = Unit
        override suspend fun deleteAllNodes() { nodes.value = emptyList() }
    }
}
