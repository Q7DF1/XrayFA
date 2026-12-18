package com.android.xrayfa.viewmodel

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.android.xrayfa.common.routing.PerAppProxyMode
import com.android.xrayfa.common.routing.VpnAppRoutingPlan
import com.android.xrayfa.common.utils.Logger
import com.android.xrayfa.core.ActiveVpnSession
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.vpn.VpnController
import com.android.xrayfa.vpn.VpnState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class AppsSessionTest {
    private val selfPkg = "com.android.xrayfa"

    private class MemoryStore(initial: Preferences = emptyPreferences()) : DataStore<Preferences> {
        private val state = MutableStateFlow(initial)
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            transform(state.value).also { state.value = it }
    }

    private class FakeVpnController : VpnController {
        override val state: StateFlow<VpnState> = MutableStateFlow(VpnState.Connected)
        override val connectError: StateFlow<String?> = MutableStateFlow(null)
        var restartCount = 0
        override suspend fun connect(): Boolean = true
        override fun disconnect() = Unit
        override suspend fun restartIfNeeded() {
            restartCount++
        }
    }

    private val logger = object : Logger {
        override fun i(tag: String, message: String) = Unit
        override fun e(tag: String, message: String, throwable: Throwable?) = Unit
    }

    private fun sessionWith(plan: VpnAppRoutingPlan): ActiveVpnSession =
        ActiveVpnSession(
            sessionId = 1L,
            nodeId = 1,
            nodeName = "Test",
            serverAddress = "1.2.3.4",
            serverPort = 443,
            routingMode = null,
            customConfiguration = false,
            socksInboundAvailable = true,
            appliedAppRoutingPlan = plan,
        )

    @Test
    fun fifoWritesAndFlush_restartsOnceWhenEffectivePlanChanges() = runBlocking {
        val repo = SettingsRepository(MemoryStore(), logger)
        val vpn = FakeVpnController()
        val activeSession = MutableStateFlow<ActiveVpnSession?>(
            sessionWith(VpnAppRoutingPlan.Disallow(setOf(selfPkg))),
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val processor = PerAppProxySessionProcessor(
            settingsRepo = repo,
            vpnController = vpn,
            activeSessionFlow = activeSession,
            installedPackagesProvider = { setOf("com.bank.app", "com.browser") },
            selfPackageName = selfPkg,
            appScope = scope,
        )

        processor.enqueue(PerAppProxySessionProcessor.Command.SetMode(PerAppProxyMode.BYPASS_SELECTED))
        processor.enqueue(
            PerAppProxySessionProcessor.Command.TogglePackage(
                mode = PerAppProxyMode.BYPASS_SELECTED,
                packageName = "com.bank.app",
                selected = true,
            ),
        )
        processor.flushAndClose()
        scope.coroutineContext.job.children.forEach { it.join() }

        val config = repo.getPerAppProxyConfig()
        assertEquals(PerAppProxyMode.BYPASS_SELECTED, config.mode)
        assertEquals(setOf("com.bank.app"), config.bypassPackages)
        assertEquals(1, vpn.restartCount)
        scope.coroutineContext.job.cancelAndJoin()
    }

    @Test
    fun exitFlush_revertsEmptyProxySelectedToAllAndSkipsNoOpRestart() = runBlocking {
        val repo = SettingsRepository(MemoryStore(), logger)
        val vpn = FakeVpnController()
        val activeSession = MutableStateFlow<ActiveVpnSession?>(
            sessionWith(VpnAppRoutingPlan.Disallow(setOf(selfPkg))),
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val processor = PerAppProxySessionProcessor(
            settingsRepo = repo,
            vpnController = vpn,
            activeSessionFlow = activeSession,
            installedPackagesProvider = { setOf("com.browser") },
            selfPackageName = selfPkg,
            appScope = scope,
        )

        processor.enqueue(PerAppProxySessionProcessor.Command.SetMode(PerAppProxyMode.PROXY_SELECTED))
        processor.flushAndClose()
        scope.coroutineContext.job.children.forEach { it.join() }

        val config = repo.getPerAppProxyConfig()
        assertEquals(PerAppProxyMode.ALL, config.mode)
        assertEquals(0, vpn.restartCount)
        scope.coroutineContext.job.cancelAndJoin()
    }

    @Test
    fun uninstalledPackageInPersistedList_doesNotTriggerSpuriousRestart() = runBlocking {
        val repo = SettingsRepository(MemoryStore(), logger)
        repo.setPerAppProxyMode(PerAppProxyMode.PROXY_SELECTED)
        repo.setPackagesForMode(PerAppProxyMode.PROXY_SELECTED, listOf("com.installed", "com.uninstalled"))

        val vpn = FakeVpnController()
        val activeSession = MutableStateFlow<ActiveVpnSession?>(
            sessionWith(VpnAppRoutingPlan.AllowOnly(setOf("com.installed"))),
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val processor = PerAppProxySessionProcessor(
            settingsRepo = repo,
            vpnController = vpn,
            activeSessionFlow = activeSession,
            installedPackagesProvider = { setOf("com.installed") },
            selfPackageName = selfPkg,
            appScope = scope,
        )

        processor.flushAndClose()
        scope.coroutineContext.job.children.forEach { it.join() }

        assertEquals(0, vpn.restartCount)
        scope.coroutineContext.job.cancelAndJoin()
    }

    @Test
    fun clearModeAndRestore_preservesSnapshotAndRestoresSelection() = runBlocking {
        val repo = SettingsRepository(MemoryStore(), logger)
        repo.setPerAppProxyMode(PerAppProxyMode.BYPASS_SELECTED)
        repo.setPackagesForMode(PerAppProxyMode.BYPASS_SELECTED, listOf("com.bank.a", "com.bank.b"))

        val vpn = FakeVpnController()
        val activeSession = MutableStateFlow<ActiveVpnSession?>(null)
        val cleared = mutableListOf<ClearedSelectionSnapshot>()
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val processor = PerAppProxySessionProcessor(
            settingsRepo = repo,
            vpnController = vpn,
            activeSessionFlow = activeSession,
            installedPackagesProvider = { setOf("com.bank.a", "com.bank.b") },
            selfPackageName = selfPkg,
            appScope = scope,
            onClearedSnapshot = { cleared.add(it) },
        )

        processor.enqueue(PerAppProxySessionProcessor.Command.ClearMode(PerAppProxyMode.BYPASS_SELECTED))
        processor.enqueue(
            PerAppProxySessionProcessor.Command.RestorePackages(
                mode = PerAppProxyMode.BYPASS_SELECTED,
                packages = setOf("com.bank.a", "com.bank.b"),
            ),
        )
        processor.flushAndClose()
        scope.coroutineContext.job.children.forEach { it.join() }

        assertEquals(1, cleared.size)
        assertEquals(setOf("com.bank.a", "com.bank.b"), cleared.first().packages)
        assertEquals(setOf("com.bank.a", "com.bank.b"), repo.getPerAppProxyConfig().bypassPackages)
        scope.coroutineContext.job.cancelAndJoin()
    }
}
