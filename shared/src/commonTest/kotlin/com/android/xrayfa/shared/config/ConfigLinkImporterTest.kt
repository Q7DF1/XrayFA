package com.android.xrayfa.shared.config

import com.android.xrayfa.common.json.AppJson
import com.android.xrayfa.common.utils.Base64Compat
import com.android.xrayfa.common.utils.Logger
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.model.protocol.Protocol
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.repository.SubscriptionRepository
import com.android.xrayfa.shared.platform.ClipboardReader
import com.android.xrayfa.vpn.VpnController
import com.android.xrayfa.vpn.VpnState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConfigLinkImporterTest {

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

    private val noopSubscriptions = object : SubscriptionRepository {
        override val allSubscriptions = MutableStateFlow<List<Subscription>>(emptyList())
        override fun getSubscriptionById(id: Int) = allSubscriptions.map { it.find { sub -> sub.id == id } }
        override suspend fun addSubscription(subscription: Subscription): Long = 0L
        override suspend fun deleteSubscription(subscription: Subscription) = Unit
        override suspend fun updateSubscription(subscription: Subscription) = Unit
        override suspend fun fetchAndSaveNodes(url: String, subscriptionId: Int, extraHeaders: Map<String, String>) =
            error("Unexpected fetch")
    }

    @Test
    fun importSingleLink_stripsLegacyAllowInsecureAndPersistsCleanUrl() = runBlocking {
        val repo = InMemoryNodeRepository()
        val importer = ConfigLinkImporter(
            nodeRepository = repo,
            parserFactory = testParserFactory(),
            clipboardReader = object : ClipboardReader { override fun readText() = "" },
            logger = noopLogger,
        )

        val result = importer.importSingleLink(
            "  \uFEFFtrojan://pw@hk.example.com:443?security=tls&AllowInsecure=1&sni=hk.example.com#HK  ",
        )

        assertEquals(SingleLinkImportResult.Imported(strippedAllowInsecure = true), result)
        val saved = repo.nodes.value.single()
        assertFalse(saved.url.contains("AllowInsecure", ignoreCase = true))
        assertTrue(saved.url.contains("sni=hk.example.com"))
    }

    @Test
    fun importFromClipboard_preservesStrippedCountOnPartialBatchFailure() = runBlocking {
        val repo = InMemoryNodeRepository()
        val clipboard = listOf(
            "trojan://pw@hk.example.com:443?security=tls&allowInsecure=1#HK-Insecure",
            "vless://00000000-0000-0000-0000-000000000001@jp.example.com:443?security=tls&encryption=none#JP-Clean",
            "trojan://pw@:999999#Broken",
        ).joinToString("\n")
        val importer = ConfigLinkImporter(
            nodeRepository = repo,
            parserFactory = testParserFactory(),
            clipboardReader = object : ClipboardReader { override fun readText() = clipboard },
            logger = noopLogger,
        )

        val result = importer.importFromClipboard()

        assertEquals(1, result.strippedAllowInsecureCount)
        assertTrue(result.parseFailed)
        assertEquals(2, repo.nodes.value.size)
        assertTrue(repo.nodes.value.none { it.url.contains("allowInsecure", ignoreCase = true) })
    }

    @Test
    fun importSingleLink_classifiesSubscriptionsUnsupportedSchemesAndHttpProxies() = runBlocking {
        val repo = InMemoryNodeRepository()
        val logs = mutableListOf<String>()
        val recordingLogger = object : Logger {
            override fun i(tag: String, message: String) { logs += message }
            override fun e(tag: String, message: String, throwable: Throwable?) { logs += message }
        }
        val importer = ConfigLinkImporter(
            nodeRepository = repo,
            parserFactory = testParserFactory(),
            clipboardReader = object : ClipboardReader { override fun readText() = "" },
            logger = recordingLogger,
        )

        assertEquals(
            SingleLinkImportResult.MismatchedSubscription,
            importer.importSingleLink("https://sub.example.com/api?token=topsecret#Sub"),
        )
        assertEquals(
            SingleLinkImportResult.MismatchedSubscription,
            importer.importSingleLink("http://sub.example.com/api/sub?token=topsecret"),
        )
        assertEquals(
            SingleLinkImportResult.UnsupportedScheme,
            importer.importSingleLink("raw-bearer-secret-without-scheme"),
        )
        assertEquals(
            SingleLinkImportResult.UnsupportedScheme,
            importer.importSingleLink("https://"),
        )
        assertEquals(
            SingleLinkImportResult.UnsupportedScheme,
            importer.importSingleLink("https://bad host/sub"),
        )
        assertEquals(
            SingleLinkImportResult.ParseFailed,
            importer.importSingleLink("http://bad host/api/sub"),
        )
        assertEquals(
            SingleLinkImportResult.UnsupportedScheme,
            importer.importSingleLink("customscheme://secret-token-value"),
        )
        assertTrue(logs.none { "topsecret" in it || "raw-bearer-secret" in it || "secret-token-value" in it })
        assertTrue(repo.nodes.value.isEmpty())

        assertEquals(
            SingleLinkImportResult.Imported(strippedAllowInsecure = false),
            importer.importSingleLink("HTTP://user:pass@127.0.0.1:8080#LocalProxy"),
        )
        assertEquals(
            SingleLinkImportResult.Imported(strippedAllowInsecure = false),
            importer.importSingleLink("SOCKS5://127.0.0.1:1080#LocalSocks"),
        )
        assertEquals(2, repo.nodes.value.size)
        assertEquals("http", repo.nodes.value[0].protocolPrefix)
        assertEquals("socks", repo.nodes.value[1].protocolPrefix)
    }

    @Test
    fun importFromClipboard_skipsProseAndHttpSubscriptionUrlsWithoutCreatingBrokenNodes() = runBlocking {
        val repo = InMemoryNodeRepository()
        val clipboard = listOf(
            "Check out https://sub.example.com/sub?token=abc",
            "Also http://sub.example.com/api/sub?token=def",
            "vless://00000000-0000-0000-0000-000000000001@jp.example.com:443?security=tls&encryption=none#JP",
        ).joinToString("\n")
        val importer = ConfigLinkImporter(
            nodeRepository = repo,
            parserFactory = testParserFactory(),
            clipboardReader = object : ClipboardReader { override fun readText() = clipboard },
            logger = noopLogger,
        )

        val result = importer.importFromClipboard()

        assertFalse(result.parseFailed)
        assertEquals(1, repo.nodes.value.size)
        assertEquals("vless", repo.nodes.value.single().protocolPrefix)
    }

    @Test
    fun nodeFormEditor_encodeUrl_dropsLegacyInsecureParamsFromUriAndVmess() {
        val editor = NodeFormEditor(
            parserFactory = testParserFactory(),
            nodeRepository = InMemoryNodeRepository(),
            vpnController = noopVpn,
            logger = noopLogger,
            subscriptionRepository = noopSubscriptions,
        )

        val vlessForm = NodeEditForm(
            selectedProtocol = Protocol.VLESS,
            importedProtocol = Protocol.VLESS,
            remarks = "Edited",
            address = "example.com",
            port = "443",
            uuidOrPassword = "00000000-0000-0000-0000-000000000001",
            transportSecurity = "tls",
            importedParams = mapOf(
                "allowInsecure" to "1",
                "insecure" to "true",
                "skip-cert-verify" to "1",
                "customKey" to "keepMe",
            ),
        )
        val encodedVless = editor.encodeUrl(vlessForm)
        assertFalse(encodedVless.contains("allowInsecure", ignoreCase = true))
        assertFalse(encodedVless.contains("insecure", ignoreCase = true))
        assertFalse(encodedVless.contains("skip-cert-verify", ignoreCase = true))
        assertTrue(encodedVless.contains("customKey=keepMe"))

        val vmessForm = NodeEditForm(
            selectedProtocol = Protocol.VMESS,
            importedProtocol = Protocol.VMESS,
            remarks = "EditedVmess",
            address = "example.com",
            port = "443",
            uuidOrPassword = "00000000-0000-0000-0000-000000000001",
            importedVmess = buildJsonObject {
                put("allowInsecure", "1")
                put("skip-cert-verify", true)
                put("customField", "kept")
            },
        )
        val encodedVmess = editor.encodeUrl(vmessForm)
        val decoded = Base64Compat.decodeFlexible(encodedVmess.removePrefix("vmess://")).decodeToString()
        val jsonObj = AppJson.parseToJsonElement(decoded).jsonObject
        assertNull(jsonObj["allowInsecure"])
        assertNull(jsonObj["skip-cert-verify"])
        assertEquals("kept", jsonObj["customField"]?.toString()?.trim('"'))
    }

    private class InMemoryNodeRepository : NodeRepository {
        val nodes = MutableStateFlow<List<Node>>(emptyList())
        override val allNodes = nodes
        override val favorites = nodes.map { it.filter(Node::favorite) }
        override suspend fun addNode(vararg nodes: Node) { this.nodes.value += nodes }
        override suspend fun deleteLink(link: Node) = Unit
        override fun loadLinksById(id: Int) = nodes.map { list -> list.find { it.id == id } }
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
