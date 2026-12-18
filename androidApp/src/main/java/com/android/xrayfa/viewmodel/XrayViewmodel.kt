package com.android.xrayfa.viewmodel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.android.xrayfa.common.utils.ShareLinkCleaner
import com.android.xrayfa.core.AndroidLogExporter
import com.android.xrayfa.core.AndroidLogcatController
import com.android.xrayfa.core.LogCaptureEvent
import com.android.xrayfa.dto.ParseLinkInput
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.configurationShareLink
import com.android.xrayfa.model.canShareConfiguration
import com.android.xrayfa.model.protocol.protocolsPrefix
import com.android.xrayfa.parser.ParserFactory
import com.android.xrayfa.common.core.XrayCore
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.parser.SubscriptionParser
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.vpn.VpnController
import com.android.xrayfa.vpn.isConnected
import com.android.xrayfa.utils.BarcodeUtils
import com.android.xrayfa.utils.ShareQrMatrixEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import android.widget.Toast
import com.android.xrayfa.R
import com.android.xrayfa.shared.ui.settings.LogCaptureUiState
import com.android.xrayfa.shared.ui.settings.LogEntryItem
import kotlinx.coroutines.withContext

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.android.xrayfa.repository.SubscriptionRepository
import com.android.xrayfa.shared.vpn.VpnStartOptionsResolver
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.ui.navigation.NavigateDestination
import kotlinx.coroutines.CompletableDeferred


class XrayViewmodel(
    private val repository: NodeRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val vpnController: VpnController,
    private val xrayCore: XrayCore,
    private val settingsRepository: SettingsRepository,
    private val parserFactory: ParserFactory,
    private val subscriptionParser: SubscriptionParser
): ViewModel(){

    private val startOptionsResolver = VpnStartOptionsResolver(repository, subscriptionRepository, parserFactory)

    companion object {
        const val TAG = "XrayViewmodel"
        const val EXTRA_URL = "com.android.xrayFA.EXTRA_URL"
        const val EXTRA_PRE_URL = "com.android.xrayFA.EXTRA_PRE_URL"
        const val EXTRA_NEXT_URL = "com.android.xrayFA.EXTRA_NEXT_URL"

        @Deprecated("parse url instead")
        const val EXTRA_PROTOCOL = "com.android.xrayFA.EXTRA_PROTOCOL"
        const val DELETE_ALL = -2
        const val DELETE_NONE = -1

        const val SUB_ALL = 0
        const val SUB_MANUAL = -1
        const val FAVORITE = -2
    }


    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedSubscriptionId = MutableStateFlow(SUB_ALL)
    val selectedSubscriptionId: StateFlow<Int> = _selectedSubscriptionId.asStateFlow()

    private val _pendingRoute: MutableStateFlow<NavigateDestination?> = MutableStateFlow(null)
    val pendingRoute = _pendingRoute.asStateFlow()

    private var measureSingleJob: Job? = null
    private var measureAllJob: Job? = null
    val subscriptions: StateFlow<List<Subscription>> = subscriptionRepository.allSubscriptions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val nodes: StateFlow<List<Node>> = combine(
        repository.allNodes,
        _searchQuery,
        _selectedSubscriptionId,
        repository.favorites
    ) { allNodes, query, subId,favorites ->
        val filteredBySub = if (subId == SUB_ALL) {
            allNodes
        } else if (subId == FAVORITE) {
            favorites
        } else allNodes.filter { it.subscriptionId == subId }

        if (query.isBlank()) {
            filteredBySub.reversed()
        } else {
            filteredBySub.reversed().filter { node ->
                node.remark?.contains(query, ignoreCase = true)?: false ||
                        node.url.contains(query, ignoreCase = true)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val queryNodes: StateFlow<List<Node>> = combine(
        repository.allNodes,
        _searchQuery,
        _selectedSubscriptionId
    ) { allNodes, query, subId ->
        if (!query.isBlank()) {
            val filteredBySub = if (subId == SUB_ALL) {
                allNodes
            } else {
                allNodes.filter { it.subscriptionId == subId }
            }
            filteredBySub.reversed().filter { node ->
                node.remark?.contains(query, ignoreCase = true)?: false ||
                        node.url.contains(query, ignoreCase = true)
            }
        } else emptyList()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allNodes: MutableList<Node> = mutableListOf()

    private val _upSpeed = MutableStateFlow(0.0)
    val upSpeed: StateFlow<Double> = _upSpeed.asStateFlow()

    private val _delay = MutableStateFlow(0L)
    val delay = _delay.asStateFlow()

    private val _testing = MutableStateFlow(false)
    val testing = _testing.asStateFlow()

    private val _downSpeed = MutableStateFlow(0.0)
    val downSpeed: StateFlow<Double> = _downSpeed.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(vpnController.state.value.isConnected)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _qrcodeBitmap = MutableStateFlow<Bitmap?>(null)
    val qrBitmap: StateFlow<Bitmap?> = _qrcodeBitmap.asStateFlow()

    private val _deleteDialog = MutableStateFlow(false)
    val deleteDialog: StateFlow<Boolean> = _deleteDialog.asStateFlow()

    private val _showNavigationBar = MutableStateFlow(true)
    val showNavigationBar  = _showNavigationBar.asStateFlow()

    private val _notConfig = MutableStateFlow(false)
    val notConfig = _notConfig.asStateFlow()
    var deleteLinkId = DELETE_NONE

    private val _nodeDelayMap = MutableStateFlow<Map<Int, Long>>(emptyMap())
    val nodeDelayMap = _nodeDelayMap.asStateFlow()

    private val _isTestingAll = MutableStateFlow(false)
    val isTestingAll = _isTestingAll.asStateFlow()

    private val mapMutex = Mutex()
    private suspend fun updateNodeDelay(nodeId: Int, delay: Long) {
        mapMutex.withLock {
            val current = _nodeDelayMap.value.toMutableMap()
            current[nodeId] = delay
            _nodeDelayMap.value = current
        }
    }

    private val logcatController = AndroidLogcatController(viewModelScope)
    val logEntries: StateFlow<List<LogEntryItem>> = logcatController.entries
    val logCaptureState: StateFlow<LogCaptureUiState> = logcatController.captureState
    val logcatDuration: StateFlow<Long> = logcatController.durationSeconds
    val logCaptureEvents: SharedFlow<LogCaptureEvent> = logcatController.events

    private val _isExportingLog = MutableStateFlow(false)
    val isExportingLog: StateFlow<Boolean> = _isExportingLog.asStateFlow()

    private var pendingSavePayload: String? = null

    private var shareUrl = ""
    private var shareNodeId: Int? = null
    private var shareJob: Job? = null


    init {

        viewModelScope.launch {
            xrayCore.trafficFlow.collect { pair ->
                _upSpeed.value = pair.first
                _downSpeed.value = pair.second
            }
        }
        viewModelScope.launch {
            vpnController.state.collect { state ->
                _isServiceRunning.value = state.isConnected
            }
        }
    }


    suspend fun onSearch(query: String) {
        _searchQuery.value = query
    }

    fun selectSubscription(id: Int) {
        _selectedSubscriptionId.value = id
    }


    fun getConfigFromClipboard(context: Context):String {
        val clipboard =
            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

        val clipData = clipboard.primaryClip

        return if (clipData != null && clipData.itemCount > 0) {
            clipData.getItemAt(0).coerceToText(context).toString()
        }else {
            ""
        }
    }

    fun addXrayConfigFromClipboard(context: Context) {

        val clipboardText = getConfigFromClipboard(context)
        if (clipboardText.isBlank()) {
            return
        }
        val urls = clipboardText.split(Regex("[,\\s]+")).filter { it.isNotBlank() }
        Log.i(TAG, "addXrayConfigFromClipboard: importing ${urls.size} candidate link(s)")
        for (url in urls) {
            addLink(url)
        }

    }


    fun startXrayService(context: Context) {
        viewModelScope.launch {
            if (isServiceRunning()) return@launch
            try {
                vpnController.connect()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e(TAG, "Shortcut service start failed", e)
                Toast.makeText(context, R.string.core_start_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun stopXrayService(context: Context) {
        vpnController.disconnect()
    }


    fun isServiceRunning(): Boolean {
        return vpnController.state.value.isConnected
    }



    //link

    fun getAllLinks(): Flow<List<Node>> {
        return repository.allNodes
    }

    fun addLink(link: String) {
        // pre parse
        viewModelScope.launch {
            val trimmed = link.trim()
            val protocolPrefix = trimmed.substringBefore("://").lowercase()
            Log.i(TAG, "addLink: ${protocolPrefix}")
            if (protocolsPrefix.contains(protocolPrefix)) {
                val sanitized = ShareLinkCleaner.stripLegacyAllowInsecure(trimmed)
                val input = ParseLinkInput(
                    protocolPrefix = protocolPrefix,
                    content = sanitized.url,
                    subscriptionId = SUB_MANUAL,
                )
                val node = parserFactory.getParser(sanitized.url).preParse(input)
                viewModelScope.launch {
                    repository.addNode(node)
                }
            }else {
                //TODO
            }
        }
    }

    fun updateLinkById(id: Int, selected: Boolean) {
        viewModelScope.launch {
            repository.updateSelectById(id,selected)
        }
    }

    fun updateFavoriteById(id: Int, favorite: Boolean) {
        viewModelScope.launch {
            repository.updateFavoriteById(id, favorite)
        }
    }

    fun getSelectedNode(): Flow<Node?> {
        return repository.querySelectedNode()
    }



    fun setSelectedNode(id: Int) {
        viewModelScope.launch {
            if (id == repository.querySelectedNode().first()?.id) return@launch
            repository.clearSelection()
            repository.updateSelectById(id,true)
            onConfigChanged()
        }
    }

    suspend fun onConfigChanged() {
        vpnController.restartIfNeeded()
    }


    fun deleteNode(id: Int) = if (id == DELETE_ALL) deleteAllNodes() else deleteNodeById(id)

    fun deleteNodeById(id: Int) {
        viewModelScope.launch {
            repository.deleteLinkById(id)
        }
    }

    fun deleteAllNodes() {
        viewModelScope.launch {
            repository.deleteAllNodes()
        }
    }




    //barcode
    fun generateQRCode(id: Int) {
        dismissDialog()
        shareNodeId = id
        shareJob = viewModelScope.launch {
            val node = repository.loadLinksById(id).first() ?: return@launch
            if (!node.canShareConfiguration || shareNodeId != id) return@launch
            shareUrl = node.configurationShareLink() ?: return@launch
            val bitmap = withContext(Dispatchers.Default) {
                runCatching {
                    BarcodeUtils.createBitmap(ShareQrMatrixEncoder.encode(shareUrl))
                }.getOrNull()
            }
            _qrcodeBitmap.value = bitmap
        }
    }
    //export clipboard
    fun exportConfigToClipboard(context: Context, onDone: () -> Unit = {}) {
        val id = shareNodeId ?: return
        val url = shareUrl.takeIf(String::isNotEmpty) ?: return
        viewModelScope.launch {
            // Recheck persistence at export time; a previously opened dialog is not authorization
            // to export a record that was deleted, changed, or replaced with a JSON profile.
            val node = repository.loadLinksById(id).first()
            if (shareNodeId != id || shareUrl != url) return@launch
            if (node == null || !node.canShareConfiguration || node.configurationShareLink() != url) {
                dismissDialog()
                onDone()
                return@launch
            }
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("label", url))
            dismissDialog()
            onDone()
        }
    }

    //delete dialog
    fun showDeleteDialog(id: Int = DELETE_ALL) {
        _deleteDialog.value = true
        deleteLinkId = id
    }


    fun hideDeleteDialog() {
        _deleteDialog.value = false
        deleteLinkId = DELETE_NONE
    }

    fun showNavigationBar() {
        _showNavigationBar.value = true
    }

    fun hideNavigationBar() {
        _showNavigationBar.value = false
    }

    fun deleteNodeFromDialog() {
        deleteNode(id = deleteLinkId)
        hideDeleteDialog()
    }

    fun dismissDialog() {
        shareJob?.cancel()
        shareJob = null
        shareNodeId = null
        shareUrl = ""
        _qrcodeBitmap.value = null
    }

    fun measureDelay(context: Context) {
        if (!isServiceRunning()) return
        
        measureSingleJob?.cancel()
        _testing.value = true
        _delay.value = -1L // Reset display
        
        measureSingleJob = viewModelScope.launch {
            val url = settingsRepository.settingsFlow.first().delayTestUrl
            val resultDeferred = CompletableDeferred<Long>()

            // 1. Start the actual test job
            val testJob = launch(Dispatchers.IO) {
                val res = try { xrayCore.measureDelaySync(url) } catch (e: Exception) { -1L }
                resultDeferred.complete(res)
            }

            // 2. Start the 5s timer job
            val timeoutJob = launch {
                delay(5000L)
                resultDeferred.complete(-2L) // Force timeout result
            }

            // 3. Wait for the winner (first one to call complete())
            val finalResult = resultDeferred.await()
            
            // Clean up both jobs
            timeoutJob.cancel()
            testJob.cancel()

            _testing.value = false
            _delay.value = if (finalResult <= 0L) -2L else finalResult
            
            // Sync current node delay to map if we're testing current
            getSelectedNode().first()?.let { node ->
                updateNodeDelay(node.id, _delay.value)
            }
        }
    }

    fun measureAllNodesDelay(context: Context) {
        if (_isTestingAll.value) return
        
        measureAllJob?.cancel()
        _isTestingAll.value = true
        
        measureAllJob = viewModelScope.launch(Dispatchers.IO) {
            val url = settingsRepository.settingsFlow.first().delayTestUrl
            val nodeList = nodes.value
            
            // Limit concurrency to 32 to avoid exhausting resources
            val semaphore = Semaphore(32)
            
            val jobs = nodeList.filterNot { it.protocolPrefix == com.android.xrayfa.model.JSON_CONFIG_PREFIX }.map { node ->
                launch {
                    semaphore.withPermit {
                        // Set to -1 to show testing status in UI
                        updateNodeDelay(node.id, -1L)
                        
                        val delay = try {
                            val config = parserFactory.getParser(node.url).parse(startOptionsResolver.resolveNode(node))
                            val res = xrayCore.measureOutboundDelay(config, url)
                            if (res <= 0L) -2L else res
                        } catch (e: Exception) {
                            -2L
                        }
                        
                        updateNodeDelay(node.id, delay)
                    }
                }
            }
            
            // Wait for all tests to finish
            jobs.forEach { it.join() }
            _isTestingAll.value = false
        }
    }

    /**
     * Logcat capture & file export
     */
    fun captureRecentLogs() {
        logcatController.captureRecent()
    }

    fun startLogcatRecording() {
        logcatController.startRecording()
    }

    fun stopLogcatRecording() {
        logcatController.stopRecording()
    }

    fun setLogcatDuration(duration: Long) {
        logcatController.setDurationSeconds(duration)
    }

    fun clearLogs() {
        logcatController.clear()
    }

    fun stageSaveLogPayload(payload: String) {
        pendingSavePayload = payload
    }

    fun commitSaveLogToUri(
        context: Context,
        uri: Uri?,
        onComplete: (Boolean?) -> Unit,
    ) {
        val payload = pendingSavePayload
        pendingSavePayload = null
        if (uri == null || payload == null) {
            onComplete(null)
            return
        }
        val appContext = context.applicationContext
        viewModelScope.launch {
            _isExportingLog.value = true
            val ok =
                try {
                    withContext(Dispatchers.IO + NonCancellable) {
                        AndroidLogExporter.saveToUri(appContext, uri, payload)
                    }
                } finally {
                    _isExportingLog.value = false
                }
            onComplete(ok)
        }
    }

    fun shareLogFile(
        context: Context,
        fileName: String,
        payload: String,
        chooserTitle: String,
        onFailed: () -> Unit,
    ) {
        if (_isExportingLog.value) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            _isExportingLog.value = true
            try {
                val file = withContext(Dispatchers.IO + NonCancellable) {
                    AndroidLogExporter.writeSharedLogFile(appContext, fileName, payload)
                }
                if (file == null || !AndroidLogExporter.launchShareSheet(context, file, chooserTitle)) {
                    onFailed()
                }
            } finally {
                _isExportingLog.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        logcatController.close()
    }

    fun setPaddingRoute(navigation: NavigateDestination?) {
        _pendingRoute.value = navigation
    }
}

class XrayViewmodelFactory(
    private val repository: NodeRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val vpnController: VpnController,
    private val xrayCore: XrayCore,
    private val settingsRepository: SettingsRepository,
    private val parserFactory: ParserFactory,
    private val subscriptionParser: SubscriptionParser
): ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(XrayViewmodel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return XrayViewmodel(
                repository,
                subscriptionRepository,
                vpnController,
                xrayCore,
                settingsRepository,
                parserFactory,
                subscriptionParser
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
