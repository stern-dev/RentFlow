package com.example.data.firebase

import com.example.BuildConfig
import com.example.data.security.AppLog
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    if (!BuildConfig.DEBUG) {
        val summary = JSONObject().apply {
            put("operationType", operationType.value)
            put("path", path)
            put("error", rootError.message ?: rootError::class.java.simpleName)
        }.toString()
        AppLog.e("FirestoreError", "Firestore Error: $summary")
        return summary
    }

    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    AppLog.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun <T> Flow<T>.guardFirestoreReads(
    operationType: OperationType,
    path: String
): Flow<T> = catch { error ->
    val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val rootError = firestoreError ?: error
    handleFirestoreError(rootError, operationType, path)
    throw rootError
}

fun friendlyFirestoreMessage(error: Throwable, fallback: String): String {
    val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    val raw = firestoreError?.message ?: error.message ?: fallback
    return when {
        raw.contains("Quota exceeded", ignoreCase = true) ->
            "Daily Firestore quota reached. Quota resets tomorrow."
        raw.contains("PERMISSION_DENIED", ignoreCase = true) ->
            "You do not have permission for this operation."
        raw.contains("UNAVAILABLE", ignoreCase = true) ->
            "Network unavailable. Changes will sync when reconnected."
        else -> raw.ifBlank { fallback }
    }
}
