package com.example.data.performance

import android.os.SystemClock
import com.example.data.security.AppLog
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.perf.FirebasePerformance
import com.google.firebase.perf.metrics.HttpMetric
import com.google.firebase.perf.metrics.Trace
import com.google.firebase.perf.performance
import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

data class PerfRecordedEvent(
    val traceName: String,
    val attributes: Map<String, String>,
    val metrics: Map<String, Long>
)

/**
 * Privacy-safe Firebase Performance Monitoring coordinator for RentFlow.
 *
 * Tracks:
 * - Cold app startup latency (`rentflow_cold_start`)
 * - Screen launch and rendering frame metrics (`rentflow_screen_launch`, `rentflow_screen_render`)
 * - Firestore, Google Auth, FCM, Maps/Places, and Gemini AI network latency
 *
 * Strict rule: trace names and attributes never carry PII (no UIDs, emails, phone numbers,
 * national IDs, or M-Pesa transaction codes).
 */
object PerformanceMonitor {
    private const val TAG = "PerfMonitor"
    private const val MAX_TRACE_NAME_LEN = 100
    private const val MAX_ATTR_KEY_LEN = 40
    private const val MAX_ATTR_VAL_LEN = 100
    private const val MAX_ATTR_COUNT = 5
    private const val MAX_RECENT_EVENTS = 80

    private val coldStartStarted = AtomicBoolean(false)
    private val coldStartCompleted = AtomicBoolean(false)
    @Volatile
    private var activityCreateElapsedMs: Long = SystemClock.elapsedRealtime()
    @Volatile
    private var coldStartTrace: ActiveTrace? = null

    private val recentEvents = ArrayDeque<PerfRecordedEvent>()

    class ActiveTrace internal constructor(
        internal val traceName: String,
        private val sdkTrace: Trace?,
        initialAttributes: Map<String, String>
    ) {
        private val startElapsedMs = SystemClock.elapsedRealtime()
        private val attrs = LinkedHashMap<String, String>()
        private val metrics = LinkedHashMap<String, Long>()
        private val stopped = AtomicBoolean(false)

        init {
            initialAttributes.forEach { (k, v) -> putAttribute(k, v) }
            runCatching { sdkTrace?.start() }
        }

        fun putAttribute(key: String, value: String) {
            val cleanKey = sanitizeKey(key)
            val cleanVal = sanitizeValue(value)
            if (cleanKey.isBlank()) return
            if (attrs.size >= MAX_ATTR_COUNT && !attrs.containsKey(cleanKey)) return
            attrs[cleanKey] = cleanVal
            runCatching { sdkTrace?.putAttribute(cleanKey, cleanVal) }
        }

        fun putMetric(name: String, value: Long) {
            val cleanMetric = sanitizeKey(name)
            if (cleanMetric.isBlank()) return
            metrics[cleanMetric] = value
            runCatching { sdkTrace?.putMetric(cleanMetric, value) }
        }

        fun incrementMetric(name: String, by: Long = 1L) {
            val cleanMetric = sanitizeKey(name)
            if (cleanMetric.isBlank()) return
            metrics[cleanMetric] = (metrics[cleanMetric] ?: 0L) + by
            runCatching { sdkTrace?.incrementMetric(cleanMetric, by) }
        }

        fun stop(recordDurationMetric: Boolean = true) {
            if (!stopped.compareAndSet(false, true)) return
            if (recordDurationMetric && !metrics.containsKey("duration_ms")) {
                val elapsed = (SystemClock.elapsedRealtime() - startElapsedMs).coerceAtLeast(0L)
                putMetric("duration_ms", elapsed)
            }
            runCatching { sdkTrace?.stop() }
            recordEvent(
                PerfRecordedEvent(
                    traceName = traceName,
                    attributes = attrs.toMap(),
                    metrics = metrics.toMap()
                )
            )
        }
    }

    private fun firebasePerformanceOrNull(): FirebasePerformance? {
        return try {
            if (FirebaseApp.getApps(FirebaseApp.getInstance().applicationContext).isEmpty()) {
                null
            } else {
                Firebase.performance
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun isCollectionEnabled(): Boolean {
        return try {
            firebasePerformanceOrNull()?.isPerformanceCollectionEnabled ?: false
        } catch (_: Throwable) {
            false
        }
    }

    fun startTrace(
        name: String,
        attributes: Map<String, String> = emptyMap()
    ): ActiveTrace {
        val cleanName = sanitizeTraceName(name)
        val sdkTrace = runCatching {
            firebasePerformanceOrNull()?.newTrace(cleanName)
        }.onFailure { err ->
            AppLog.w(TAG, "Unable to create trace $cleanName", err)
        }.getOrNull()
        return ActiveTrace(cleanName, sdkTrace, attributes)
    }

    fun recordColdStartActivityCreated(hasDeepLink: Boolean, hasSharedIntent: Boolean) {
        if (!coldStartStarted.compareAndSet(false, true)) return
        activityCreateElapsedMs = SystemClock.elapsedRealtime()
        coldStartTrace = startTrace(
            name = "rentflow_cold_start",
            attributes = mapOf(
                "has_deep_link" to hasDeepLink.toString(),
                "has_shared_intent" to hasSharedIntent.toString()
            )
        )
    }

    fun recordFirstMeaningfulScreenRendered(
        screenName: String,
        roleName: String,
        isAuthenticated: Boolean
    ) {
        if (!coldStartCompleted.compareAndSet(false, true)) return
        val elapsedMs = (SystemClock.elapsedRealtime() - activityCreateElapsedMs).coerceAtLeast(0L)
        val trace = coldStartTrace ?: startTrace("rentflow_cold_start")
        trace.putAttribute("entry_screen", sanitizeScreenName(screenName))
        trace.putAttribute("role", sanitizeRoleName(roleName))
        trace.putAttribute("authenticated", isAuthenticated.toString())
        trace.putMetric("cold_start_ms", elapsedMs)
        trace.stop(recordDurationMetric = false)
        coldStartTrace = null
    }

    fun recordScreenLaunchLatency(
        screenName: String,
        roleName: String,
        firstFrameMs: Long
    ) {
        val trace = startTrace(
            name = "rentflow_screen_launch",
            attributes = mapOf(
                "screen" to sanitizeScreenName(screenName),
                "role" to sanitizeRoleName(roleName)
            )
        )
        trace.putMetric("first_frame_ms", firstFrameMs.coerceAtLeast(0L))
        trace.stop(recordDurationMetric = false)
    }

    fun recordScreenRenderFrameSummary(
        screenName: String,
        roleName: String,
        totalFrames: Long,
        slowFrames: Long,
        frozenFrames: Long,
        activeDurationMs: Long
    ) {
        val jankLevel = when {
            frozenFrames > 0L -> "heavy"
            totalFrames > 0L && (slowFrames * 100L / totalFrames) >= 20L -> "moderate"
            else -> "smooth"
        }
        val trace = startTrace(
            name = "rentflow_screen_render",
            attributes = mapOf(
                "screen" to sanitizeScreenName(screenName),
                "role" to sanitizeRoleName(roleName),
                "jank_level" to jankLevel
            )
        )
        trace.putMetric("total_frames", totalFrames.coerceAtLeast(0L))
        trace.putMetric("slow_frames", slowFrames.coerceAtLeast(0L))
        trace.putMetric("frozen_frames", frozenFrames.coerceAtLeast(0L))
        trace.putMetric("active_duration_ms", activeDurationMs.coerceAtLeast(0L))
        trace.stop(recordDurationMetric = false)
    }

    suspend fun <T> traceOperation(
        traceName: String,
        attributes: Map<String, String> = emptyMap(),
        block: suspend () -> T
    ): T {
        val trace = startTrace(traceName, attributes)
        var status = "success"
        try {
            return block()
        } catch (e: CancellationException) {
            status = "cancelled"
            throw e
        } catch (t: Throwable) {
            status = "error"
            throw t
        } finally {
            trace.putAttribute("status", status)
            trace.stop()
        }
    }

    suspend fun <T> traceResultOperation(
        traceName: String,
        attributes: Map<String, String> = emptyMap(),
        block: suspend () -> Result<T>
    ): Result<T> {
        val trace = startTrace(traceName, attributes)
        var status = "success"
        return try {
            val result = block()
            status = if (result.isSuccess) "success" else "failure"
            result
        } catch (e: CancellationException) {
            status = "cancelled"
            throw e
        } catch (t: Throwable) {
            status = "error"
            throw t
        } finally {
            trace.putAttribute("status", status)
            trace.stop()
        }
    }

    fun startHttpMetric(url: String, httpMethod: String): HttpMetric? {
        return runCatching {
            firebasePerformanceOrNull()?.newHttpMetric(url, httpMethod)?.apply { start() }
        }.getOrNull()
    }

    fun stopHttpMetric(
        metric: HttpMetric?,
        responseCode: Int? = null,
        requestPayloadBytes: Long? = null,
        responsePayloadBytes: Long? = null,
        attributes: Map<String, String> = emptyMap()
    ) {
        if (metric != null) {
            runCatching {
                responseCode?.let { metric.setHttpResponseCode(it) }
                requestPayloadBytes?.takeIf { it >= 0L }?.let { metric.setRequestPayloadSize(it) }
                responsePayloadBytes?.takeIf { it >= 0L }?.let { metric.setResponsePayloadSize(it) }
                var count = 0
                attributes.forEach { (k, v) ->
                    if (count < MAX_ATTR_COUNT) {
                        val ck = sanitizeKey(k)
                        if (ck.isNotBlank()) {
                            metric.putAttribute(ck, sanitizeValue(v))
                            count++
                        }
                    }
                }
                metric.stop()
            }
        }
    }

    private fun recordEvent(event: PerfRecordedEvent) {
        synchronized(recentEvents) {
            if (recentEvents.size >= MAX_RECENT_EVENTS) {
                recentEvents.removeFirst()
            }
            recentEvents.addLast(event)
        }
    }

    internal fun recentEventsSnapshot(): List<PerfRecordedEvent> =
        synchronized(recentEvents) { recentEvents.toList() }

    internal fun resetForTesting() {
        coldStartStarted.set(false)
        coldStartCompleted.set(false)
        coldStartTrace = null
        synchronized(recentEvents) {
            recentEvents.clear()
        }
    }

    internal fun sanitizeTraceName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .trimStart('_')
            .take(MAX_TRACE_NAME_LEN)
        return cleaned.ifBlank { "rentflow_custom_trace" }
    }

    internal fun sanitizeScreenName(raw: String): String {
        val cleaned = raw.trim().lowercase().replace(Regex("[^a-z0-9_]"), "_").take(50)
        return cleaned.ifBlank { "unknown_screen" }
    }

    internal fun sanitizeRoleName(raw: String): String {
        val cleaned = raw.trim().uppercase().replace(Regex("[^A-Z0-9_]"), "_").take(32)
        return cleaned.ifBlank { "GUEST" }
    }

    private fun sanitizeKey(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_]"), "_").take(MAX_ATTR_KEY_LEN)

    private fun sanitizeValue(raw: String): String =
        raw.trim().take(MAX_ATTR_VAL_LEN)
}
