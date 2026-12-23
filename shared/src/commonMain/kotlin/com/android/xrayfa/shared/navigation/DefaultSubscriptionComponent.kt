package com.android.xrayfa.shared.navigation

import com.android.xrayfa.common.utils.Logger
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.repository.SubscriptionRepository
import com.android.xrayfa.shared.subscription.SaveSubscriptionResult
import com.android.xrayfa.shared.subscription.SubscriptionErrorKind
import com.android.xrayfa.shared.subscription.SubscriptionShareCodec
import com.android.xrayfa.shared.subscription.SubscriptionShareParseResult
import com.android.xrayfa.shared.subscription.SubscriptionSyncManager
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.value.MutableValue
import com.arkivanov.decompose.value.Value
import com.arkivanov.decompose.value.update
import com.arkivanov.essenty.lifecycle.coroutines.coroutineScope
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class DefaultSubscriptionComponent(
    componentContext: ComponentContext,
    private val subscriptionRepository: SubscriptionRepository,
    private val nodeRepository: NodeRepository,
    private val subscriptionSyncManager: SubscriptionSyncManager,
    private val logger: Logger,
    mainContext: CoroutineContext = Dispatchers.Main.immediate,
) : SubscriptionComponent,
    ComponentContext by componentContext {
    private val scope = coroutineScope(mainContext)
    private var openSheetJob: Job? = null
    private var deleting = false

    private val _state = MutableValue(
        SubscriptionState(
            refreshingIds = subscriptionSyncManager.state.value.refreshingIds,
            errorsById = subscriptionSyncManager.state.value.errorsById,
        ),
    )
    override val state: Value<SubscriptionState> = _state

    init {
        scope.launch {
            val cardSyncState = subscriptionSyncManager.state
                .map { it.refreshingIds to it.errorsById }
                .distinctUntilChanged()
            combine(
                subscriptionRepository.allSubscriptions,
                nodeRepository.allNodes,
                cardSyncState,
            ) { subscriptions, nodes, (refreshingIds, errorsById) ->
                Triple(subscriptions, nodes, refreshingIds to errorsById)
            }.collect { (subscriptions, nodes, syncPair) ->
                _state.update { current ->
                    current.copy(
                        subscriptions = subscriptions,
                        allNodes = nodes,
                        refreshingIds = syncPair.first,
                        errorsById = syncPair.second,
                    )
                }
            }
        }
    }

    override fun openAddSheet() {
        openSheetJob?.cancel()
        openSheetJob = null
        _state.update {
            it.copy(
                sheetSubscription = EmptySubscription,
                sheetOpenedFromScan = false,
                sheetErrorKind = null,
            )
        }
    }

    override fun openEditSheet(subscriptionId: Int) {
        openSheetJob?.cancel()
        openSheetJob = scope.launch {
            val subscription =
                subscriptionRepository.getSubscriptionById(subscriptionId).first()
                    ?: return@launch
            _state.update {
                it.copy(
                    sheetSubscription = subscription,
                    sheetOpenedFromScan = false,
                    sheetErrorKind = null,
                )
            }
        }
    }

    override fun closeSheet() {
        if (_state.value.savingSheet) return
        openSheetJob?.cancel()
        openSheetJob = null
        _state.update {
            it.copy(
                sheetSubscription = null,
                sheetOpenedFromScan = false,
                sheetErrorKind = null,
            )
        }
    }

    override fun showDeleteDialog(subscription: Subscription) {
        _state.update { it.copy(deleteTarget = subscription) }
    }

    override fun dismissDeleteDialog() {
        if (deleting) return
        _state.update { it.copy(deleteTarget = null) }
    }

    override fun confirmDelete() {
        val target = _state.value.deleteTarget ?: return
        if (deleting) return
        deleting = true
        scope.launch {
            try {
                subscriptionSyncManager.deleteSubscription(target)
                _state.update { it.copy(deleteTarget = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.e("Subscription", "Delete subscription failed: ${e::class.simpleName}")
                _state.update { it.copy(deleteTarget = null) }
            } finally {
                deleting = false
            }
        }
    }

    override fun addOrUpdateSubscription(subscription: Subscription) {
        if (_state.value.savingSheet) return
        openSheetJob?.cancel()
        openSheetJob = null
        _state.update { it.copy(savingSheet = true, sheetErrorKind = null) }
        scope.launch {
            try {
                when (subscriptionSyncManager.saveSubscription(subscription)) {
                    SaveSubscriptionResult.Saved -> {
                        _state.update {
                            it.copy(
                                sheetSubscription = null,
                                sheetOpenedFromScan = false,
                                sheetErrorKind = null,
                            )
                        }
                    }
                    SaveSubscriptionResult.DuplicateMark -> {
                        _state.update { it.copy(sheetErrorKind = SubscriptionErrorKind.DUPLICATE) }
                    }
                    SaveSubscriptionResult.Failed -> {
                        _state.update { it.copy(sheetErrorKind = SubscriptionErrorKind.SAVE) }
                    }
                }
            } finally {
                _state.update { it.copy(savingSheet = false) }
            }
        }
    }

    override fun refreshSubscription(subscription: Subscription) {
        subscriptionSyncManager.refresh(subscription)
    }

    override fun onQrScanResult(rawText: String) {
        openSheetJob?.cancel()
        openSheetJob = null
        when (val parsed = SubscriptionShareCodec.parse(rawText)) {
            is SubscriptionShareParseResult.Parsed -> {
                _state.update {
                    it.copy(
                        sheetSubscription = EmptySubscription.copy(
                            mark = parsed.mark,
                            url = parsed.url,
                        ),
                        sheetOpenedFromScan = true,
                        sheetErrorKind = null,
                        scanError = null,
                    )
                }
            }
            SubscriptionShareParseResult.MismatchedNodeLink -> {
                logger.i(
                    "Subscription",
                    "Subscription QR scan rejected: entryMode=subscription, detectedFormat=node_link, failureReason=mismatched_node_link, payloadBytes=${rawText.encodeToByteArray().size}",
                )
                _state.update { it.copy(scanError = SubscriptionScanError.MismatchedNodeLink) }
            }
            SubscriptionShareParseResult.Invalid -> {
                logger.i(
                    "Subscription",
                    "Subscription QR scan rejected: entryMode=subscription, detectedFormat=invalid, failureReason=invalid_link, payloadBytes=${rawText.encodeToByteArray().size}",
                )
                _state.update { it.copy(scanError = SubscriptionScanError.InvalidLink) }
            }
        }
    }

    override fun dismissScanError() {
        _state.update { it.copy(scanError = null) }
    }
}
