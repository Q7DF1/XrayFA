package com.android.xrayfa.core

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import android.widget.Toast
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.android.xrayfa.MainActivity
import com.android.xrayfa.MainActivity.Companion.ACTION_START_SERVICE
import com.android.xrayfa.MainActivity.Companion.ACTION_STOP_SERVICE
import com.android.xrayfa.R
import com.android.xrayfa.common.core.XrayCore
import com.android.xrayfa.common.core.CoreStartOptions
import com.android.xrayfa.common.core.StartupFailureKind
import com.android.xrayfa.common.core.StartupStage
import com.android.xrayfa.common.core.VpnStartupFailure
import com.android.xrayfa.common.core.VpnStartupStateStore
import com.android.xrayfa.common.core.classifyStartupFailure
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.common.routing.VpnAppRoutingPlan
import com.android.xrayfa.common.routing.resolveVpnAppRoutingPlan
import com.android.xrayfa.datastore.SettingsState
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.model.isJsonConfig
import com.android.xrayfa.shared.vpn.VpnStartOptionsResolver
import com.android.xrayfa.shared.vpn.prepareJsonVpn
import com.android.xrayfa.config.JsonVpnConfig
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.core.StartOptions.Companion.EXTRA_START_OPTIONS
import com.android.xrayfa.helper.NotificationHelper
import xrayfa.tun2socks.utils.NetPreferences
import xrayfa.tun2socks.Tun2SocksService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.withLock
@SuppressLint("VpnServicePolicy")
class XrayBaseService constructor(
    private val tun2SocksService: Tun2SocksService,
    private val xrayCore: XrayCore,
    private val settingsRepo: SettingsRepository,
    private val notificationHelper: NotificationHelper,
    private val nodeRepository: NodeRepository,
    private val startupStateStore: VpnStartupStateStore,
    private val startOptionsResolver: VpnStartOptionsResolver,
): VpnService(){

    companion object {

        const val TAG = "XrayBaseService"

        const val CONNECT = "connect"

        const val DISCONNECT = "disconnect"

        const val RESTART = "restart"
        const val EXTRA_START_ATTEMPT = "xrayfa.startup.attempt"

        private val _statusFlow = MutableStateFlow(false)
        val statusFlow = _statusFlow.asStateFlow()
        private val _activeSession = MutableStateFlow<ActiveVpnSession?>(null)
        val activeSession = _activeSession.asStateFlow()


        fun updateStatus(isRunning: Boolean) {
            _statusFlow.tryEmit(isRunning)
            if (!isRunning) _activeSession.tryEmit(null)
        }
    }

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Default + serviceJob)
    private val connectionMutex = kotlinx.coroutines.sync.Mutex()

    var tunFd: ParcelFileDescriptor? = null


    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {

        val action = intent?.action
        return when(action) {
            DISCONNECT -> {
                Log.i(TAG, "onStartCommand: stop...")
                serviceScope.launch {
                    connectionMutex.withLock {
                        // Stop rendering before core teardown emits its final traffic/session updates.
                        notificationHelper.hideNotification(this@XrayBaseService)
                        stopXrayCoreService()
                        updateStatus(false)
                        updateToggleShortcut(false)
                        stopSelf()
                    }
                }

                START_NOT_STICKY
            }
            CONNECT -> {
                Log.i(TAG, "onStartCommand: start...")
                val options = if (Build.VERSION.SDK_INT > Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_START_OPTIONS,
                        StartOptions::class.java)
                } else {
                    intent.getParcelableExtra<StartOptions>(EXTRA_START_OPTIONS)
                }

                val attemptId = intent.getLongExtra(EXTRA_START_ATTEMPT, 0L).takeIf { it > 0 } ?: startupStateStore.begin()
                try {
                    notificationHelper.showNotification(this)
                } catch (e: Exception) {
                    startupStateStore.fail(classifyStartupFailure(e, StartupStage.VPN), attemptId)
                    stopSelf()
                    return START_NOT_STICKY
                }
                serviceScope.launch {
                    connectionMutex.lock()
                    val start = try {
                        val started = if (statusFlow.value) true else options?.let { startXrayCoreService(it, attemptId = attemptId) } ?: run {
                            startupStateStore.fail(VpnStartupFailure(StartupFailureKind.NO_NODE, StartupStage.PREPARATION,
                                "Startup request has no configuration"), attemptId)
                            false
                        }
                        updateStatus(started)
                        if (started) startupStateStore.succeed(attemptId)
                        updateToggleShortcut(started)
                        started
                    } finally { connectionMutex.unlock() }
                    if (!start) {
                        notificationHelper.hideNotification(this@XrayBaseService)
                        stopSelf()
                    }
                }
                START_STICKY
            }
            RESTART -> {
                Log.i(TAG, "onStartCommand: restart...")
                serviceScope.launch {
                    val attemptId = intent.getLongExtra(EXTRA_START_ATTEMPT, 0L).takeIf { it > 0 } ?: startupStateStore.begin()
                    val options = if (Build.VERSION.SDK_INT > Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(EXTRA_START_OPTIONS,
                            StartOptions::class.java)
                    } else {
                        intent.getParcelableExtra<StartOptions>(EXTRA_START_OPTIONS)
                    }
                    var skippedBecauseStopped = false
                    connectionMutex.lock()
                    try {
                        if (!statusFlow.value) {
                            skippedBecauseStopped = true
                            startupStateStore.succeed(attemptId)
                        } else {
                            val prepared = options?.let { resolveCoreOptions(it) }
                            if (prepared == null) {
                                startupStateStore.fail(VpnStartupFailure(StartupFailureKind.NO_NODE, StartupStage.PREPARATION,
                                    "Restart request has no configuration"), attemptId)
                                stopXrayCoreService()
                                updateStatus(false)
                                updateToggleShortcut(false)
                            } else {
                                stopXrayCoreService()
                                val started = startXrayCoreService(options, prepared, attemptId)
                                updateStatus(started)
                                if (started) startupStateStore.succeed(attemptId)
                                updateToggleShortcut(started)
                            }
                        }
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        // Preflight failed before stopping the existing connection.
                        startupStateStore.fail(classifyStartupFailure(e, StartupStage.CONFIGURATION), attemptId)
                    } finally { connectionMutex.unlock() }
                    if (skippedBecauseStopped) {
                        stopSelf()
                    } else if (!statusFlow.value) {
                        notificationHelper.hideNotification(this@XrayBaseService)
                        stopSelf()
                    } else if (startupStateStore.state.value.failure == null) {
                        restartToast()
                    }
                }
                START_STICKY
            }
            else -> { START_NOT_STICKY }
        }
    }


    override fun onDestroy() {
        Log.i(TAG, "onDestroy: close VPN")
        super.onDestroy()
        // Cancel outstanding connection work when this service is destroyed.
        serviceScope.cancel()
        notificationHelper.hideNotification(this)
        updateStatus(false)
        tunFd?.close()
        tunFd = null
    }

    /**
     * Called when the system configuration changes at runtime — most importantly
     * when the user toggles the system dark/light theme. The notification is
     * rendered by SystemUI using the system theme, so we need to re-post it so
     * SystemUI applies the current notification theme.
     *
     * Note: this fires only while the service is running, which is exactly when
     * the foreground notification is visible.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Log.i(TAG, "onConfigurationChanged: uiMode=${newConfig.uiMode}")
        notificationHelper.refreshNotification()
    }



    private fun startVpn(settings: SettingsState): VpnAppRoutingPlan {
        val prefs = NetPreferences(this)
        val builder = Builder()
        // The VPN interface advertises only its synthetic DNS address. Xray
        // intercepts port 53 and forwards queries to the selected DNS upstreams.
        builder.addDnsServer(JsonVpnConfig.VPN_DNS)
        val selfPkg = applicationContext.packageName
        val requestedPlan = resolveVpnAppRoutingPlan(settings.toPerAppProxyConfig(), selfPkg)
        val appliedPlan = applyAppRoutingPlan(builder, requestedPlan, selfPkg)
        if (settings.ipV6Enable) {
            builder.addAddress(prefs.tunnelIpv6Address, prefs.tunnelIpv6Prefix)
            builder.addRoute("::", 0)
        }
        tunFd = builder.setSession(resources.getString(R.string.app_label))
            .addAddress(prefs.tunnelIpv4Address, prefs.tunnelIpv4Prefix)
            .addRoute("0.0.0.0", 0)
            .setMtu(prefs.tunnelMtu)
            .setBlocking(false)
            .establish()
        return appliedPlan
    }

    private fun applyAppRoutingPlan(
        builder: Builder,
        plan: VpnAppRoutingPlan,
        selfPkg: String,
    ): VpnAppRoutingPlan =
        when (plan) {
            is VpnAppRoutingPlan.AllowOnly -> {
                val applied = LinkedHashSet<String>()
                var skipped = 0
                for (pkg in plan.packages) {
                    try {
                        builder.addAllowedApplication(pkg)
                        applied.add(pkg)
                    } catch (_: PackageManager.NameNotFoundException) {
                        skipped++
                        Log.w(TAG, "Skipping uninstalled allowed package: $pkg")
                    }
                }
                if (applied.isEmpty()) {
                    // AOSP Builder.addAllowedApplication validates package existence before
                    // initializing allowedApplications, so falling back to disallow(self) is safe
                    // and guarantees XrayFA never routes its own sockets back into TUN.
                    Log.w(TAG, "No installed allowed packages remain (skipped=$skipped); falling back to all apps")
                    builder.addDisallowedApplication(selfPkg)
                    VpnAppRoutingPlan.Disallow(setOf(selfPkg))
                } else {
                    if (skipped > 0) Log.w(TAG, "Skipped $skipped uninstalled allowed package(s)")
                    VpnAppRoutingPlan.AllowOnly(applied)
                }
            }
            is VpnAppRoutingPlan.Disallow -> {
                // Always exclude XrayFA itself outside the skip-uninstalled catch so loopback can never occur.
                builder.addDisallowedApplication(selfPkg)
                val applied = LinkedHashSet<String>().apply { add(selfPkg) }
                var skipped = 0
                for (pkg in plan.packages) {
                    if (pkg == selfPkg) continue
                    try {
                        builder.addDisallowedApplication(pkg)
                        applied.add(pkg)
                    } catch (_: PackageManager.NameNotFoundException) {
                        skipped++
                        Log.w(TAG, "Skipping uninstalled bypassed package: $pkg")
                    }
                }
                if (skipped > 0) Log.w(TAG, "Skipped $skipped uninstalled bypassed package(s)")
                VpnAppRoutingPlan.Disallow(applied)
            }
        }

    private fun stopVPN() {
        tunFd?.close()
        tunFd = null
    }

    @SuppressLint("ShowToast")
    private suspend fun restartToast() {
        withContext(Dispatchers.Main) {
            Toast.makeText(
                applicationContext,
                R.string.service_restart_toast,
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    private suspend fun resolveCoreOptions(options: StartOptions): CoreStartOptions {
        if (options.jsonNodeId <= 0) return options.toCoreStartOptions()
        val node = nodeRepository.loadLinksById(options.jsonNodeId).first() ?: error("JSON_CONFIG_ERROR")
        check(node.isJsonConfig)
        val resolved = startOptionsResolver.resolveNode(node)
        val settings = settingsRepo.settingsFlow.first()
        return resolved.copy(jsonConfig = prepareJsonVpn(node, settings, resolved.jsonConfig))
    }

    private suspend fun startXrayCoreService(startOptions: StartOptions, prepared: CoreStartOptions? = null,
        attemptId: Long): Boolean {
        var stage = StartupStage.CONFIGURATION
        try {
            val coreOptions = (prepared ?: resolveCoreOptions(startOptions)).copy(startupAttemptId = attemptId)
            val settingState = settingsRepo.settingsFlow.first()
            stage = StartupStage.VPN
            val appliedAppRoutingPlan = startVpn(settingState)
            val fd = tunFd?.fd ?: error("VPN_INTERFACE: Android did not create a VPN interface")
            stage = StartupStage.CORE
            val started = if (settingState.hexTunEnable) {
                xrayCore.startXrayCore(coreOptions, 0).also { running ->
                    if (running) {
                        stage = StartupStage.TUN
                        tun2SocksService.startTun2Socks(fd)
                        check(tun2SocksService.isRunning()) { "TUN_START: traffic forwarding did not start" }
                    }
                }
            } else xrayCore.startXrayCore(coreOptions, fd)
            if (!started && startupStateStore.state.value.failure == null) {
                startupStateStore.fail(VpnStartupFailure(StartupFailureKind.CORE_INITIALIZATION,
                    StartupStage.CORE, "Core did not start"), attemptId)
            }
            if (!started) stopXrayCoreService()
            if (started) {
                _activeSession.value = ActiveVpnSession(
                    sessionId = attemptId,
                    nodeId = startOptions.selectedNodeId,
                    nodeName = startOptions.nodeName,
                    serverAddress = startOptions.serverAddress,
                    serverPort = startOptions.serverPort.takeIf { it > 0 },
                    routingMode = if (coreOptions.jsonConfig == null) RoutingMode.fromCode(settingState.routingMode) else null,
                    customConfiguration = coreOptions.jsonConfig != null,
                    socksInboundAvailable = coreOptions.jsonConfig == null || settingState.hexTunEnable,
                    appliedAppRoutingPlan = appliedAppRoutingPlan,
                )
            }
            return started
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            startupStateStore.fail(classifyStartupFailure(e, stage), attemptId)
            stopXrayCoreService()
            return false
        } catch (e: LinkageError) {
            startupStateStore.fail(classifyStartupFailure(e, StartupStage.APPLICATION), attemptId)
            stopXrayCoreService()
            return false
        }
    }

    private suspend fun stopXrayCoreService() {
        if (tun2SocksService.isRunning()) tun2SocksService.stopTun2Socks()
        stopVPN()
        xrayCore.stopXrayCore()
        _activeSession.value = null
    }

    // Call this method whenever VPN state changes
    fun updateToggleShortcut(isRunning: Boolean) {
        // Define the intent that the shortcut will fire
        val intent = Intent(this, MainActivity::class.java).apply {
            action = "com.android.xrayfa.ACTION_TOGGLE_PROXY"
            putExtra("shortcut_action",if (isRunning) ACTION_STOP_SERVICE else ACTION_START_SERVICE)
        }

        // Configure shortcut label and icon based on state
        val label = if (isRunning) getString(R.string.stop) else getString(R.string.start)
        val iconRes = if (isRunning) R.drawable.ic_turn_on else R.drawable.ic_turn_off

        val shortcut = ShortcutInfoCompat.Builder(this, "shortcut_toggle")
            .setShortLabel(label)
            .setIcon(IconCompat.createWithResource(this, iconRes))
            .setIntent(intent)
            .build()

        // Update the shortcut on the launcher
        ShortcutManagerCompat.pushDynamicShortcut(this, shortcut)
    }

}
