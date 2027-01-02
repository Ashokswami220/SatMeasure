package com.pixxelight.satmeasure.utils

import android.content.Context
import androidx.annotation.StringRes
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
import com.pixxelight.satmeasure.R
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
    REFERRAL_INVITE,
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
 * Local 25% auto-discount offer triggered for high-intent free users (calculated area +
 * visited paywall + watched rewarded ad). Wires directly into RevenueCat offeringId + Paywall UI.
 */
data class LocalAutoDiscountOffer(
    val plan: PaywallPlanOption,
    val discountPercent: Int = 25,
    val offeringId: String,
    val title: String,
    val subtitle: String
)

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

    private val _localAutoDiscount = MutableStateFlow<LocalAutoDiscountOffer?>(null)
    val localAutoDiscount: StateFlow<LocalAutoDiscountOffer?> = _localAutoDiscount.asStateFlow()

    private val _notificationRoute = MutableStateFlow<String?>(null)
    val notificationRoute: StateFlow<String?> = _notificationRoute.asStateFlow()

    fun requestNotificationRoute(route: String) {
        _notificationRoute.value = route
    }

    fun consumeNotificationRoute(): String? {
        val current = _notificationRoute.value
        _notificationRoute.value = null
        return current
    }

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

    fun setLocalAutoDiscount(offer: LocalAutoDiscountOffer?) {
        _localAutoDiscount.value = offer
    }

    fun clearLocalAutoDiscount() {
        _localAutoDiscount.value = null
    }
}

data class LocalTopBannerPreset(
    val id: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val subtitleRes: Int,
    val iconKey: TopBannerIconKey,
    val actionType: TopBannerActionType,
    val audience: TopBannerAudience = TopBannerAudience.ALL
)

/**
 * Complete catalog of built-in local Upper Toast notifications across all 13 app languages.
 * Every preset can be triggered locally (auto-scheduler) or launched remotely via Super Admin.
 */
object TopBannerCatalog {
    val allLocalPresets: List<LocalTopBannerPreset> = listOf(
        LocalTopBannerPreset(
            id = "local_premium_monthly",
            titleRes = R.string.banner_premium_monthly_title,
            subtitleRes = R.string.banner_premium_monthly_sub,
            iconKey = TopBannerIconKey.PREMIUM,
            actionType = TopBannerActionType.PREMIUM_MONTHLY,
            audience = TopBannerAudience.FREE_ONLY
        ),
        LocalTopBannerPreset(
            id = "local_premium_yearly",
            titleRes = R.string.banner_premium_yearly_title,
            subtitleRes = R.string.banner_premium_yearly_sub,
            iconKey = TopBannerIconKey.PREMIUM,
            actionType = TopBannerActionType.PREMIUM_YEARLY,
            audience = TopBannerAudience.FREE_ONLY
        ),
        LocalTopBannerPreset(
            id = "local_premium_lifetime",
            titleRes = R.string.banner_premium_lifetime_title,
            subtitleRes = R.string.banner_premium_lifetime_sub,
            iconKey = TopBannerIconKey.SPARKLES,
            actionType = TopBannerActionType.PREMIUM_LIFETIME,
            audience = TopBannerAudience.FREE_ONLY
        ),
        LocalTopBannerPreset(
            id = "local_saved_areas",
            titleRes = R.string.banner_saved_areas_title,
            subtitleRes = R.string.banner_saved_areas_sub,
            iconKey = TopBannerIconKey.CLOUD,
            actionType = TopBannerActionType.SAVED_AREAS
        ),
        LocalTopBannerPreset(
            id = "local_pdf_export",
            titleRes = R.string.banner_pdf_export_title,
            subtitleRes = R.string.banner_pdf_export_sub,
            iconKey = TopBannerIconKey.PDF,
            actionType = TopBannerActionType.PDF_EXPORT
        ),
        LocalTopBannerPreset(
            id = "local_search_text",
            titleRes = R.string.banner_search_text_title,
            subtitleRes = R.string.banner_search_text_sub,
            iconKey = TopBannerIconKey.SEARCH,
            actionType = TopBannerActionType.SEARCH_TEXT
        ),
        LocalTopBannerPreset(
            id = "local_search_coordinates",
            titleRes = R.string.banner_search_coords_title,
            subtitleRes = R.string.banner_search_coords_sub,
            iconKey = TopBannerIconKey.COORDINATES,
            actionType = TopBannerActionType.SEARCH_COORDINATES
        ),
        LocalTopBannerPreset(
            id = "local_map_style",
            titleRes = R.string.banner_map_style_title,
            subtitleRes = R.string.banner_map_style_sub,
            iconKey = TopBannerIconKey.MAP_STYLE,
            actionType = TopBannerActionType.MAP_STYLE
        ),
        LocalTopBannerPreset(
            id = "local_theme_mode",
            titleRes = R.string.banner_theme_mode_title,
            subtitleRes = R.string.banner_theme_mode_sub,
            iconKey = TopBannerIconKey.THEME,
            actionType = TopBannerActionType.THEME_MODE
        ),
        LocalTopBannerPreset(
            id = "local_language",
            titleRes = R.string.banner_language_title,
            subtitleRes = R.string.banner_language_sub,
            iconKey = TopBannerIconKey.LANGUAGE,
            actionType = TopBannerActionType.LANGUAGE
        ),
        LocalTopBannerPreset(
            id = "local_pdf_branding",
            titleRes = R.string.banner_pdf_branding_title,
            subtitleRes = R.string.banner_pdf_branding_sub,
            iconKey = TopBannerIconKey.BRANDING,
            actionType = TopBannerActionType.PDF_BRANDING
        )
    )

    fun presetFor(actionType: TopBannerActionType): LocalTopBannerPreset? =
        allLocalPresets.firstOrNull { it.actionType == actionType }

    fun resolveLocalizedText(
        context: Context,
        actionType: TopBannerActionType
    ): Pair<String, String>? {
        val preset = presetFor(actionType) ?: return null
        return context.getString(preset.titleRes) to context.getString(preset.subtitleRes)
    }

    fun autoDiscountOfferingId(plan: PaywallPlanOption): String = when (plan) {
        PaywallPlanOption.MONTHLY -> "auto_discount_monthly"
        PaywallPlanOption.YEARLY -> "auto_discount_yearly"
        PaywallPlanOption.LIFETIME -> "auto_discount_lifetime"
    }

    fun actionTypeForPlan(plan: PaywallPlanOption): TopBannerActionType = when (plan) {
        PaywallPlanOption.MONTHLY -> TopBannerActionType.PREMIUM_MONTHLY
        PaywallPlanOption.YEARLY -> TopBannerActionType.PREMIUM_YEARLY
        PaywallPlanOption.LIFETIME -> TopBannerActionType.PREMIUM_LIFETIME
    }

    fun resolveAutoDiscountOffer(
        context: Context,
        plan: PaywallPlanOption,
        discountPercent: Int = 25
    ): LocalAutoDiscountOffer {
        val actionType = actionTypeForPlan(plan)
        val localized = resolveLocalizedText(context, actionType)
        val title = localized?.first ?: "Special Premium Offer"
        val baseSub = localized?.second.orEmpty()
        val subtitle = if (baseSub.isNotBlank()) {
            "$discountPercent% OFF · $baseSub"
        } else {
            "$discountPercent% OFF"
        }
        return LocalAutoDiscountOffer(
            plan = plan,
            discountPercent = discountPercent,
            offeringId = autoDiscountOfferingId(plan),
            title = title,
            subtitle = subtitle
        )
    }
}
