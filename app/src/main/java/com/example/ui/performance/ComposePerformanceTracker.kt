package com.example.ui.performance

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.util.SparseIntArray
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.FrameMetricsAggregator
import com.example.data.performance.PerformanceMonitor

private const val SLOW_FRAME_THRESHOLD_MS = 16
private const val FROZEN_FRAME_THRESHOLD_MS = 700

/**
 * Reports system Time-To-Full-Display via [ReportDrawnWhen] and concludes the cold-start
 * Firebase Performance trace once the first non-loading screen for the user's role finishes
 * composing and renders its initial frame.
 */
@Composable
fun ReportRentFlowStartupReady(
    ready: Boolean,
    entryScreen: String,
    roleName: String,
    isAuthenticated: Boolean
) {
    ReportDrawnWhen { ready }
    LaunchedEffect(ready, entryScreen, roleName, isAuthenticated) {
        if (ready) {
            withFrameNanos { }
            PerformanceMonitor.recordFirstMeaningfulScreenRendered(
                screenName = entryScreen,
                roleName = roleName,
                isAuthenticated = isAuthenticated
            )
        }
    }
}

/**
 * Instruments a Jetpack Compose destination or overlay across all user roles with:
 * 1. First-frame composition-to-draw latency (`rentflow_screen_launch`)
 * 2. Hardware frame timing aggregation via [FrameMetricsAggregator] (`rentflow_screen_render`)
 */
@Composable
fun TrackScreenPerformance(
    screenName: String,
    roleName: String
) {
    val context = LocalContext.current
    val activity = context.findHostActivity()

    LaunchedEffect(screenName, roleName) {
        val startNanos = System.nanoTime()
        withFrameNanos { frameNanos ->
            val firstFrameMs = ((frameNanos - startNanos).coerceAtLeast(0L)) / 1_000_000L
            PerformanceMonitor.recordScreenLaunchLatency(
                screenName = screenName,
                roleName = roleName,
                firstFrameMs = firstFrameMs
            )
        }
    }

    DisposableEffect(activity, screenName, roleName) {
        val enteredAtMs = SystemClock.elapsedRealtime()
        val aggregator = if (activity != null) {
            runCatching {
                FrameMetricsAggregator(FrameMetricsAggregator.TOTAL_DURATION).apply {
                    add(activity)
                }
            }.getOrNull()
        } else {
            null
        }

        onDispose {
            val activeDurationMs = (SystemClock.elapsedRealtime() - enteredAtMs).coerceAtLeast(0L)
            var totalFrames = 0L
            var slowFrames = 0L
            var frozenFrames = 0L

            if (aggregator != null && activity != null) {
                runCatching {
                    val arrays = aggregator.remove(activity)
                    val totalDurations: SparseIntArray? = arrays?.getOrNull(FrameMetricsAggregator.TOTAL_INDEX)
                    if (totalDurations != null) {
                        for (i in 0 until totalDurations.size()) {
                            val durationMs = totalDurations.keyAt(i)
                            val count = totalDurations.valueAt(i).toLong().coerceAtLeast(0L)
                            totalFrames += count
                            if (durationMs > SLOW_FRAME_THRESHOLD_MS) {
                                slowFrames += count
                            }
                            if (durationMs >= FROZEN_FRAME_THRESHOLD_MS) {
                                frozenFrames += count
                            }
                        }
                    }
                    aggregator.reset()
                }
            }

            PerformanceMonitor.recordScreenRenderFrameSummary(
                screenName = screenName,
                roleName = roleName,
                totalFrames = totalFrames,
                slowFrames = slowFrames,
                frozenFrames = frozenFrames,
                activeDurationMs = activeDurationMs
            )
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
