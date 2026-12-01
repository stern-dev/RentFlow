package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Stable
class SensitiveScreenController {
    var activeCount by mutableIntStateOf(0)
        private set

    val isSensitiveActive: Boolean
        get() = activeCount > 0

    fun acquire() {
        activeCount += 1
    }

    fun release() {
        activeCount = (activeCount - 1).coerceAtLeast(0)
    }
}

val LocalSensitiveScreenController = compositionLocalOf<SensitiveScreenController?> { null }

@Composable
fun ProvideSensitiveScreenController(
    controller: SensitiveScreenController = remember { SensitiveScreenController() },
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalSensitiveScreenController provides controller) {
        content()
    }
}

/**
 * Registers the calling composable as a sensitive view while active on screen,
 * enabling Window FLAG_SECURE when Screen Privacy protection is enabled.
 */
@Composable
fun SensitiveScreenScopeEffect(enabled: Boolean = true) {
    val controller = LocalSensitiveScreenController.current ?: return
    DisposableEffect(controller, enabled) {
        if (enabled) {
            controller.acquire()
        }
        onDispose {
            if (enabled) {
                controller.release()
            }
        }
    }
}
