package com.pixxelight.satmeasure.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pixxelight.satmeasure.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    companion object {
        private val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
        private val DYNAMIC_COLOR_KEY = booleanPreferencesKey("dynamic_color")
        private val HAPTICS_KEY = booleanPreferencesKey("haptics_enabled")
        private val DEBUG_FORCE_PRO_KEY = booleanPreferencesKey("debug_force_pro")
    }

    val themeModeFlow: Flow<ThemeMode> = context.settingsDataStore.data.map { preferences ->
        val themeString = preferences[THEME_MODE_KEY] ?: ThemeMode.SYSTEM.name
        try {
            ThemeMode.valueOf(themeString)
        } catch (_: Exception) {
            ThemeMode.SYSTEM
        }
    }

    val dynamicColorFlow: Flow<Boolean> = context.settingsDataStore.data.map { preferences ->
        preferences[DYNAMIC_COLOR_KEY] ?: false
    }

    val hapticsFlow: Flow<Boolean> = context.settingsDataStore.data.map { preferences ->
        preferences[HAPTICS_KEY] ?: true
    }

    /**
     * Phase 2/3 debug-only switch to test Pro vs Free flows before Play Billing is wired in Phase 4.
     * Always emits false in release builds.
     */
    val debugForceProFlow: Flow<Boolean> = context.settingsDataStore.data.map { preferences ->
        if (BuildConfig.DEBUG) preferences[DEBUG_FORCE_PRO_KEY] ?: false else false
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[THEME_MODE_KEY] = mode.name
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[DYNAMIC_COLOR_KEY] = enabled
        }
    }

    suspend fun setHaptics(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[HAPTICS_KEY] = enabled
        }
    }

    suspend fun setDebugForcePro(enabled: Boolean) {
        if (!BuildConfig.DEBUG) return
        context.settingsDataStore.edit { preferences ->
            preferences[DEBUG_FORCE_PRO_KEY] = enabled
        }
    }
}
