package com.example.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private val AiryGlideEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Stable
class DashboardEntranceRegistry {
    private val playedKeys = mutableSetOf<String>()

    fun consumeShouldPlay(dashboardKey: String): Boolean {
        return playedKeys.add(dashboardKey)
    }

    fun hasPlayed(dashboardKey: String): Boolean = dashboardKey in playedKeys
}

val LocalDashboardEntranceRegistry = compositionLocalOf<DashboardEntranceRegistry?> { null }

@Composable
fun rememberShouldPlayDashboardEntrance(dashboardKey: String): Boolean {
    val registry = LocalDashboardEntranceRegistry.current
    return remember(registry, dashboardKey) {
        registry?.consumeShouldPlay(dashboardKey) ?: true
    }
}

internal fun isSystemAnimatorEnabled(context: Context): Boolean {
    return try {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale > 0f
    } catch (_: Throwable) {
        true
    }
}

@Composable
fun Modifier.staggeredDashboardEntrance(
    index: Int,
    enabled: Boolean = true,
    stepDelayMs: Int = 55,
    durationMs: Int = 420,
    maxStaggerIndex: Int = 7,
    offsetDistance: Dp = 24.dp
): Modifier {
    val context = LocalContext.current
    val animationsEnabled = remember(context) { isSystemAnimatorEnabled(context) }
    val shouldAnimate = enabled && animationsEnabled
    val progress = remember { Animatable(if (shouldAnimate) 0f else 1f) }

    LaunchedEffect(shouldAnimate) {
        if (shouldAnimate) {
            if (progress.value < 1f) {
                val boundedIndex = index.coerceAtLeast(0)
                val isBelowFold = boundedIndex > maxStaggerIndex
                val delayMs = if (isBelowFold) 0 else boundedIndex * stepDelayMs
                val effectiveDuration = if (isBelowFold) 260 else durationMs
                if (delayMs > 0) delay(delayMs.toLong())
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = effectiveDuration,
                        easing = AiryGlideEasing
                    )
                )
            }
        } else {
            progress.snapTo(1f)
        }
    }

    val distancePx = with(LocalDensity.current) { offsetDistance.toPx() }
    return this.graphicsLayer {
        val t = progress.value
        alpha = t
        translationY = (1f - t) * distancePx
    }
}
