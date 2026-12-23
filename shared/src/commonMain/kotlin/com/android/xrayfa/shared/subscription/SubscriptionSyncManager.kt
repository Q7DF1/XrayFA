package com.android.xrayfa.shared.subscription

import com.android.xrayfa.common.utils.Logger
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.repository.SubscriptionRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val MAX_CONCURRENT_REFRESHES = 4
private const val MAX_QUEUED_NOTICES = 8
private const val DEFAULT_REFRESH_TIMEOUT_MS = 60_000L

data class SubscriptionSyncError(
    val kind: SubscriptionErrorKind,
    val httpStatus: Int? = null,
)

data class SubscriptionSyncNotice(
    val id: Long,
    val subscriptionId: Int,
    val label: String,
    val error: SubscriptionSyncError? = null,
) {
    val isSuccess: Boolean
        get() = error == null
}

data class SubscriptionSyncState(
    val refreshingIds: Set<Int> = emptySet(),
    val errorsById: Map<Int, SubscriptionSyncError> = emptyMap(),
    val notices: List<SubscriptionSyncNotice> = emptyList(),
    val pendingAllowInsecureStrippedCount: Int = 0,
) {
    val latestNotice: SubscriptionSyncNotice?
        get() = notices.firstOrNull()
}

sealed interface SaveSubscriptionResult {
    data object Saved : SaveSubscriptionResult
    data object DuplicateMark : SaveSubscriptionResult
    data object Failed : SaveSubscriptionResult
}

/**
 * Application-scoped coordinator for subscription mutations and asynchronous refreshes.
 * Survives navigation away from the Subscriptions screen, isolates per-subscription
 * loading/error state, limits concurrent downloads, and prevents edit/delete races.
 */
class SubscriptionSyncManager(
    private val subscriptionRepository: SubscriptionRepository,
    private val nodeRepository: NodeRepository,
    private val logger: Logger,
    private val scope: CoroutineScope,
    private val refreshTimeoutMs: Long = DEFAULT_REFRESH_TIMEOUT_MS,
) {
    private val stateMutex = Mutex()
    private val mutationMutex = Mutex()
    private val refreshSemaphore = Semaphore(MAX_CONCURRENT_REFRESHES)
    private val activeJobs = mutableMapOf<Int, Job>()
    private var nextNoticeId = 1L

    private val _state = MutableStateFlow(SubscriptionSyncState())
    val state: StateFlow<SubscriptionSyncState> = _state.asStateFlow()

    /**
     * Persists a new or edited subscription on the application-scoped [scope] so rapid back
     * navigation cannot cancel storage writes or skip the follow-up background refresh.
     */
    suspend fun saveSubscription(subscription: Subscription): SaveSubscriptionResult {
        if (!scope.isActive) return SaveSubscriptionResult.Failed
        return scope.async {
            mutationMutex.withLock {
                saveSubscriptionLocked(subscription)
            }
        }.await()
    }

    /**
     * Cancels and joins any in-flight refresh for [subscription] before deleting it from storage,
     * preventing orphan nodes and stale notices.
     */
    suspend fun deleteSubscription(subscription: Subscription) {
        if (!scope.isActive) return
        scope.async {
            mutationMutex.withLock {
                cancelAndJoinRefresh(subscription.id)
                subscriptionRepository.deleteSubscription(subscription)
                clearSubscriptionState(subscription.id)
            }
        }.await()
    }

    fun refresh(subscription: Subscription) {
        val subscriptionId = subscription.id
        if (subscriptionId <= 0 || !scope.isActive) return
        scope.launch {
            startRefreshIfIdle(subscription)
        }
    }

    fun dismissNotice(noticeId: Long) {
        _state.update { current ->
            val filtered = current.notices.filterNot { it.id == noticeId }
            if (filtered.size == current.notices.size) {
                current
            } else {
                current.copy(notices = filtered)
            }
        }
    }

    fun dismissAllowInsecureNotice(acknowledgedCount: Int) {
        if (acknowledgedCount <= 0) return
        _state.update { current ->
            val remaining = (current.pendingAllowInsecureStrippedCount - acknowledgedCount).coerceAtLeast(0)
            if (remaining == current.pendingAllowInsecureStrippedCount) {
                current
            } else {
                current.copy(pendingAllowInsecureStrippedCount = remaining)
            }
        }
    }

    private suspend fun saveSubscriptionLocked(subscription: Subscription): SaveSubscriptionResult {
        return try {
            val trimmedMark = subscription.mark.trim()
            val trimmedUrl = SubscriptionShareCodec.stripFragment(subscription.url)
            val latestSubscriptions = subscriptionRepository.allSubscriptions.first()
            val duplicate = trimmedMark.isNotEmpty() && latestSubscriptions.any { existing ->
                existing.id != subscription.id && existing.mark.trim() == trimmedMark
            }
            if (duplicate) {
                return SaveSubscriptionResult.DuplicateMark
            }

            if (subscription.id == 0) {
                val toInsert = subscription.copy(
                    id = 0,
                    mark = trimmedMark,
                    url = trimmedUrl,
                )
                val newId = subscriptionRepository.addSubscription(toInsert).toInt()
                if (newId <= 0) {
                    return SaveSubscriptionResult.Failed
                }
                startRefreshIfIdle(toInsert.copy(id = newId))
                SaveSubscriptionResult.Saved
            } else {
                val existing = latestSubscriptions.firstOrNull { it.id == subscription.id }
                    ?: return SaveSubscriptionResult.Failed
                val baseUrlChanged = SubscriptionShareCodec.stripFragment(existing.url) != trimmedUrl
                if (baseUrlChanged) {
                    cancelAndJoinRefresh(subscription.id)
                }
                // Merge onto the latest row so background-fetched metadata is never clobbered.
                val merged = existing.copy(
                    mark = trimmedMark,
                    url = trimmedUrl,
                    preNodeId = subscription.preNodeId,
                    nextNodeId = subscription.nextNodeId,
                )
                val toSave = if (baseUrlChanged) merged.clearMeta() else merged
                if (baseUrlChanged) {
                    nodeRepository.deleteLinkBySubscriptionId(subscription.id)
                }
                subscriptionRepository.updateSubscription(toSave)
                if (baseUrlChanged) {
                    clearSubscriptionState(subscription.id)
                    startRefreshIfIdle(toSave)
                }
                SaveSubscriptionResult.Saved
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val details = subscriptionErrorDetails(e).copy(kind = SubscriptionErrorKind.SAVE)
            logger.e(
                "Subscription",
                "Subscription save failed: reason=${details.kind}, types=${details.exceptionTypes}, locations=${details.codeLocations}",
            )
            SaveSubscriptionResult.Failed
        }
    }

    private suspend fun startRefreshIfIdle(subscription: Subscription) {
        val subscriptionId = subscription.id
        if (subscriptionId <= 0 || !scope.isActive) return

        var jobToStart: Job? = null
        stateMutex.withLock {
            if (subscriptionId in activeJobs) return
            lateinit var job: Job
            job = scope.launch(start = CoroutineStart.LAZY) {
                runRefresh(subscription, job)
            }
            activeJobs[subscriptionId] = job
            _state.update { current ->
                current.copy(
                    refreshingIds = activeJobs.keys.toSet(),
                    errorsById = current.errorsById - subscriptionId,
                )
            }
            jobToStart = job
        }

        val job = jobToStart ?: return
        if (!job.start()) {
            removeJobIfCurrent(subscriptionId, job)
        }
    }

    private suspend fun cancelAndJoinRefresh(subscriptionId: Int) {
        if (subscriptionId <= 0) return
        val job = stateMutex.withLock {
            val removed = activeJobs.remove(subscriptionId)
            if (removed != null) {
                _state.update { current ->
                    current.copy(refreshingIds = activeJobs.keys.toSet())
                }
            }
            removed
        }
        job?.cancelAndJoin()
    }

    private suspend fun clearSubscriptionState(subscriptionId: Int) {
        stateMutex.withLock {
            _state.update { current ->
                current.copy(
                    refreshingIds = activeJobs.keys.toSet(),
                    errorsById = current.errorsById - subscriptionId,
                    notices = current.notices.filterNot { it.subscriptionId == subscriptionId },
                )
            }
        }
    }

    private suspend fun removeJobIfCurrent(
        subscriptionId: Int,
        job: Job,
    ) {
        stateMutex.withLock {
            if (activeJobs[subscriptionId] === job) {
                activeJobs.remove(subscriptionId)
                _state.update { current ->
                    current.copy(refreshingIds = activeJobs.keys.toSet())
                }
            }
        }
    }

    private suspend fun runRefresh(
        subscription: Subscription,
        selfJob: Job,
    ) {
        val subscriptionId = subscription.id
        val safeLabel = sanitizeNoticeLabel(subscription)
        try {
            val meta = refreshSemaphore.withPermit {
                withTimeout(refreshTimeoutMs) {
                    subscriptionRepository.fetchAndSaveNodes(
                        url = subscription.url,
                        subscriptionId = subscriptionId,
                    )
                }
            }
            stateMutex.withLock {
                if (activeJobs[subscriptionId] !== selfJob) return
                activeJobs.remove(subscriptionId)
                val notice = SubscriptionSyncNotice(
                    id = nextNoticeId++,
                    subscriptionId = subscriptionId,
                    label = safeLabel,
                    error = null,
                )
                _state.update { current ->
                    current.copy(
                        refreshingIds = activeJobs.keys.toSet(),
                        errorsById = current.errorsById - subscriptionId,
                        notices = enqueueNotice(current.notices, notice),
                        pendingAllowInsecureStrippedCount =
                            current.pendingAllowInsecureStrippedCount + meta.strippedAllowInsecureCount,
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            recordFailure(subscriptionId, selfJob, safeLabel, e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordFailure(subscriptionId, selfJob, safeLabel, e)
        } finally {
            withContext(NonCancellable) {
                removeJobIfCurrent(subscriptionId, selfJob)
            }
        }
    }

    private suspend fun recordFailure(
        subscriptionId: Int,
        selfJob: Job,
        safeLabel: String,
        error: Exception,
    ) {
        val details = subscriptionErrorDetails(error)
        logger.e(
            "Subscription",
            "Subscription failed: reason=${details.kind}, http=${details.httpStatus}, types=${details.exceptionTypes}, " +
                "${details.parseContext}, validation=${details.validationReason}, locations=${details.codeLocations}",
        )
        val syncError = SubscriptionSyncError(
            kind = details.kind,
            httpStatus = details.httpStatus,
        )
        stateMutex.withLock {
            if (activeJobs[subscriptionId] !== selfJob) return
            activeJobs.remove(subscriptionId)
            val notice = SubscriptionSyncNotice(
                id = nextNoticeId++,
                subscriptionId = subscriptionId,
                label = safeLabel,
                error = syncError,
            )
            _state.update { current ->
                current.copy(
                    refreshingIds = activeJobs.keys.toSet(),
                    errorsById = current.errorsById + (subscriptionId to syncError),
                    notices = enqueueNotice(current.notices, notice),
                )
            }
        }
    }

    private fun enqueueNotice(
        existing: List<SubscriptionSyncNotice>,
        notice: SubscriptionSyncNotice,
    ): List<SubscriptionSyncNotice> {
        val updated = existing.filterNot { it.subscriptionId == notice.subscriptionId } + notice
        return if (updated.size > MAX_QUEUED_NOTICES) {
            updated.takeLast(MAX_QUEUED_NOTICES)
        } else {
            updated
        }
    }
}

/**
 * Produces a display label safe for global overlay notices without ever exposing
 * secret path/query tokens from a subscription URL.
 */
internal fun sanitizeNoticeLabel(subscription: Subscription): String {
    val mark = subscription.mark.trim()
    if (mark.isNotEmpty()) return mark
    val trimmedUrl = subscription.url.trim()
    val schemeIndex = trimmedUrl.indexOf("://")
    if (schemeIndex < 0) return ""
    val authority = trimmedUrl
        .substring(schemeIndex + 3)
        .substringBefore('/')
        .substringBefore('?')
        .substringBefore('#')
        .substringAfterLast('@')
    return authority.trim()
}
