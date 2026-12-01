package com.example.data.security

import android.content.Context
import com.example.data.notifications.RentReminderDeliveryLedger
import com.example.data.repository.MpesaCapturePreferencesRepository
import com.example.data.repository.SecurityPreferencesRepository
import com.example.data.repository.ThemePreferencesRepository
import java.io.File
import java.util.Locale

/**
 * Cleans up exported PDFs/CSVs, cached PDF previews, temporary scan bitmaps,
 * and local preference stores on manual cache wipe, sign-out, or account deletion.
 */
object LocalCacheCleanupHelper {

    private fun sensitiveCacheTargets(context: Context): List<File> {
        val cacheDir = context.applicationContext.cacheDir ?: return emptyList()
        val targets = mutableListOf<File>()
        val exportsDir = File(cacheDir, "exports")
        if (exportsDir.exists()) targets += exportsDir
        val coilCache = File(cacheDir, "image_cache")
        if (coilCache.exists()) targets += coilCache

        cacheDir.listFiles()?.forEach { file ->
            val name = file.name
            val isPreviewOrTemp = name.startsWith("preview_") ||
                name.startsWith("scan_") ||
                name.startsWith("personal_data_") ||
                name.endsWith(".pdf", ignoreCase = true) ||
                name.endsWith(".csv", ignoreCase = true)
            if (isPreviewOrTemp && file !in targets) {
                targets += file
            }
        }
        return targets
    }

    fun calculateReclaimableCacheBytes(context: Context): Long {
        return sensitiveCacheTargets(context).sumOf { fileOrDir ->
            directorySizeBytes(fileOrDir)
        }
    }

    fun clearSensitiveLocalCaches(context: Context): Int {
        var deletedCount = 0
        sensitiveCacheTargets(context).forEach { target ->
            deletedCount += deleteRecursivelyCounting(target)
        }
        return deletedCount
    }

    suspend fun clearAllAppPreferencesOnAccountDeletion(context: Context) {
        val appCtx = context.applicationContext
        runCatching { SecurityPreferencesRepository(appCtx).clearAll() }
        runCatching { MpesaCapturePreferencesRepository(appCtx).clearAll() }
        runCatching { ThemePreferencesRepository(appCtx).clearAll() }
        runCatching { RentReminderDeliveryLedger.clearAll(appCtx) }
        clearSensitiveLocalCaches(appCtx)
    }

    fun formatByteSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        if (safe == 0L) return "0 KB"
        val kb = safe / 1024.0
        if (kb < 1024.0) {
            val roundedKb = kb.coerceAtLeast(1.0).toInt()
            return "$roundedKb KB"
        }
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }

    private fun directorySizeBytes(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { directorySizeBytes(it) } ?: 0L
    }

    private fun deleteRecursivelyCounting(file: File): Int {
        if (!file.exists()) return 0
        var count = 0
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                count += deleteRecursivelyCounting(child)
            }
        }
        if (file.delete()) {
            count += 1
        }
        return count
    }
}
