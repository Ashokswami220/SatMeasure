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

/**
 * Debug-only subscription simulator so developers can preview every Premium screen state
 * (Free, Monthly, Yearly, Yearly Expiring Soon, Lifetime) without real store purchases.
 * Always resolves to [NONE] in release builds.
 */
enum class DebugPlanOverride {
    NONE,
    FREE,
    MONTHLY,
    YEARLY,
    YEARLY_EXPIRING,
    LIFETIME
}

/**
 * Debug-only currency preview override to inspect INR vs USD pricing cards locally.
 * Always resolves to [AUTO] in release builds.
 */
enum class DebugCurrencyOverride {
    AUTO,
    INR,
    USD
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    companion object {
        private val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
        private val HAPTICS_KEY = booleanPreferencesKey("haptics_enabled")
        private val DEBUG_FORCE_PRO_KEY = booleanPreferencesKey("debug_force_pro")
        private val DEBUG_PLAN_OVERRIDE_KEY = stringPreferencesKey("debug_plan_override")
        private val DEBUG_CURRENCY_OVERRIDE_KEY = stringPreferencesKey("debug_currency_override")
        private val APP_LANGUAGE_KEY = stringPreferencesKey("app_language")
        private val DISMISSED_BANNER_ID_KEY = stringPreferencesKey("dismissed_banner_id")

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
        if (!cached.isNullOrBlank()) return AppLanguages.normalizeTag(cached)
        val legacy = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        return AppLanguages.normalizeTag(legacy.substringBefore(','))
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

    val dismissedBannerIdFlow: Flow<String> = context.settingsDataStore.data.map { preferences ->
        preferences[DISMISSED_BANNER_ID_KEY].orEmpty()
    }

    suspend fun setDismissedBannerId(bannerId: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[DISMISSED_BANNER_ID_KEY] = bannerId
        }
    }

    val hapticsFlow: Flow<Boolean> = context.settingsDataStore.data.map { preferences ->
        preferences[HAPTICS_KEY] ?: true
    }

    val debugPlanOverrideFlow: Flow<DebugPlanOverride> = context.settingsDataStore.data.map { preferences ->
        if (!BuildConfig.DEBUG) {
            DebugPlanOverride.NONE
        } else {
            val stored = preferences[DEBUG_PLAN_OVERRIDE_KEY]
            if (!stored.isNullOrBlank()) {
                runCatching { DebugPlanOverride.valueOf(stored) }.getOrDefault(DebugPlanOverride.NONE)
            } else if (preferences[DEBUG_FORCE_PRO_KEY] == true) {
                DebugPlanOverride.YEARLY
            } else {
                DebugPlanOverride.NONE
            }
        }
    }

    val debugCurrencyOverrideFlow: Flow<DebugCurrencyOverride> = context.settingsDataStore.data.map { preferences ->
        if (!BuildConfig.DEBUG) {
            DebugCurrencyOverride.AUTO
        } else {
            val stored = preferences[DEBUG_CURRENCY_OVERRIDE_KEY]
            if (!stored.isNullOrBlank()) {
                runCatching { DebugCurrencyOverride.valueOf(stored) }.getOrDefault(DebugCurrencyOverride.AUTO)
            } else {
                DebugCurrencyOverride.AUTO
            }
        }
    }

    val debugForceProFlow: Flow<Boolean> = debugPlanOverrideFlow.map { override ->
        override == DebugPlanOverride.MONTHLY ||
            override == DebugPlanOverride.YEARLY ||
            override == DebugPlanOverride.YEARLY_EXPIRING ||
            override == DebugPlanOverride.LIFETIME
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        syncPrefs.edit().putString(CACHE_KEY_THEME, mode.name).apply()
        context.settingsDataStore.edit { preferences ->
            preferences[THEME_MODE_KEY] = mode.name
        }
    }

    suspend fun setAppLanguage(langTag: String) {
        val normalized = AppLanguages.normalizeTag(langTag)
        syncPrefs.edit().putString(CACHE_KEY_LANG, normalized).apply()
        context.settingsDataStore.edit { preferences ->
            preferences[APP_LANGUAGE_KEY] = normalized
        }
    }

    suspend fun setHaptics(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[HAPTICS_KEY] = enabled
        }
    }

    suspend fun setDebugPlanOverride(override: DebugPlanOverride) {
        if (!BuildConfig.DEBUG) return
        context.settingsDataStore.edit { preferences ->
            preferences[DEBUG_PLAN_OVERRIDE_KEY] = override.name
            preferences[DEBUG_FORCE_PRO_KEY] = override != DebugPlanOverride.NONE && override != DebugPlanOverride.FREE
        }
    }

    suspend fun setDebugCurrencyOverride(override: DebugCurrencyOverride) {
        if (!BuildConfig.DEBUG) return
        context.settingsDataStore.edit { preferences ->
            preferences[DEBUG_CURRENCY_OVERRIDE_KEY] = override.name
        }
    }

    suspend fun setDebugForcePro(enabled: Boolean) {
        setDebugPlanOverride(if (enabled) DebugPlanOverride.YEARLY else DebugPlanOverride.NONE)
    }
}
