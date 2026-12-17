package com.pixxelight.satmeasure.data.settings

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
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
        private val APP_LANGUAGE_KEY = stringPreferencesKey("app_language")

        private const val PREFS_CACHE_NAME = "satmeasure_ui_cache"
        private const val CACHE_KEY_THEME = "theme_mode"
        private const val CACHE_KEY_LANG = "app_language"
    }

    private val syncPrefs by lazy {
        context.getSharedPreferences(PREFS_CACHE_NAME, Context.MODE_PRIVATE)
    }

    fun getCachedThemeMode(): ThemeMode {
        val raw = syncPrefs.getString(CACHE_KEY_THEME, null) ?: return ThemeMode.SYSTEM
        return runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }

    fun getCachedLanguage(): String {
        val cached = syncPrefs.getString(CACHE_KEY_LANG, null)
        if (!cached.isNullOrBlank()) return cached
        val legacy = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        return if (legacy.contains("hi")) "hi" else "en"
    }

    val themeModeFlow: Flow<ThemeMode> = context.settingsDataStore.data.map { preferences ->
        val themeString = preferences[THEME_MODE_KEY] ?: getCachedThemeMode().name
        try {
            ThemeMode.valueOf(themeString)
        } catch (_: Exception) {
            ThemeMode.SYSTEM
        }
    }

    val appLanguageFlow: Flow<String> = context.settingsDataStore.data.map { preferences ->
        val stored = preferences[APP_LANGUAGE_KEY]
        if (!stored.isNullOrBlank()) {
            stored
        } else {
            getCachedLanguage()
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
        syncPrefs.edit().putString(CACHE_KEY_THEME, mode.name).apply()
        context.settingsDataStore.edit { preferences ->
            preferences[THEME_MODE_KEY] = mode.name
        }
    }

    suspend fun setAppLanguage(langTag: String) {
        val normalized = if (langTag.contains("hi")) "hi" else "en"
        syncPrefs.edit().putString(CACHE_KEY_LANG, normalized).apply()
        context.settingsDataStore.edit { preferences ->
            preferences[APP_LANGUAGE_KEY] = normalized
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
