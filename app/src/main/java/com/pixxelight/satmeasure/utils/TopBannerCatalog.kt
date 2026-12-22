package com.pixxelight.satmeasure.utils

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.graphics.vector.ImageVector
import com.pixxelight.satmeasure.ui.paywall.PaywallPlanOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TopBannerIconKey {
    PREMIUM,
    CLOUD,
    PDF,
    SEARCH,
    COORDINATES,
    MAP_STYLE,
    THEME,
    LANGUAGE,
    BRANDING,
    APP,
    WEBSITE,
    OFFER,
    SPARKLES,
    BELL;

    fun toImageVector(): ImageVector = when (this) {
        PREMIUM -> Icons.Rounded.WorkspacePremium
        CLOUD -> Icons.Rounded.CloudDone
        PDF -> Icons.Rounded.PictureAsPdf
        SEARCH -> Icons.Rounded.Search
        COORDINATES -> Icons.Rounded.MyLocation
        MAP_STYLE -> Icons.Rounded.Layers
        THEME -> Icons.Rounded.DarkMode
        LANGUAGE -> Icons.Rounded.Translate
        BRANDING -> Icons.Rounded.Badge
        APP -> Icons.Rounded.InstallMobile
        WEBSITE -> Icons.Rounded.Language
        OFFER -> Icons.Rounded.LocalOffer
        SPARKLES -> Icons.Rounded.AutoAwesome
        BELL -> Icons.Rounded.NotificationsActive
    }

    companion object {
        fun fromKey(raw: String?): TopBannerIconKey {
            if (raw.isNullOrBlank()) return BELL
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: BELL
        }
    }
}

enum class TopBannerActionType {
    PREMIUM_MONTHLY,
    PREMIUM_YEARLY,
    PREMIUM_LIFETIME,
    SAVED_AREAS,
    PDF_EXPORT,
    SEARCH_TEXT,
    SEARCH_COORDINATES,
    MAP_STYLE,
    THEME_MODE,
    LANGUAGE,
    PDF_BRANDING,
    CUSTOM;

    companion object {
        fun fromKey(raw: String?): TopBannerActionType {
            if (raw.isNullOrBlank()) return CUSTOM
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: CUSTOM
        }
    }
}

enum class TopBannerAudience {
    ALL,
    FREE_ONLY,
    PRO_ONLY;

    companion object {
        fun fromKey(raw: String?): TopBannerAudience {
            if (raw.isNullOrBlank()) return ALL
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: ALL
        }
    }
}

enum class SettingsSheetTarget {
    LANGUAGE,
    THEME
}

enum class SearchFocusTarget {
    PLACE,
    COORDINATES
}

/**
 * Lightweight one-shot deep-open bus used by Upper Toast actions to jump directly into
 * a specific sub-sheet (Language / Theme), Search field (Place / Coordinates), or Paywall plan.
 */
object PendingDeepOpenBus {
    private val _settingsSheet = MutableStateFlow<SettingsSheetTarget?>(null)
    val settingsSheet: StateFlow<SettingsSheetTarget?> = _settingsSheet.asStateFlow()

    private val _searchFocus = MutableStateFlow<SearchFocusTarget?>(null)
    val searchFocus: StateFlow<SearchFocusTarget?> = _searchFocus.asStateFlow()

    private val _paywallPlan = MutableStateFlow<PaywallPlanOption?>(null)
    val paywallPlan: StateFlow<PaywallPlanOption?> = _paywallPlan.asStateFlow()

    fun requestSettingsSheet(target: SettingsSheetTarget) {
        _settingsSheet.value = target
    }

    fun consumeSettingsSheet(): SettingsSheetTarget? {
        val current = _settingsSheet.value
        _settingsSheet.value = null
        return current
    }

    fun requestSearchFocus(target: SearchFocusTarget) {
        _searchFocus.value = target
    }

    fun consumeSearchFocus(): SearchFocusTarget? {
        val current = _searchFocus.value
        _searchFocus.value = null
        return current
    }

    fun requestPaywallPlan(plan: PaywallPlanOption) {
        _paywallPlan.value = plan
    }

    fun consumePaywallPlan(): PaywallPlanOption? {
        val current = _paywallPlan.value
        _paywallPlan.value = null
        return current
    }
}

data class LocalTopBannerPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val iconKey: TopBannerIconKey,
    val actionType: TopBannerActionType,
    val audience: TopBannerAudience = TopBannerAudience.ALL
)

/**
 * Complete catalog of built-in local Upper Toast notifications.
 * Every preset can be triggered locally (auto-scheduler) or launched remotely via Super Admin.
 */
object TopBannerCatalog {
    val allLocalPresets: List<LocalTopBannerPreset> = listOf(
        LocalTopBannerPreset(
            id = "local_premium_monthly",
            title = "Go Premium · Monthly Plan",
            subtitle = "Ad-free, unlimited cloud & HD PDFs",
            iconKey = TopBannerIconKey.PREMIUM,
            actionType = TopBannerActionType.PREMIUM_MONTHLY,
            audience = TopBannerAudience.FREE_ONLY
        ),
        LocalTopBannerPreset(
            id = "local_premium_yearly",
            title = "Save 36% with Yearly Premium",
            subtitle = "Most popular · Tap to view plan",
            iconKey = TopBannerIconKey.PREMIUM,
            actionType = TopBannerActionType.PREMIUM_YEARLY,
            audience = TopBannerAudience.FREE_ONLY
        ),
        LocalTopBannerPreset(
            id = "local_premium_lifetime",
            title = "Unlock Lifetime Premium Once",
            subtitle = "Pay once, own all Pro tools forever",
            iconKey = TopBannerIconKey.SPARKLES,
            actionType = TopBannerActionType.PREMIUM_LIFETIME,
            audience = TopBannerAudience.FREE_ONLY
        ),
        LocalTopBannerPreset(
            id = "local_saved_areas",
            title = "Save your land plots on cloud",
            subtitle = "Access anytime · Tap to open Saved Areas",
            iconKey = TopBannerIconKey.CLOUD,
            actionType = TopBannerActionType.SAVED_AREAS
        ),
        LocalTopBannerPreset(
            id = "local_pdf_export",
            title = "Export HD A4 PDF Reports",
            subtitle = "Share satellite map & Bigha summary",
            iconKey = TopBannerIconKey.PDF,
            actionType = TopBannerActionType.PDF_EXPORT
        ),
        LocalTopBannerPreset(
            id = "local_search_text",
            title = "Find any village or city fast",
            subtitle = "Tap to search places on the map",
            iconKey = TopBannerIconKey.SEARCH,
            actionType = TopBannerActionType.SEARCH_TEXT
        ),
        LocalTopBannerPreset(
            id = "local_search_coordinates",
            title = "Jump to exact GPS coordinates",
            subtitle = "Paste Lat, Lng from Google Maps",
            iconKey = TopBannerIconKey.COORDINATES,
            actionType = TopBannerActionType.SEARCH_COORDINATES
        ),
        LocalTopBannerPreset(
            id = "local_map_style",
            title = "Switch Satellite, Hybrid & Terrain",
            subtitle = "Tap to change your map style",
            iconKey = TopBannerIconKey.MAP_STYLE,
            actionType = TopBannerActionType.MAP_STYLE
        ),
        LocalTopBannerPreset(
            id = "local_theme_mode",
            title = "Try Light & Dark field mode",
            subtitle = "Tap to switch app theme",
            iconKey = TopBannerIconKey.THEME,
            actionType = TopBannerActionType.THEME_MODE
        ),
        LocalTopBannerPreset(
            id = "local_language",
            title = "Use PinPlot in 13 languages",
            subtitle = "Hindi, Marathi, Gujarati & more",
            iconKey = TopBannerIconKey.LANGUAGE,
            actionType = TopBannerActionType.LANGUAGE
        ),
        LocalTopBannerPreset(
            id = "local_pdf_branding",
            title = "Add your logo to A4 PDFs",
            subtitle = "Custom agency name & phone on reports",
            iconKey = TopBannerIconKey.BRANDING,
            actionType = TopBannerActionType.PDF_BRANDING
        )
    )

    fun presetFor(actionType: TopBannerActionType): LocalTopBannerPreset? =
        allLocalPresets.firstOrNull { it.actionType == actionType }
}
