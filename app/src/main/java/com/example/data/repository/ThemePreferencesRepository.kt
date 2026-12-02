package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.rentFlowDataStore by preferencesDataStore(name = "rentflow_prefs")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

class ThemePreferencesRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")

    val themeMode: Flow<ThemeMode> = context.rentFlowDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            val raw = prefs[themeKey]
            ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.LIGHT
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.rentFlowDataStore.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }

    suspend fun clearAll() {
        context.rentFlowDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
