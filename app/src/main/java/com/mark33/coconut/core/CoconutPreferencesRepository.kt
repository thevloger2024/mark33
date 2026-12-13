package com.mark33.coconut.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.coconutDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "coconut_local_prefs"
)

data class CoconutPreferences(
    val themeMode: CoconutThemeMode = CoconutThemeMode.TACTILE_DARK,
    val refreshInterval: TelemetryRefreshInterval = TelemetryRefreshInterval.SECONDS_15
)

interface PreferencesRepository {
    val preferencesFlow: Flow<CoconutPreferences>
    suspend fun setThemeMode(mode: CoconutThemeMode)
    suspend fun setRefreshInterval(interval: TelemetryRefreshInterval)
    suspend fun resetToDefaults()
}

class CoconutPreferencesRepository(
    private val context: Context
) : PreferencesRepository {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REFRESH_INTERVAL = stringPreferencesKey("telemetry_refresh_interval")
    }

    override val preferencesFlow: Flow<CoconutPreferences> = context.coconutDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_MODE]
            val themeMode = CoconutThemeMode.entries.firstOrNull { it.name == themeName }
                ?: CoconutThemeMode.TACTILE_DARK

            val intervalName = prefs[Keys.REFRESH_INTERVAL]
            val interval = TelemetryRefreshInterval.entries.firstOrNull { it.name == intervalName }
                ?: TelemetryRefreshInterval.SECONDS_15

            CoconutPreferences(
                themeMode = themeMode,
                refreshInterval = interval
            )
        }

    override suspend fun setThemeMode(mode: CoconutThemeMode) {
        context.coconutDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    override suspend fun setRefreshInterval(interval: TelemetryRefreshInterval) {
        context.coconutDataStore.edit { prefs ->
            prefs[Keys.REFRESH_INTERVAL] = interval.name
        }
    }

    override suspend fun resetToDefaults() {
        context.coconutDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
