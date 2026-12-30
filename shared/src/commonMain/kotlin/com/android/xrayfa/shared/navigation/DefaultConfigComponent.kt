package com.android.xrayfa.shared.navigation

import com.android.xrayfa.common.core.DelayMeasurement
import com.android.xrayfa.common.core.DelayProbe
import com.android.xrayfa.common.core.XrayCore
import com.android.xrayfa.common.core.configDelayTestAllEnabled
import com.android.xrayfa.common.utils.Logger
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.canShareConfiguration
import com.android.xrayfa.model.configurationShareLink
import com.android.xrayfa.model.isJsonConfig
import com.android.xrayfa.model.isManagedXDrive
import com.android.xrayfa.model.isUnsupportedProtocol
import com.android.xrayfa.config.JsonConfigError
import com.android.xrayfa.config.JsonConfigException
import com.android.xrayfa.config.NodePreProxyException
import com.android.xrayfa.shared.config.JsonConfigEditor
import com.android.xrayfa.shared.platform.ClipboardWriter
import com.android.xrayfa.shared.vpn.prepareJsonVpn
import com.android.xrayfa.parser.ParserFactory
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.repository.SubscriptionRepository
import com.android.xrayfa.shared.config.ConfigLinkImporter
import com.android.xrayfa.shared.config.NodeEditForm
import com.android.xrayfa.shared.config.NodeEditor
import com.android.xrayfa.shared.config.NodeFormEditor
import com.android.xrayfa.shared.config.SingleLinkImportResult
import com.android.xrayfa.shared.vpn.createDelayProbe
import com.android.xrayfa.shared.vpn.measureNodeWithOptions
import com.android.xrayfa.shared.vpn.VpnStartOptionsResolver
import com.android.xrayfa.vpn.VpnController
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.value.MutableValue
import com.arkivanov.decompose.value.Value
import com.arkivanov.decompose.value.update
import com.arkivanov.essenty.lifecycle.coroutines.coroutineScope
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.coroutineScope as nestedCoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DefaultConfigComponent(
    componentContext: ComponentContext,
    private val nodeRepository: NodeRepository,
    subscriptionRepository: SubscriptionRepository,
    private val vpnController: VpnController,
    private val configLinkImporter: ConfigLinkImporter,
    private val nodeEditor: NodeEditor,
    private val nodeFormEditor: NodeFormEditor,
    private val filterLabels: ConfigFilterLabels = ConfigFilterLabels(),
    private val settingsRepository: SettingsRepository,
    xrayCore: XrayCore,
    private val parserFactory: ParserFactory,
    private val jsonEditor: JsonConfigEditor = JsonConfigEditor(nodeRepository),
    private val clipboardWriter: ClipboardWriter? = null,
    private val logger: Logger? = null,
    mainContext: CoroutineContext = Dispatchers.Main.immediate,
) : ConfigComponent,
    ComponentContext by componentContext {
    private val scope = coroutineScope(mainContext)
    private val delayProbe: DelayProbe = createDelayProbe(xrayCore, parserFactory)
    private val startOptionsResolver = VpnStartOptionsResolver(nodeRepository, subscriptionRepository, parserFactory)
    private val configMutex = kotlinx.coroutines.sync.Mutex()

    private val _state = MutableValue(ConfigState())
    override val state: Value<ConfigState> = _state

    private var completedDelays: Map<Int, Long> = emptyMap()
    private var allNodesCache: List<Node> = emptyList()
    private var nodeIdsCache: Set<Int> = emptySet()
    private var favoritesCache: List<Node> = emptyList()
    private var refreshJob: Job? = null
    private var exportShareJob: Job? = null
    private var selectedFilterId: Int = ConfigFilterIds.SUB_ALL
    private var searchQuery: String = ""

    init {
        scope.launch {
            combine(
                nodeRepository.allNodes,
                nodeRepository.favorites,
                subscriptionRepository.allSubscriptions,
            ) { allNodes, favorites, subscriptions ->
                Triple(allNodes, favorites, subscriptions)
            }.collect { (allNodes, favorites, subscriptions) ->
                allNodesCache = allNodes
                nodeIdsCache = allNodes.mapTo(hashSetOf()) { it.id }
                completedDelays = completedDelays.filterKeys { it in nodeIdsCache }
                favoritesCache = favorites
                val selectedNodeSubscriptionId = allNodes.firstOrNull { it.selected }?.subscriptionId ?: 0
                val filters = buildFilters(subscriptions)
                _state.update { current ->
                    current.copy(
                        subscriptions = subscriptions,
                        selectedNodeSubscriptionId = selectedNodeSubscriptionId,
                        filters = filters,
                        selectedFilterId = selectedFilterId,
                        searchQuery = searchQuery,
                    )
                }
                refreshNodes()
            }
        }
    }

    override fun nodeById(id: Int): Node? =
        if (id <= 0) null else allNodesCache.firstOrNull { it.id == id }

    override fun onSelectFilter(filterId: Int) {
        selectedFilterId = filterId
        refreshNodes()
    }

    override fun onSelectNode(nodeId: Int, onSelected: () -> Unit) {
        scope.launch {
            configMutex.lock()
            try {
                val candidate = nodeRepository.loadLinksById(nodeId).first() ?: return@launch
                if (candidate.isJsonConfig) withContext(Dispatchers.Default) {
                    prepareJsonVpn(candidate, settingsRepository.settingsFlow.first())
                }
                if (nodeId != nodeRepository.querySelectedNode().first()?.id) {
                    nodeRepository.clearSelection()
                    nodeRepository.updateSelectById(nodeId, selected = true)
                    vpnController.restartIfNeeded()
                }
                onSelected()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _state.update { it.copy(configError = (e as? JsonConfigException)?.reason?.name ?: "INVALID_CONFIG") }
            } finally { configMutex.unlock() }
        }
    }

    override fun onDismissConfigError() {
        _state.update { it.copy(configError = null, linkImportErrorKind = null) }
    }

    override fun onSaveJsonConfig(
        id: Int,
        name: String,
        text: String,
        inboundTag: String?,
        followAppRouting: Boolean,
        followAppDns: Boolean,
        onDone: (JsonConfigFailure?) -> Unit,
    ) {
        scope.launch {
            configMutex.lock()
            try {
                withContext(Dispatchers.Default) {
                    val isManagedXDrive = id > 0 && nodeRepository.loadLinksById(id).first()?.isManagedXDrive == true
                    val effectiveFollowAppRouting = if (isManagedXDrive) false else followAppRouting
                    val effectiveFollowAppDns = if (isManagedXDrive) true else followAppDns
                    prepareJsonVpn(
                        source = text,
                        settings = settingsRepository.settingsFlow.first(),
                        inboundTag = inboundTag,
                        followAppRouting = effectiveFollowAppRouting,
                        followAppDns = effectiveFollowAppDns,
                    )
                    jsonEditor.save(id, name, text, inboundTag, effectiveFollowAppRouting, effectiveFollowAppDns)
                }
                if (id > 0 && nodeRepository.querySelectedNode().first()?.id == id) vpnController.restartIfNeeded()
                onDone(null)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                val failure = when (e) {
                    is JsonConfigException -> JsonConfigFailure(e.reason.name, e.detail)
                    is NodePreProxyException -> JsonConfigFailure(e.reason.code)
                    else -> JsonConfigFailure("INVALID_CONFIG")
                }
                onDone(failure)
            } finally { configMutex.unlock() }
        }
    }

    override suspend fun buildEditableJsonForNode(nodeId: Int): Result<Pair<String, String>> =
        try {
            val node = nodeRepository.loadLinksById(nodeId).first()
                ?: return Result.failure(JsonConfigException(JsonConfigError.INVALID_CONFIG))
            if (node.isJsonConfig || node.isUnsupportedProtocol) {
                return Result.failure(JsonConfigException(JsonConfigError.INVALID_CONFIG))
            }
            val startOptions = startOptionsResolver.resolveNode(node)
            val json = withContext(Dispatchers.Default) {
                parserFactory.getParser(startOptions.url).buildEditableJsonTemplate(startOptions)
            }
            val baseName = node.remark?.trim()?.takeIf(String::isNotBlank)
                ?: node.address.trim().takeIf(String::isNotBlank)
                ?: node.protocolPrefix
            Result.success("$baseName (JSON)" to json)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(e)
        }

    override fun onToggleFavorite(
        nodeId: Int,
        favorite: Boolean,
    ) {
        scope.launch {
            nodeRepository.updateFavoriteById(nodeId, favorite)
        }
    }

    override fun onImportFromClipboard() {
        scope.launch {
            _state.update { it.copy(linkImportErrorKind = null) }
            try {
                val result = configLinkImporter.importFromClipboard()
                if (result.strippedAllowInsecureCount > 0) {
                    _state.update {
                        it.copy(
                            allowInsecureStrippedCount =
                                it.allowInsecureStrippedCount + result.strippedAllowInsecureCount,
                        )
                    }
                }
                if (result.parseFailed) {
                    _state.update { it.copy(linkImportErrorKind = LinkImportErrorKind.InvalidLink) }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _state.update { it.copy(linkImportErrorKind = LinkImportErrorKind.InvalidLink) }
            }
        }
    }

    override fun onImportFromQr(link: String) {
        scope.launch {
            _state.update { it.copy(linkImportErrorKind = null) }
            when (val result = configLinkImporter.importSingleLink(link)) {
                is SingleLinkImportResult.Imported -> {
                    if (result.strippedAllowInsecure) {
                        _state.update {
                            it.copy(allowInsecureStrippedCount = it.allowInsecureStrippedCount + 1)
                        }
                    }
                }
                SingleLinkImportResult.MismatchedSubscription -> {
                    logger?.i(
                        TAG,
                        "Node QR scan rejected: entryMode=node, failureReason=mismatched_subscription, payloadBytes=${link.encodeToByteArray().size}",
                    )
                    _state.update { it.copy(linkImportErrorKind = LinkImportErrorKind.MismatchedSubscription) }
                }
                SingleLinkImportResult.UnsupportedScheme -> {
                    logger?.i(
                        TAG,
                        "Node QR scan rejected: entryMode=node, failureReason=unsupported_scheme, payloadBytes=${link.encodeToByteArray().size}",
                    )
                    _state.update { it.copy(linkImportErrorKind = LinkImportErrorKind.UnsupportedScheme) }
                }
                SingleLinkImportResult.ParseFailed -> {
                    logger?.i(
                        TAG,
                        "Node QR scan rejected: entryMode=node, failureReason=invalid_link, payloadBytes=${link.encodeToByteArray().size}",
                    )
                    _state.update { it.copy(linkImportErrorKind = LinkImportErrorKind.InvalidLink) }
                }
            }
        }
    }

    override fun onExportShareLink(
        nodeId: Int,
        expectedLink: String,
        onDone: () -> Unit,
    ) {
        if (exportShareJob?.isActive == true) return
        exportShareJob = scope.launch {
            try {
                if (nodeId > 0 && expectedLink.isNotBlank()) {
                    val node = nodeRepository.loadLinksById(nodeId).first()
                    if (node != null && node.canShareConfiguration && node.configurationShareLink() == expectedLink) {
                        clipboardWriter?.writeText(expectedLink, sensitive = true)
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                logger?.e(TAG, "Node share export failed: errorType=${e::class.simpleName}")
            } finally {
                exportShareJob = null
                onDone()
            }
        }
    }

    override fun onDismissAllowInsecureNotice() {
        _state.update { it.copy(allowInsecureStrippedCount = 0) }
    }

    override fun onSaveNodeEdit(
        nodeId: Int,
        form: NodeEditForm,
        onDone: (Boolean) -> Unit,
    ) {
        scope.launch {
            configMutex.lock()
            try {
                val success = nodeFormEditor.saveForm(nodeId, form)
                if (!success) _state.update { it.copy(configError = nodeFormEditor.lastSaveError ?: "INVALID_CONFIG") }
                onDone(success)
            } finally { configMutex.unlock() }
        }
    }

    override fun onShowDeleteNode(node: Node) {
        _state.update {
            it.copy(deleteTarget = node)
        }
    }

    override fun onDismissDeleteNode() {
        _state.update {
            it.copy(deleteTarget = null)
        }
    }

    override fun onConfirmDeleteNode() {
        val nodeId = _state.value.deleteTarget?.id ?: return
        scope.launch {
            configMutex.lock()
            try { nodeEditor.deleteNode(nodeId) } finally { configMutex.unlock() }
            _state.update {
                it.copy(deleteTarget = null)
            }
        }
    }

    override fun onShowDeleteAll() {
        _state.update { it.copy(pendingDeleteAll = true) }
    }

    override fun onDismissDeleteAll() {
        _state.update { it.copy(pendingDeleteAll = false) }
    }

    override fun onConfirmDeleteAll() {
        scope.launch {
            configMutex.lock()
            try {
                val selectedJson = nodeRepository.querySelectedNode().first()?.isJsonConfig == true
                nodeRepository.deleteAllNodes()
                if (selectedJson) {
                    vpnController.clearPendingConfig()
                    vpnController.disconnect()
                }
            } finally { configMutex.unlock() }
            _state.update { it.copy(pendingDeleteAll = false) }
        }
    }

    override fun onSearch(query: String) {
        searchQuery = query
        _state.update { it.copy(searchQuery = query) }
        refreshNodes()
    }

    override fun onSetSortByDelay(enabled: Boolean) {
        if (_state.value.sortByDelay == enabled) return
        _state.update { it.copy(sortByDelay = enabled) }
        refreshNodes()
    }

    override fun onTestAllDelays() {
        if (!configDelayTestAllEnabled(_state.value.testingAll)) return
        // Set synchronously so rapid taps cannot start overlapping test batches.
        _state.update { it.copy(testingAll = true) }
        val nodes = _state.value.nodes.filterNot { it.isJsonConfig || it.isUnsupportedProtocol }
        scope.launch {
            try {
                val testUrl = settingsRepository.settingsFlow.first().delayTestUrl
                nestedCoroutineScope {
                    // Workers share this iterator only on the UI dispatcher. No coroutine per node.
                    val pending = nodes.iterator()
                    repeat(minOf(CONFIG_DELAY_CONCURRENCY, nodes.size)) {
                        launch {
                            while (pending.hasNext()) {
                                val node = pending.next()
                                _state.update {
                                    it.copy(nodeDelayMap = it.nodeDelayMap + (node.id to DelayMeasurement.TESTING_SENTINEL))
                                }
                                val delay = withContext(Dispatchers.IO) {
                                    delayProbe.measureNodeWithOptions(node, testUrl, startOptionsResolver)
                                }
                                // A subscription refresh may have removed this node while testing.
                                if (node.id in nodeIdsCache) {
                                    _state.update { it.copy(nodeDelayMap = it.nodeDelayMap + (node.id to delay)) }
                                }
                            }
                        }
                    }
                }
            } finally {
                completedDelays = _state.value.nodeDelayMap.filter { (id, value) -> id in nodeIdsCache && value != DelayMeasurement.TESTING_SENTINEL }
                _state.update { it.copy(testingAll = false, nodeDelayMap = completedDelays) }
                refreshNodes()
            }
        }
    }

    private fun refreshNodes() {
        refreshJob?.cancel()
        // Snapshot on the UI thread; repository emissions keep these caches current.
        val allNodes = allNodesCache
        val favorites = favoritesCache
        val filterId = selectedFilterId
        val query = searchQuery
        val sortByDelay = _state.value.sortByDelay
        val delays = completedDelays
        refreshJob = scope.launch {
            val nodes = withContext(Dispatchers.Default) {
                filterNodes(allNodes, favorites, filterId, query, sortByDelay, delays)
            }
            _state.update { current ->
                current.copy(nodes = nodes, selectedFilterId = filterId, searchQuery = query)
            }
        }
    }

    private fun buildFilters(subscriptions: List<com.android.xrayfa.model.Subscription>): List<ConfigFilterOption> {
        val filters = mutableListOf<ConfigFilterOption>()
        if (subscriptions.isNotEmpty()) {
            filters.add(ConfigFilterOption(ConfigFilterIds.SUB_MANUAL, filterLabels.manualLabel))
        }
        filters.add(ConfigFilterOption(ConfigFilterIds.SUB_ALL, filterLabels.allLabel))
        filters.add(ConfigFilterOption(ConfigFilterIds.SUB_FAVORITE, filterLabels.favoriteLabel))
        subscriptions.forEach { subscription ->
            filters.add(ConfigFilterOption(subscription.id, subscription.mark.orEmpty()))
        }
        return filters
    }

    private fun filterNodes(
        allNodes: List<com.android.xrayfa.model.Node>,
        favorites: List<com.android.xrayfa.model.Node>,
        filterId: Int,
        query: String,
        sortByDelay: Boolean,
        delays: Map<Int, Long>,
    ): List<com.android.xrayfa.model.Node> {
        val filtered =
            when (filterId) {
                ConfigFilterIds.SUB_ALL -> allNodes
                ConfigFilterIds.SUB_FAVORITE -> favorites
                else -> allNodes.filter { it.subscriptionId == filterId }
            }
        val reversed = filtered.reversed()
        val matching = if (query.isBlank()) reversed else reversed.filter { node ->
            node.remark?.contains(query, ignoreCase = true) == true ||
                node.url.contains(query, ignoreCase = true)
        }
        return if (sortByDelay) sortNodesByDelay(matching, delays) else matching
    }

    private companion object {
        const val TAG = "DefaultConfigComponent"
        const val CONFIG_DELAY_CONCURRENCY = 32
    }
}

/** Localized filter chip labels (Android passes stringResource values). */
data class ConfigFilterLabels(
    val manualLabel: String = "Manual",
    val allLabel: String = "All",
    val favoriteLabel: String = "Favorite",
)
