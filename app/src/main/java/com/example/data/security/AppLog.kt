package com.example.data.security

import android.util.Log
import com.example.BuildConfig

/**
 * Release-safe application logger.
 * Suppresses verbose debug logs in release builds and redacts emails, phone numbers,
 * and tokens before writing warnings or errors to logcat.
 */
object AppLog {
    fun d(tag: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(tag, message)
        }
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG) {
            if (throwable != null) Log.w(tag, message, throwable) else Log.w(tag, message)
        } else {
            val safeMessage = PrivacyRedaction.redactLogText(message)
            val suffix = throwable?.let {
                " (${it::class.java.simpleName}: ${PrivacyRedaction.redactLogText(it.message)})"
            }.orEmpty()
            Log.w(tag, "$safeMessage$suffix")
        }
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG) {
            if (throwable != null) Log.e(tag, message, throwable) else Log.e(tag, message)
        } else {
            val safeMessage = PrivacyRedaction.redactLogText(message)
            val suffix = throwable?.let {
                " (${it::class.java.simpleName}: ${PrivacyRedaction.redactLogText(it.message)})"
            }.orEmpty()
            Log.e(tag, "$safeMessage$suffix")
        }
    }
}
