package com.android.xrayfa.viewmodel

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.android.xrayfa.common.utils.ShareLinkCleaner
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.android.xrayfa.common.utils.UrlCodec
import kotlin.jvm.java
import androidx.core.net.toUri
import android.widget.Toast
import com.android.xrayfa.BuildConfig
import com.android.xrayfa.R
import kotlinx.coroutines.withContext

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.android.xrayfa.repository.SubscriptionRepository
import com.android.xrayfa.shared.vpn.VpnStartOptionsResolver
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.model.BugReportData
import com.android.xrayfa.ui.navigation.NavigateDestination
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay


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

    private val _bugReportDialog = MutableStateFlow(false)
    val bugReportDialog: StateFlow<Boolean> = _bugReportDialog.asStateFlow()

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

    private val _logList = MutableStateFlow<List<String>>(emptyList())
    val logList = _logList.asStateFlow()

    private val _isLogcatRecording = MutableStateFlow(false)
    val isLogcatRecording = _isLogcatRecording.asStateFlow()

    private val _logcatDuration = MutableStateFlow(30L) // default 30s
    val logcatDuration = _logcatDuration.asStateFlow()

    private val _logcatCountdown = MutableStateFlow(0L)
    val logcatCountdown = _logcatCountdown.asStateFlow()

    private var logcatJob: Job? = null
    private var logcatProcess: Process? = null

    // Pre-compiled regex for log sanitization
    private val ipv4Pattern = Regex("\\b(?:[0-9]{1,3}\\.){3}[0-9]{1,3}\\b")
    private val ipv6Pattern = Regex("\\b(?:[A-Fa-f0-9]{1,4}:){7}[A-Fa-f0-9]{1,4}\\b")
    private val uuidPattern = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

    // Enhanced pattern for JSON and connection info:
    // Matches keys like "address", "pass", "user", "publicKey", "serverName", "id", "host", etc.
    // Handles both quoted ("key":"value") and unquoted (key: value) formats.
    private val sensitivePattern = Regex("(?i)\"?(address|pass|user|id|publicKey|serverName|host|dest|connecting to|vnext|servers)\"?[\\s:]+[\"\\[\\s]*([^\"\\s,\\]{}]+)[\"\\s]*", RegexOption.IGNORE_CASE)

    private fun sanitizeLog(line: String): String {
        var sanitized = line

        // 1. Mask Sensitive Key-Value pairs (especially for JSON config dumps)
        sanitized = sensitivePattern.replace(sanitized) { match ->
            val key = match.groupValues[1]
            val value = match.groupValues[2]

            // Whitelist for common local/system values
            if (value == "127.0.0.1" || value == "0.0.0.0" || value == "localhost" || 
                value.startsWith("com.android.xrayfa") || value.startsWith("android.") ||
                key.lowercase() == "vnext" // keep the key but value will be handled by nested patterns if needed
            ) {
                match.value
            } else {
                // Reconstruct the masked part preserving quotes if possible
                match.value.replace(value, "***.***.***")
            }
        }

        // 2. Mask IPv4 (excluding localhost) - catch any IP missed by key-value matching
        sanitized = ipv4Pattern.replace(sanitized) { match ->
            if (match.value == "127.0.0.1" || match.value == "0.0.0.0") match.value 
            else "***.***.***.***"
        }
        // 3. Mask IPv6
        sanitized = ipv6Pattern.replace(sanitized) { match ->
            if (match.value == "0:0:0:0:0:0:0:1" || match.value == "::1") match.value 
            else "****:****:****:****:****:****:****:****"
        }
        // 4. Mask UUIDs (Xray keys)
        sanitized = uuidPattern.replace(sanitized, "[REDACTED-UUID]")

        return sanitized
    }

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

        val clipboardText  = getConfigFromClipboard(context)
        if (clipboardText.isBlank()) {
            return
        }
        Log.i(TAG, "addV2rayConfigFromClipboard: $clipboardText")
        // Split the text by comma or any whitespace (including spaces and newlines).
        // The Regex "[,\s]+" matches one or more commas or whitespace characters.
        // The filter function removes any empty strings from the resulting list.
        val urls = clipboardText.split(Regex("[,\\s]+")).filter { it.isNotBlank() }
        // Iterate through the valid links and add them individually
        for (url in urls) {
            Log.i(TAG, "addXrayConfigFromClipboard processing link: $url")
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
                    Log.i(TAG, "addLink: $input")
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

    fun showBugReportDialog() {
        _bugReportDialog.value = true
    }

    fun hideBugReportDialog() {
        _bugReportDialog.value = false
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
     * Logcat
     */
    fun startLogcatRecording(context: Context) {
        if (_isLogcatRecording.value) return
        _isLogcatRecording.value = true
        _logList.value = emptyList()

        logcatJob = viewModelScope.launch(Dispatchers.IO) {
            val currentLogs = mutableListOf<String>()
            var lastUpdate = System.currentTimeMillis()

            try {
                val packageName = "com.android.xrayfa"
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val runningProcesses = am.runningAppProcesses
                var targetPid: Int? = null
                if (runningProcesses != null) {
                    for (processInfo in runningProcesses) {
                        if (processInfo.processName == packageName) {
                            targetPid = processInfo.pid
                            break
                        }
                    }
                }

                val lst = mutableListOf("logcat", "-v", "time")
                if (targetPid != null) {
                    lst.add("--pid")
                    lst.add(targetPid.toString())
                }
                // Removed restrictive tag filtering (-s) to ensure all app logs are captured
                
                val process = Runtime.getRuntime().exec(lst.toTypedArray())
                logcatProcess = process
                val reader = process.inputStream.bufferedReader()

                val duration = _logcatDuration.value
                var timerJob: Job? = null
                if (duration > 0) {
                    timerJob = launch {
                        for (i in duration downTo 1) {
                            _logcatCountdown.value = i
                            delay(1000)
                        }
                        stopLogcatRecording()
                    }
                }

                try {
                    reader.useLines { lines ->
                        lines.forEach { line ->
                            val sanitizedLine = sanitizeLog(line)
                            currentLogs.add(sanitizedLine)
                            if (currentLogs.size > 2000) currentLogs.removeAt(0)
                            
                            // Batch updates every 500ms to save CPU/UI
                            val now = System.currentTimeMillis()
                            if (now - lastUpdate > 500) {
                                val batch = currentLogs.toList()
                                withContext(Dispatchers.Main) {
                                    _logList.value = batch
                                }
                                lastUpdate = now
                            }
                        }
                    }
                } catch (e: Exception) {
                    // Stream closed
                } finally {
                    timerJob?.cancel()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Logcat recording error: ${e.message}")
            } finally {
                withContext(Dispatchers.Main) {
                    _logList.value = currentLogs.toList()
                    _isLogcatRecording.value = false
                    _logcatCountdown.value = 0
                    logcatProcess?.destroy()
                    logcatProcess = null
                }
            }
        }
    }

    fun stopLogcatRecording() {
        _isLogcatRecording.value = false
        logcatProcess?.destroy()
        logcatProcess = null
        logcatJob?.cancel()
        logcatJob = null
    }

    fun setLogcatDuration(duration: Long) {
        _logcatDuration.value = duration
    }

    override fun onCleared() {
        super.onCleared()
        stopLogcatRecording()
    }

    fun exportLogcatToClipboard(context: Context) {
        val log = _logList.value.joinToString(separator = "\n")
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("log",log)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, context.getString(R.string.copied), Toast.LENGTH_SHORT).show()
    }

    fun setPaddingRoute(navigation: NavigateDestination?) {
        _pendingRoute.value = navigation
    }

    /**
     * @description: Bug report function
     * @param context context from Activity or Application
     */
    fun bugReport(context: Context) {
        showBugReportDialog()
    }

    fun submitBugReport(context: Context, data: BugReportData) {
        hideBugReportDialog()
        val appVersion = BuildConfig.VERSION_NAME
        val androidVersion = Build.VERSION.RELEASE
        val deviceModel = Build.MODEL

        val issueBody = """
        ### [${context.getString(R.string.bug_report_header)}] ${data.title}
        
        **${context.getString(R.string.bug_report_desc_label)}:**
        ${data.description}
        
        **${context.getString(R.string.bug_report_expected_label)}:**
        ${data.expectedBehavior}
        
        **${context.getString(R.string.bug_report_actual_label)}:**
        ${data.actualBehavior}
        
        **Environment:**
        - **App Version:** $appVersion
        - **Android Version:** $androidVersion
        - **Device Model:** $deviceModel
        """.trimIndent()

        try {
            val encodedBody = UrlCodec.encode(issueBody)
            val repoUrl = "https://github.com/Q7DF1/XrayFA/issues/new"
            val fullUrl = "$repoUrl?title=[Bug]%20${UrlCodec.encode(data.title)}&body=$encodedBody&labels=bug"
            val intent = Intent(Intent.ACTION_VIEW, fullUrl.toUri())
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            Log.d(TAG, "submitBugReport: start GitHub")
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Error opening GitHub", Toast.LENGTH_SHORT).show()
        }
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
