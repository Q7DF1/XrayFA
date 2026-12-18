package com.android.xrayfa.viewmodel

import androidx.compose.ui.graphics.painter.Painter
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.android.xrayfa.common.routing.PerAppProxyConfig
import com.android.xrayfa.common.routing.PerAppProxyMode
import com.android.xrayfa.common.routing.VpnAppRoutingPlan
import com.android.xrayfa.common.routing.resolveVpnAppRoutingPlan
import com.android.xrayfa.core.ActiveVpnSession
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.repository.AppInfoRepository
import com.android.xrayfa.repository.AppInfoSource
import com.android.xrayfa.shared.ui.settings.SharedAppListItem
import com.android.xrayfa.shared.ui.settings.filterAndSortApps
import com.android.xrayfa.vpn.VpnController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Undo payload emitted after clearing the active mode's package selection. */
data class ClearedSelectionSnapshot(
    val mode: PerAppProxyMode,
    val packages: Set<String>,
)

/**
 * Pure FIFO command processor for per-app proxy persistence and VPN restart coordination.
 *
 * Consumes commands sequentially on [appScope] so rapid UI taps preserve strict ordering and
 * in-flight writes + exit restarts complete even if the Activity finishes.
 */
internal class PerAppProxySessionProcessor(
    private val settingsRepo: SettingsRepository,
    private val vpnController: VpnController,
    private val activeSessionFlow: StateFlow<ActiveVpnSession?>,
    private val installedPackagesProvider: () -> Set<String>?,
    private val selfPackageName: String,
    appScope: CoroutineScope,
    private val onClearedSnapshot: (ClearedSelectionSnapshot) -> Unit = {},
) {
    sealed interface Command {
        data class SetMode(val mode: PerAppProxyMode) : Command
        data class TogglePackage(
            val mode: PerAppProxyMode,
            val packageName: String,
            val selected: Boolean,
        ) : Command
        data class ClearMode(val mode: PerAppProxyMode) : Command
        data class RestorePackages(val mode: PerAppProxyMode, val packages: Set<String>) : Command
        data class Flush(val revertEmptyProxyMode: Boolean) : Command
    }

    private val commands = Channel<Command>(Channel.UNLIMITED)

    init {
        appScope.launch {
            for (cmd in commands) {
                process(cmd)
            }
        }
    }

    fun enqueue(command: Command) {
        commands.trySend(command)
    }

    fun flushAndClose() {
        commands.trySend(Command.Flush(revertEmptyProxyMode = true))
        commands.close()
    }

    private suspend fun process(cmd: Command) {
        when (cmd) {
            is Command.SetMode -> {
                settingsRepo.setPerAppProxyMode(cmd.mode)
            }
            is Command.TogglePackage -> {
                if (cmd.packageName == selfPackageName) return
                settingsRepo.setPackageSelected(cmd.mode, cmd.packageName, cmd.selected)
            }
            is Command.ClearMode -> {
                if (cmd.mode == PerAppProxyMode.ALL) return
                val previous = settingsRepo.getPerAppProxyConfig().packagesFor(cmd.mode) - selfPackageName
                settingsRepo.clearPackagesForMode(cmd.mode)
                if (previous.isNotEmpty()) {
                    onClearedSnapshot(ClearedSelectionSnapshot(cmd.mode, previous))
                }
            }
            is Command.RestorePackages -> {
                if (cmd.mode == PerAppProxyMode.ALL || cmd.packages.isEmpty()) return
                settingsRepo.setPerAppProxyMode(cmd.mode)
                settingsRepo.setPackagesForMode(cmd.mode, cmd.packages - selfPackageName)
            }
            is Command.Flush -> {
                var config = settingsRepo.getPerAppProxyConfig()
                val installed = installedPackagesProvider()
                if (cmd.revertEmptyProxyMode && config.mode == PerAppProxyMode.PROXY_SELECTED) {
                    val effectiveProxy = effectivePackages(config.proxyPackages, installed)
                    if (effectiveProxy.isEmpty()) {
                        settingsRepo.setPerAppProxyMode(PerAppProxyMode.ALL)
                        config = config.copy(mode = PerAppProxyMode.ALL)
                    }
                }
                val appliedPlan = activeSessionFlow.value?.appliedAppRoutingPlan ?: return
                val effectivePlan = resolveEffectivePlan(config, installed)
                if (effectivePlan != appliedPlan) {
                    vpnController.restartIfNeeded()
                }
            }
        }
    }

    fun effectivePackages(persisted: Set<String>, installed: Set<String>?): Set<String> {
        val withoutSelf = persisted.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != selfPackageName }
            .toSet()
        return if (installed != null) withoutSelf.intersect(installed) else withoutSelf
    }

    fun resolveEffectivePlan(config: PerAppProxyConfig, installed: Set<String>?): VpnAppRoutingPlan {
        val effectiveConfig =
            if (installed != null) {
                config.copy(
                    proxyPackages = effectivePackages(config.proxyPackages, installed),
                    bypassPackages = effectivePackages(config.bypassPackages, installed),
                )
            } else {
                config
            }
        return resolveVpnAppRoutingPlan(effectiveConfig, selfPackageName)
    }
}

class AppsViewmodel(
    private val settingsRepo: SettingsRepository,
    private val appInfoSource: AppInfoSource,
    vpnController: VpnController,
    private val activeSessionFlow: StateFlow<ActiveVpnSession?>,
    appScope: CoroutineScope,
    private val selfPackageName: String,
) : ViewModel() {

    private val searchQueryState = MutableStateFlow("")
    val searchQuery: StateFlow<String> = searchQueryState.asStateFlow()

    private val showSystemAppsState = MutableStateFlow(false)
    val showSystemApps: StateFlow<Boolean> = showSystemAppsState.asStateFlow()

    private val onlySelectedState = MutableStateFlow(false)
    val onlySelected: StateFlow<Boolean> = onlySelectedState.asStateFlow()

    private val pinnedPackagesState = MutableStateFlow<Set<String>>(emptySet())
    private var isFlowActive = false

    private val _clearedEvent = MutableSharedFlow<ClearedSelectionSnapshot>(extraBufferCapacity = 1)
    val clearedEvent: SharedFlow<ClearedSelectionSnapshot> = _clearedEvent.asSharedFlow()

    private val processor = PerAppProxySessionProcessor(
        settingsRepo = settingsRepo,
        vpnController = vpnController,
        activeSessionFlow = activeSessionFlow,
        installedPackagesProvider = {
            appInfoSource.apps.value?.mapTo(HashSet()) { it.packageName }
        },
        selfPackageName = selfPackageName,
        appScope = appScope,
        onClearedSnapshot = { snapshot -> _clearedEvent.tryEmit(snapshot) },
    )

    /** Null until DataStore emits its first snapshot so UI never flashes an incorrect mode. */
    val config: StateFlow<PerAppProxyConfig?> = settingsRepo.perAppProxyConfigFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null,
    )

    val loading: StateFlow<Boolean> = appInfoSource.loading
    val hasLoadedApps: StateFlow<Boolean> = appInfoSource.apps
        .map { it != null }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = appInfoSource.apps.value != null,
        )

    val permissionState: StateFlow<AppInfoRepository.PermissionState> = appInfoSource.permissionState

    /** Icon lookup derived solely from cached metadata so toggles/keystrokes do not rebuild it. */
    val appIcons: StateFlow<Map<String, Painter>> = appInfoSource.apps
        .map { cached -> cached?.associate { it.packageName to it.icon }.orEmpty() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap(),
        )

    private val annotatedApps: StateFlow<List<SharedAppListItem>> = combine(
        appInfoSource.apps,
        config,
    ) { cached, currentConfig ->
        if (cached == null || currentConfig == null) return@combine emptyList()
        val selectedSet = currentConfig.packagesFor() - selfPackageName
        cached.map { meta ->
            SharedAppListItem(
                packageName = meta.packageName,
                appName = meta.appName,
                selected = meta.packageName in selectedSet,
                isSystemApp = meta.isSystemApp,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    /** Main picker list: ignores searchQuery, applies system-app filter, selected-only filter, and pinning. */
    val pickerApps: StateFlow<List<SharedAppListItem>> = combine(
        annotatedApps,
        pinnedPackagesState,
        showSystemAppsState,
        onlySelectedState,
    ) { items, pinned, showSystem, onlySelected ->
        filterAndSortApps(
            apps = items,
            pinnedPackages = pinned,
            searchQuery = "",
            showSystemApps = showSystem,
            onlySelected = onlySelected,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    /** Search list: ignores onlySelected and searches across all installed apps (including system apps). */
    val searchApps: StateFlow<List<SharedAppListItem>> = combine(
        annotatedApps,
        pinnedPackagesState,
        searchQueryState,
        showSystemAppsState,
    ) { items, pinned, query, showSystem ->
        filterAndSortApps(
            apps = items,
            pinnedPackages = pinned,
            searchQuery = query,
            showSystemApps = showSystem,
            onlySelected = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    /** Installed selected count once loaded; falls back to persisted count while loading/denied. */
    val selectedCount: StateFlow<Int> = combine(
        appInfoSource.apps,
        config,
    ) { cached, currentConfig ->
        if (currentConfig == null) return@combine 0
        val effectivePersisted = currentConfig.packagesFor() - selfPackageName
        if (cached != null) {
            cached.count { it.packageName in effectivePersisted }
        } else {
            effectivePersisted.size
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0,
    )

    /** Allows clearing orphaned uninstalled packages even when installed selectedCount is 0. */
    val canClearAll: StateFlow<Boolean> = config
        .map { currentConfig ->
            currentConfig != null &&
                currentConfig.mode != PerAppProxyMode.ALL &&
                (currentConfig.packagesFor() - selfPackageName).isNotEmpty()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false,
        )

    /** Ground-truth check against the currently active VPN tunnel's applied app routing plan. */
    val showPendingRestartHint: StateFlow<Boolean> = combine(
        config,
        appInfoSource.apps,
        activeSessionFlow,
    ) { currentConfig, cached, session ->
        val applied = session?.appliedAppRoutingPlan ?: return@combine false
        if (currentConfig == null) return@combine false
        val installed = cached?.mapTo(HashSet()) { it.packageName }
        processor.resolveEffectivePlan(currentConfig, installed) != applied
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false,
    )

    fun load(forceRefresh: Boolean = false) {
        viewModelScope.launch { appInfoSource.load(forceRefresh) }
    }

    fun recheckPermission() {
        appInfoSource.recheckPermission()
    }

    fun onAppsFlowActiveChanged(active: Boolean) {
        if (active == isFlowActive) return
        isFlowActive = active
        if (active) {
            onlySelectedState.value = false
            searchQueryState.value = ""
            viewModelScope.launch {
                val latest = settingsRepo.getPerAppProxyConfig()
                pinnedPackagesState.value = latest.packagesFor() - selfPackageName
            }
        } else {
            searchQueryState.value = ""
            onlySelectedState.value = false
            processor.enqueue(PerAppProxySessionProcessor.Command.Flush(revertEmptyProxyMode = true))
        }
    }

    fun onSearchScreenExited() {
        searchQueryState.value = ""
    }

    fun onAppBackgrounded() {
        if (!isFlowActive) return
        if (showPendingRestartHint.value) {
            processor.enqueue(PerAppProxySessionProcessor.Command.Flush(revertEmptyProxyMode = false))
        }
    }

    fun setMode(mode: PerAppProxyMode) {
        val current = config.value
        if (current?.mode == mode) return
        onlySelectedState.value = false
        pinnedPackagesState.value = (current?.packagesFor(mode) ?: emptySet()) - selfPackageName
        processor.enqueue(PerAppProxySessionProcessor.Command.SetMode(mode))
    }

    fun togglePackage(packageName: String, selected: Boolean) {
        val activeMode = config.value?.mode ?: return
        if (activeMode == PerAppProxyMode.ALL) return
        processor.enqueue(
            PerAppProxySessionProcessor.Command.TogglePackage(
                mode = activeMode,
                packageName = packageName,
                selected = selected,
            ),
        )
    }

    fun clearActiveModePackages() {
        val activeMode = config.value?.mode ?: return
        if (activeMode == PerAppProxyMode.ALL) return
        pinnedPackagesState.value = emptySet()
        onlySelectedState.value = false
        processor.enqueue(PerAppProxySessionProcessor.Command.ClearMode(activeMode))
    }

    fun restoreClearedSelection(snapshot: ClearedSelectionSnapshot) {
        pinnedPackagesState.value = snapshot.packages - selfPackageName
        processor.enqueue(
            PerAppProxySessionProcessor.Command.RestorePackages(
                mode = snapshot.mode,
                packages = snapshot.packages,
            ),
        )
    }

    fun applyPendingChangesNow() {
        processor.enqueue(PerAppProxySessionProcessor.Command.Flush(revertEmptyProxyMode = false))
    }

    fun setShowSystemApps(show: Boolean) {
        showSystemAppsState.value = show
    }

    fun setOnlySelected(onlySelected: Boolean) {
        onlySelectedState.value = onlySelected
    }

    fun onSearch(query: String) {
        searchQueryState.value = query
    }

    override fun onCleared() {
        super.onCleared()
        processor.flushAndClose()
    }
}

class AppsViewmodelFactory(
    private val settingsRepo: SettingsRepository,
    private val appInfoSource: AppInfoSource,
    private val vpnController: VpnController,
    private val activeSessionFlow: StateFlow<ActiveVpnSession?>,
    private val appScope: CoroutineScope,
    private val selfPackageName: String,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AppsViewmodel::class.java)) {
            return AppsViewmodel(
                settingsRepo = settingsRepo,
                appInfoSource = appInfoSource,
                vpnController = vpnController,
                activeSessionFlow = activeSessionFlow,
                appScope = appScope,
                selfPackageName = selfPackageName,
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
