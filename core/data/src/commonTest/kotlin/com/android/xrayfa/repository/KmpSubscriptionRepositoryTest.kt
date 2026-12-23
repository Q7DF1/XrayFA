package com.android.xrayfa.repository

import com.android.xrayfa.common.core.GeoIpProvider
import com.android.xrayfa.common.repository.ConfigParserSettings
import com.android.xrayfa.common.repository.ConfigParserSettingsProvider
import com.android.xrayfa.common.utils.Base64Compat
import com.android.xrayfa.config.KotlinxXrayConfigEncoder
import com.android.xrayfa.database.dao.NodeDao
import com.android.xrayfa.database.dao.SubscriptionDao
import com.android.xrayfa.database.entity.NodeEntity
import com.android.xrayfa.database.entity.SubscriptionEntity
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.model.SubscriptionMeta
import com.android.xrayfa.parser.HttpConfigParser
import com.android.xrayfa.parser.Hysteria2ConfigParser
import com.android.xrayfa.parser.ParserFactory
import com.android.xrayfa.parser.ShadowSocksConfigParser
import com.android.xrayfa.parser.SocksConfigParser
import com.android.xrayfa.parser.SubscriptionParser
import com.android.xrayfa.parser.TrojanConfigParser
import com.android.xrayfa.parser.VLESSConfigParser
import com.android.xrayfa.parser.VMESSConfigParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class KmpSubscriptionRepositoryTest {

    private val subscriptionParser = SubscriptionParser()
    private val parserFactory = createParserFactory()

    @Test
    fun parseSubscriptionNodes_acceptsPlainTextVmessLinesWithoutOuterBase64() = runBlocking {
        val vmessJson1 = """{"v":"2","ps":"Notice 1","add":"example.com","port":"10086","id":"00000000-0000-0000-0000-000000000001","aid":"0","net":"tcp","type":"none","tls":""}"""
        val vmessJson2 = """{"v":"2","ps":"Notice 2","add":"example.com","port":"10086","id":"00000000-0000-0000-0000-000000000002","aid":"0","net":"tcp","type":"none","tls":""}"""
        val plainPayload = listOf(
            "vmess://${Base64Compat.encode(vmessJson1.encodeToByteArray())}",
            "vmess://${Base64Compat.encode(vmessJson2.encodeToByteArray())}",
        ).joinToString("\n")

        val nodes = parseSubscriptionNodes(
            content = plainPayload,
            subscriptionId = 9,
            subscriptionParser = subscriptionParser,
            parserFactory = parserFactory,
        )

        assertEquals(2, nodes.size)
        assertEquals(listOf("Notice 1", "Notice 2"), nodes.map { it.remark })
        assertEquals(listOf("vmess", "vmess"), nodes.map { it.protocolPrefix })
    }

    @Test
    fun parseSubscriptionNodes_preservesSsrAnytlsAndTuicUnsupportedNodesAndSkipsOtherUnknownProtocols() = runBlocking {
        val raw = listOf(
            "ssr://MTk4LjUxLjEwMC4zOjQ0MzpvcmlnaW46YWVzLTI1Ni1jZmI6cGxhaW46Y0dGemMzZHZjbVF6",
            "trojan://password@192.0.2.1:443?peer=example.com#T1",
            "tuic://user:pass@192.0.2.9:443#TUIC",
            "anytls://pass@192.0.2.10:443#AnyTLS",
            "juicity://user:pass@192.0.2.11:443#Juicity",
            "trojan://password@192.0.2.2:443?peer=example.com#T2",
        ).joinToString("\n")
        val encoded = Base64Compat.encode(raw.encodeToByteArray())

        val nodes = parseSubscriptionNodes(
            content = encoded,
            subscriptionId = 7,
            subscriptionParser = subscriptionParser,
            parserFactory = parserFactory,
        )

        assertEquals(5, nodes.size)
        assertEquals(listOf(null, "T1", "TUIC", "AnyTLS", "T2"), nodes.map { it.remark })
        assertEquals(listOf("ssr", "trojan", "tuic", "anytls", "trojan"), nodes.map { it.protocolPrefix })
        assertEquals(listOf(7, 7, 7, 7, 7), nodes.map { it.subscriptionId })
    }

    @Test
    fun parseSubscriptionNodes_throwsWhenAllNodesUseUnknownProtocols() = runBlocking {
        val raw = listOf(
            "juicity://user:pass@192.0.2.9:443#Juicity",
            "snell://pass@192.0.2.10:443#Snell",
        ).joinToString("\n")
        val encoded = Base64Compat.encode(raw.encodeToByteArray())

        val error = assertFailsWith<SubscriptionParseFailure> {
            parseSubscriptionNodes(
                content = encoded,
                subscriptionId = 7,
                subscriptionParser = subscriptionParser,
                parserFactory = parserFactory,
            )
        }

        assertEquals("parse_node", error.step)
        assertEquals(1, error.nodeIndex)
        assertEquals("unknown", error.protocol)
        assertEquals("Unsupported protocol: juicity", error.cause?.message)
    }

    @Test
    fun parseSubscriptionNodes_stillFailsOnMalformedSupportedNode() = runBlocking {
        val raw = listOf(
            "ssr://MTk4LjUxLjEwMC4zOjQ0MzpvcmlnaW46YWVzLTI1Ni1jZmI6cGxhaW46Y0dGemMzZHZjbVF6",
            "vless://not-a-valid-vless-link",
        ).joinToString("\n")
        val encoded = Base64Compat.encode(raw.encodeToByteArray())

        val error = assertFailsWith<SubscriptionParseFailure> {
            parseSubscriptionNodes(
                content = encoded,
                subscriptionId = 7,
                subscriptionParser = subscriptionParser,
                parserFactory = parserFactory,
            )
        }

        assertEquals("parse_node", error.step)
        assertEquals(2, error.nodeIndex)
        assertEquals("vless", error.protocol)
    }

    @Test
    fun parseSubscriptionNodes_failsOnLineWithoutProtocolScheme() = runBlocking {
        val raw = listOf(
            "not-a-share-link",
            "trojan://password@192.0.2.1:443#T1",
        ).joinToString("\n")
        val encoded = Base64Compat.encode(raw.encodeToByteArray())

        val error = assertFailsWith<SubscriptionParseFailure> {
            parseSubscriptionNodes(
                content = encoded,
                subscriptionId = 7,
                subscriptionParser = subscriptionParser,
                parserFactory = parserFactory,
            )
        }

        assertEquals("parse_node", error.step)
        assertEquals(1, error.nodeIndex)
    }

    @Test
    fun parseSubscriptionNodesWithSummary_stripsLegacyAllowInsecureAndCountsAffectedNodes() = runBlocking {
        val raw = listOf(
            "trojan://password@192.0.2.1:443?peer=example.com&allowInsecure=1#T1",
            "ssr://MTk4LjUxLjEwMC4zOjQ0MzpvcmlnaW46YWVzLTI1Ni1jZmI6cGxhaW46Y0dGemMzZHZjbVF6",
            "trojan://password@192.0.2.2:443?peer=example.com#T2",
            "trojan://password@192.0.2.3:443?skip-cert-verify=true#T3",
        ).joinToString("\n")
        val encoded = Base64Compat.encode(raw.encodeToByteArray())

        val result = parseSubscriptionNodesWithSummary(
            content = encoded,
            subscriptionId = 7,
            subscriptionParser = subscriptionParser,
            parserFactory = parserFactory,
        )

        assertEquals(4, result.nodes.size)
        assertEquals(2, result.strippedAllowInsecureCount)
        assertEquals("trojan://password@192.0.2.1:443?peer=example.com#T1", result.nodes[0].url)
        assertEquals("trojan://password@192.0.2.2:443?peer=example.com#T2", result.nodes[2].url)
        assertEquals("trojan://password@192.0.2.3:443#T3", result.nodes[3].url)
    }

    @Test
    fun saveFetchedSubscriptionNodes_skipsWriteWhenDeletedOrUrlChangedAndPreservesUserFields() = runBlocking {
        val subDao = InMemorySubDao()
        val nodeDao = FailingNodeDao(failOnReplace = false)
        val parsed = parseSubscriptionNodesWithSummary(
            content = Base64Compat.encode("trojan://pw@hk.example.com:443?security=tls#HK".encodeToByteArray()),
            subscriptionId = 1,
            subscriptionParser = subscriptionParser,
            parserFactory = parserFactory,
        )
        val meta = SubscriptionMeta(
            userInfo = null,
            profileTitle = "Provider",
            profileWebPageUrl = "https://panel.example.com",
            supportUrl = null,
            announce = "Notice",
            profileUpdateIntervalHours = 12,
            routing = null,
            routingEnable = null,
            servedBy = null,
        )

        // 1. Deleted subscription -> returns false and writes no orphan nodes.
        val appliedDeleted = saveFetchedSubscriptionNodes(
            url = "https://example.com/old",
            subscriptionId = 1,
            subscriptionMeta = meta,
            parsedResult = parsed,
            subscriptionDao = subDao,
            nodeDao = nodeDao,
            nodeRepository = NoopNodeRepo(),
        )
        assertEquals(false, appliedDeleted)
        assertTrue(nodeDao.saved.isEmpty())

        // 2. Subscription exists but URL changed -> returns false without overwriting.
        val id = subDao.addSubscription(
            SubscriptionEntity(
                id = 0,
                mark = "UserEditedMark",
                url = "https://example.com/new",
                preNodeId = 9,
            ),
        ).toInt()
        val appliedStaleUrl = saveFetchedSubscriptionNodes(
            url = "https://example.com/old",
            subscriptionId = id,
            subscriptionMeta = meta,
            parsedResult = parsed,
            subscriptionDao = subDao,
            nodeDao = nodeDao,
            nodeRepository = NoopNodeRepo(),
        )
        assertEquals(false, appliedStaleUrl)
        assertTrue(nodeDao.saved.isEmpty())
        assertEquals(null, subDao.rows.value.single().announce)

        // 3. Matching URL -> writes nodes and updates metadata only, preserving mark/preNodeId.
        val appliedOk = saveFetchedSubscriptionNodes(
            url = "https://example.com/new",
            subscriptionId = id,
            subscriptionMeta = meta,
            parsedResult = parsed,
            subscriptionDao = subDao,
            nodeDao = nodeDao,
            nodeRepository = NoopNodeRepo(),
        )
        assertEquals(true, appliedOk)
        assertEquals(1, nodeDao.saved.size)
        val row = subDao.rows.value.single()
        assertEquals("UserEditedMark", row.mark)
        assertEquals(9, row.preNodeId)
        assertEquals("Notice", row.announce)
        assertEquals("https://panel.example.com", row.webPageUrl)

        // 4. Blank body (parsedResult == null) with matching URL updates meta without touching nodes.
        val updatedMeta = meta.copy(announce = "Updated Notice")
        val appliedBlank = saveFetchedSubscriptionNodes(
            url = "https://example.com/new",
            subscriptionId = id,
            subscriptionMeta = updatedMeta,
            parsedResult = null,
            subscriptionDao = subDao,
            nodeDao = nodeDao,
            nodeRepository = NoopNodeRepo(),
        )
        assertEquals(true, appliedBlank)
        assertEquals(1, nodeDao.saved.size)
        assertEquals("Updated Notice", subDao.rows.value.single().announce)
    }

    private class InMemorySubDao : SubscriptionDao {
        val rows = MutableStateFlow<List<SubscriptionEntity>>(emptyList())
        private var nextId = 1
        override fun getALLSubscriptions(): Flow<List<SubscriptionEntity>> = rows
        override suspend fun addSubscription(subscription: SubscriptionEntity): Long {
            val id = nextId++
            rows.value = rows.value + subscription.copy(id = id)
            return id.toLong()
        }
        override suspend fun deleteSubscription(subscription: SubscriptionEntity) {
            rows.value = rows.value.filterNot { it.id == subscription.id }
        }
        override suspend fun updateSubscription(subscription: SubscriptionEntity) {
            rows.value = rows.value.map { if (it.id == subscription.id) subscription else it }
        }
        override fun selectSubscriptionById(id: Int): Flow<SubscriptionEntity?> =
            rows.map { list -> list.find { it.id == id } }
        override suspend fun updateSubscriptionMetaIfUrlMatches(
            id: Int,
            expectedUrl: String,
            uploadBytes: Long?,
            downloadBytes: Long?,
            totalBytes: Long?,
            expireEpochSeconds: Long?,
            webPageUrl: String?,
            supportUrl: String?,
            announce: String?,
            updateIntervalHours: Int?,
        ): Int {
            var updated = 0
            rows.value = rows.value.map { current ->
                if (current.id == id && current.url.trim() == expectedUrl) {
                    updated++
                    current.copy(
                        uploadBytes = uploadBytes,
                        downloadBytes = downloadBytes,
                        totalBytes = totalBytes,
                        expireEpochSeconds = expireEpochSeconds,
                        webPageUrl = webPageUrl,
                        supportUrl = supportUrl,
                        announce = announce,
                        updateIntervalHours = updateIntervalHours,
                    )
                } else {
                    current
                }
            }
            return updated
        }
    }

    private class FailingNodeDao(private val failOnReplace: Boolean) : NodeDao {
        var saved: List<NodeEntity> = emptyList()
        override fun getAllNodes() = flowOf(saved)
        override fun getNodesSelectByFavorite(favorite: Boolean) = flowOf(emptyList<NodeEntity>())
        override fun loadNodeById(id: Int) = flowOf<NodeEntity?>(null)
        override suspend fun addNode(vararg nodes: NodeEntity) { saved = saved + nodes }
        override suspend fun replaceSubscriptionNodes(subscriptionId: Int, nodes: List<NodeEntity>) {
            if (failOnReplace) throw IllegalStateException("SQLite disk full")
            saved = saved.filterNot { it.subscriptionId == subscriptionId } + nodes
        }
        override suspend fun deleteNode(node: NodeEntity) = Unit
        override suspend fun deleteNodeById(id: Int) = Unit
        override suspend fun updateNode(id: Int, url: String, port: Int, remark: String?, address: String?, countryISO: String?) = Unit
        override suspend fun updateJsonConfig(id: Int, identifier: String, remark: String, jsonData: String) = Unit
        override suspend fun updateNodeConfiguration(id: Int, protocolPrefix: String, url: String, jsonData: String?, address: String, port: Int, remark: String?) = Unit
        override suspend fun updateNodeWithOptions(id: Int, protocolPrefix: String, url: String, jsonData: String?, address: String, port: Int, remark: String?, countryISO: String, muxSettings: String?, preNodeId: Int?) = Unit
        override fun querySelectedNode() = flowOf<NodeEntity?>(null)
        override fun queryPreNode() = flowOf<NodeEntity?>(null)
        override fun queryNextNode() = flowOf<NodeEntity?>(null)
        override suspend fun updateSelectById(id: Int, selected: Boolean) = Unit
        override suspend fun updateFavoriteById(id: Int, favorite: Boolean) = Unit
        override suspend fun clearSelection() = Unit
        override suspend fun queryNodeBySubscriptionId(subscriptionId: Int) = emptyList<NodeEntity>()
        override suspend fun getAllNodesSortBySubscriptionId(subscriptionId: Int) = emptyList<NodeEntity>()
        override suspend fun deleteBySubscriptionId(subscriptionId: Int) = Unit
        override suspend fun deleteAll() = Unit
    }

    private class NoopNodeRepo : NodeRepository {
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

    private fun createParserFactory(): ParserFactory {
        val settings = object : ConfigParserSettingsProvider {
            override suspend fun getConfigParserSettings() = ConfigParserSettings(
                socksListen = "127.0.0.1",
                socksPort = 10808,
                socksUserName = "test",
                socksPassword = "test",
                lanHttpProxyEnable = false,
                httpPort = 10809,
                ipV6Enable = false,
                domainStrategy = 0,
                routingRules = "",
                routingMode = 0,
                geoLiteInstall = false,
            )
        }
        val geo = object : GeoIpProvider {
            override fun countryIsoFromIp(ip: String) = ""
        }
        val encoder = KotlinxXrayConfigEncoder()
        return ParserFactory(
            VLESSConfigParser(settings, geo, encoder),
            VMESSConfigParser(settings, geo, encoder),
            TrojanConfigParser(settings, geo, encoder),
            ShadowSocksConfigParser(settings, geo, encoder),
            Hysteria2ConfigParser(settings, geo, encoder),
            SocksConfigParser(settings, geo, encoder),
            HttpConfigParser(settings, geo, encoder),
        )
    }
}
