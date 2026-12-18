package com.android.xrayfa.core

import android.os.Process
import android.util.Log
import com.android.xrayfa.common.utils.LogSanitizer
import com.android.xrayfa.shared.ui.settings.LogCaptureUiState
import com.android.xrayfa.shared.ui.settings.LogEntryItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

enum class LogCaptureEvent {
    RECENT_EMPTY,
    CAPTURE_FAILED,
}

/**
 * Manages Android `logcat` subprocess lifecycles safely:
 * - Uses `ProcessBuilder.redirectErrorStream(true)` to prevent stderr pipe deadlocks.
 * - Serializes capture/clear mutations via a monotonic [generation] counter so stale coroutines
 *   can never resurrect cleared logs or overwrite a newer session.
 * - Uses `ArrayDeque` (O(1) ring eviction) and monotonic [LogEntryItem.id]s for Compose keys.
 * - Caps Continuous recording at [CONTINUOUS_MAX_SECONDS] to prevent runaway battery drain.
 */
class AndroidLogcatController(
    private val scope: CoroutineScope,
) {
    companion object {
        private const val TAG = "AndroidLogcatController"
        const val MAX_LOG_LINES = 3_000
        const val DEFAULT_DURATION_SECONDS = 60L
        const val CONTINUOUS_MAX_SECONDS = 900L // 15-minute safety ceiling
        private const val RECENT_CAPTURE_TIMEOUT_MS = 10_000L
        private const val UI_BATCH_INTERVAL_MS = 500L
    }

    private val _entries = MutableStateFlow<List<LogEntryItem>>(emptyList())
    val entries: StateFlow<List<LogEntryItem>> = _entries.asStateFlow()

    private val _captureState = MutableStateFlow<LogCaptureUiState>(LogCaptureUiState.Idle)
    val captureState: StateFlow<LogCaptureUiState> = _captureState.asStateFlow()

    private val _durationSeconds = MutableStateFlow(DEFAULT_DURATION_SECONDS)
    val durationSeconds: StateFlow<Long> = _durationSeconds.asStateFlow()

    private val _events = MutableSharedFlow<LogCaptureEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<LogCaptureEvent> = _events.asSharedFlow()

    private val generation = AtomicLong(0L)
    private val nextLineId = AtomicLong(1L)

    @Volatile
    private var activeProcess: java.lang.Process? = null
    private var activeJob: Job? = null

    fun setDurationSeconds(seconds: Long) {
        if (_captureState.value is LogCaptureUiState.Recording ||
            _captureState.value is LogCaptureUiState.CapturingRecent
        ) {
            return
        }
        _durationSeconds.value = seconds
    }

    /**
     * Captures existing UID-scoped logcat buffer (`logcat -d -v time`).
     * Omitting `--pid` on Android API 28+ still isolates logs to this app's UID via `logd`,
     * while preserving stack traces from a previous PID right after a crash-restart.
     */
    fun captureRecent() {
        if (_captureState.value is LogCaptureUiState.Recording ||
            _captureState.value is LogCaptureUiState.CapturingRecent
        ) {
            return
        }
        val myGen = generation.incrementAndGet()
        cancelActiveInternal()
        _captureState.value = LogCaptureUiState.CapturingRecent

        activeJob = scope.launch(Dispatchers.IO) {
            val buffer = ArrayDeque<LogEntryItem>(MAX_LOG_LINES + 1)
            var process: java.lang.Process? = null
            var failed = false
            try {
                withTimeout(RECENT_CAPTURE_TIMEOUT_MS) {
                    process = ProcessBuilder("logcat", "-d", "-v", "time")
                        .redirectErrorStream(true)
                        .start()
                    activeProcess = process
                    val startedProcess = process!!
                    coroutineContext.job.invokeOnCompletion { startedProcess.destroyForcibly() }

                    startedProcess.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { raw ->
                            if (!isActive || generation.get() != myGen) return@useLines
                            if (!AndroidLogNoiseFilter.shouldKeep(raw)) return@forEach
                            val sanitized = LogSanitizer.sanitize(raw)
                            if (buffer.size >= MAX_LOG_LINES) buffer.removeFirst()
                            buffer.addLast(LogEntryItem(id = nextLineId.getAndIncrement(), text = sanitized))
                        }
                    }
                    runCatching { startedProcess.waitFor(500, TimeUnit.MILLISECONDS) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "captureRecent failed", e)
                failed = true
            } finally {
                process?.let { p ->
                    runCatching { p.destroyForcibly() }
                    runCatching { p.waitFor(200, TimeUnit.MILLISECONDS) }
                }
                withContext(NonCancellable + Dispatchers.Main) {
                    if (activeProcess === process) activeProcess = null
                    if (generation.get() == myGen) {
                        val snapshot = buffer.toList()
                        _entries.value = snapshot
                        _captureState.value =
                            if (snapshot.isEmpty()) LogCaptureUiState.Idle else LogCaptureUiState.Captured
                        when {
                            failed -> _events.tryEmit(LogCaptureEvent.CAPTURE_FAILED)
                            snapshot.isEmpty() -> _events.tryEmit(LogCaptureEvent.RECENT_EMPTY)
                        }
                    }
                }
            }
        }
    }

    /** Starts live `logcat` capture for the current process PID (including in-process Xray-core stdout). */
    fun startRecording() {
        if (_captureState.value is LogCaptureUiState.Recording ||
            _captureState.value is LogCaptureUiState.CapturingRecent
        ) {
            return
        }
        val myGen = generation.incrementAndGet()
        cancelActiveInternal()
        val configuredDuration = _durationSeconds.value
        val isContinuous = configuredDuration <= 0L
        val effectiveLimitSeconds = if (isContinuous) CONTINUOUS_MAX_SECONDS else configuredDuration

        _entries.value = emptyList()
        _captureState.value = LogCaptureUiState.Recording(
            remainingSeconds = if (isContinuous) null else effectiveLimitSeconds,
        )

        activeJob = scope.launch(Dispatchers.IO) {
            val buffer = ArrayDeque<LogEntryItem>(MAX_LOG_LINES + 1)
            var process: java.lang.Process? = null
            var timerJob: Job? = null
            var failed = false
            var lastUiPush = System.currentTimeMillis()

            try {
                val pid = Process.myPid().toString()
                process = ProcessBuilder("logcat", "-v", "time", "--pid", pid)
                    .redirectErrorStream(true)
                    .start()
                activeProcess = process
                val startedProcess = process!!
                coroutineContext.job.invokeOnCompletion { startedProcess.destroyForcibly() }

                timerJob = launch {
                    for (remaining in effectiveLimitSeconds downTo 1L) {
                        if (generation.get() != myGen) return@launch
                        if (!isContinuous) {
                            withContext(Dispatchers.Main) {
                                if (generation.get() == myGen) {
                                    _captureState.value = LogCaptureUiState.Recording(remainingSeconds = remaining)
                                }
                            }
                        }
                        delay(1_000L)
                    }
                    // Destroy subprocess cleanly so reader terminates and flushes trailing lines.
                    runCatching { startedProcess.destroyForcibly() }
                }

                try {
                    startedProcess.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { raw ->
                            if (!isActive || generation.get() != myGen) return@useLines
                            if (!AndroidLogNoiseFilter.shouldKeep(raw)) return@forEach
                            val sanitized = LogSanitizer.sanitize(raw)
                            if (buffer.size >= MAX_LOG_LINES) buffer.removeFirst()
                            buffer.addLast(LogEntryItem(id = nextLineId.getAndIncrement(), text = sanitized))

                            val now = System.currentTimeMillis()
                            if (now - lastUiPush >= UI_BATCH_INTERVAL_MS) {
                                val batch = buffer.toList()
                                withContext(Dispatchers.Main) {
                                    if (generation.get() == myGen) {
                                        _entries.value = batch
                                    }
                                }
                                lastUiPush = now
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Stream closed on normal stopRecording() / timer expiry.
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "startRecording failed", e)
                failed = true
            } finally {
                timerJob?.cancel()
                process?.let { p ->
                    runCatching { p.destroyForcibly() }
                    runCatching { p.waitFor(500, TimeUnit.MILLISECONDS) }
                }
                withContext(NonCancellable + Dispatchers.Main) {
                    if (activeProcess === process) activeProcess = null
                    if (generation.get() == myGen) {
                        val snapshot = buffer.toList()
                        _entries.value = snapshot
                        _captureState.value =
                            if (snapshot.isEmpty()) LogCaptureUiState.Idle else LogCaptureUiState.Captured
                        if (failed) _events.tryEmit(LogCaptureEvent.CAPTURE_FAILED)
                    }
                }
            }
        }
    }

    /** Stops live recording by closing the subprocess so buffered trailing lines flush cleanly. */
    fun stopRecording() {
        val process = activeProcess
        if (process != null) {
            runCatching { process.destroyForcibly() }
        } else if (_captureState.value is LogCaptureUiState.Recording) {
            generation.incrementAndGet()
            cancelActiveInternal()
            _captureState.value =
                if (_entries.value.isEmpty()) LogCaptureUiState.Idle else LogCaptureUiState.Captured
        }
    }

    fun clear() {
        generation.incrementAndGet()
        cancelActiveInternal()
        _entries.value = emptyList()
        _captureState.value = LogCaptureUiState.Idle
    }

    fun close() {
        generation.incrementAndGet()
        cancelActiveInternal()
    }

    private fun cancelActiveInternal() {
        activeProcess?.let { runCatching { it.destroyForcibly() } }
        activeProcess = null
        activeJob?.cancel()
        activeJob = null
    }
}
