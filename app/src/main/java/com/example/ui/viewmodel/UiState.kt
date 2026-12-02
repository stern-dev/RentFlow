package com.example.ui.viewmodel

import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.performance.PerformanceMonitor
import com.example.data.security.AppLog
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun <T> Flow<T>.asUiState(tag: String, fallbackError: String): Flow<UiState<T>> = flow {
    val trace = PerformanceMonitor.startTrace(
        name = "firestore_stream_first_sync",
        attributes = mapOf("vm_scope" to tag)
    )
    var settled = false
    try {
        collect { value ->
            if (!settled) {
                settled = true
                trace.putAttribute("status", "success")
                trace.stop()
            }
            emit(UiState.Success(value))
        }
        if (!settled) {
            settled = true
            trace.putAttribute("status", "empty")
            trace.stop()
        }
    } catch (error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) {
            if (!settled) {
                settled = true
                trace.putAttribute("status", "cancelled")
                trace.stop()
            }
            throw error
        }
        if (!settled) {
            settled = true
            trace.putAttribute("status", "error")
            trace.stop()
        }
        val rootError = firestoreError ?: error
        AppLog.w(tag, fallbackError, rootError)
        emit(UiState.Error(friendlyFirestoreMessage(rootError, fallbackError)))
    }
}

