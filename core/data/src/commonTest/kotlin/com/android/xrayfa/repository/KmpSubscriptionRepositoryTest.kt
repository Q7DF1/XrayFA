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
    fun parseSubscriptionNodes_preservesSsrInfoNodesAndSkipsOtherUnsupportedProtocols() = runBlocking {
        val raw = listOf(
            "ssr://MTk4LjUxLjEwMC4zOjQ0MzpvcmlnaW46YWVzLTI1Ni1jZmI6cGxhaW46Y0dGemMzZHZjbVF6",
            "trojan://password@192.0.2.1:443?peer=example.com#T1",
            "tuic://user:pass@192.0.2.9:443#TUIC",
            "trojan://password@192.0.2.2:443?peer=example.com#T2",
        ).joinToString("\n")
        val encoded = Base64Compat.encode(raw.encodeToByteArray())

        val nodes = parseSubscriptionNodes(
            content = encoded,
            subscriptionId = 7,
            subscriptionParser = subscriptionParser,
            parserFactory = parserFactory,
        )

        assertEquals(3, nodes.size)
        assertEquals(listOf(null, "T1", "T2"), nodes.map { it.remark })
        assertEquals(listOf("ssr", "trojan", "trojan"), nodes.map { it.protocolPrefix })
        assertEquals(listOf(7, 7, 7), nodes.map { it.subscriptionId })
    }

    @Test
    fun parseSubscriptionNodes_throwsWhenAllNodesUseUnsupportedProtocols() = runBlocking {
        val raw = listOf(
            "tuic://user:pass@192.0.2.9:443#TUIC",
            "anytls://pass@192.0.2.10:443#AnyTLS",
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
        assertEquals("Unsupported protocol: tuic", error.cause?.message)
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
    fun saveNewSubscriptionWithNodes_rejectsDuplicateMarkAndRollsBackOnNodeSaveFailure() = runBlocking {
        val subDao = InMemorySubDao()
        val failingNodeDao = FailingNodeDao(failOnReplace = true)
        val parsed = parseSubscriptionNodesWithSummary(
            content = Base64Compat.encode("trojan://pw@hk.example.com:443?security=tls&allowInsecure=1#HK".encodeToByteArray()),
            subscriptionId = 0,
            subscriptionParser = subscriptionParser,
            parserFactory = parserFactory,
        )
        val emptyMeta = SubscriptionMeta(
            userInfo = null,
            profileTitle = null,
            profileWebPageUrl = null,
            supportUrl = null,
            announce = null,
            profileUpdateIntervalHours = null,
            routing = null,
            routingEnable = null,
            servedBy = null,
        )

        // 1. If replaceSubscriptionNodes throws after addSubscription, inserted subscription is rolled back.
        assertFailsWith<SubscriptionFailure> {
            saveNewSubscriptionWithNodes(
                subscription = Subscription(id = 0, mark = "DemoSub", url = "https://example.com/sub"),
                resolvedMark = "DemoSub",
                subscriptionMeta = emptyMeta,
                parsedResult = parsed,
                subscriptionDao = subDao,
                nodeDao = failingNodeDao,
                nodeRepository = NoopNodeRepo(),
            )
        }
        assertTrue(subDao.rows.value.isEmpty())

        // 2. Successful save persists subscription + nodes with assigned id.
        val okNodeDao = FailingNodeDao(failOnReplace = false)
        val newId = saveNewSubscriptionWithNodes(
            subscription = Subscription(id = 0, mark = "DemoSub", url = "https://example.com/sub"),
            resolvedMark = "DemoSub",
            subscriptionMeta = emptyMeta,
            parsedResult = parsed,
            subscriptionDao = subDao,
            nodeDao = okNodeDao,
            nodeRepository = NoopNodeRepo(),
        )
        assertEquals(1, subDao.rows.value.size)
        assertEquals(newId, okNodeDao.saved.single().subscriptionId)

        // 3. Duplicate mark against DB throws DuplicateSubscriptionMarkException without inserting.
        assertFailsWith<DuplicateSubscriptionMarkException> {
            saveNewSubscriptionWithNodes(
                subscription = Subscription(id = 0, mark = " DemoSub ", url = "https://example.com/other"),
                resolvedMark = "DemoSub",
                subscriptionMeta = emptyMeta,
                parsedResult = parsed,
                subscriptionDao = subDao,
                nodeDao = okNodeDao,
                nodeRepository = NoopNodeRepo(),
            )
        }
        assertEquals(1, subDao.rows.value.size)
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
