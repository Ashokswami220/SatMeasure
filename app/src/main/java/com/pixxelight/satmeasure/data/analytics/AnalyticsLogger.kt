package com.pixxelight.satmeasure.data.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.pixxelight.satmeasure.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight funnel analytics & Crashlytics diagnostic wrapper.
 * Tracks key product funnel events (measure -> save -> pdf -> paywall -> purchase)
 * and attaches anonymous non-PII diagnostic keys to Crashlytics reports.
 */
@Singleton
class AnalyticsLogger @Inject constructor(
    @ApplicationContext context: Context
) {
    private val analytics: FirebaseAnalytics? = runCatching {
        FirebaseAnalytics.getInstance(context)
    }.getOrNull()

    private val crashlytics: FirebaseCrashlytics? = runCatching {
        FirebaseCrashlytics.getInstance().apply {
            isCrashlyticsCollectionEnabled = !BuildConfig.DEBUG
        }
    }.getOrNull()

    fun setUserContext(uid: String?, isPro: Boolean, plan: String) {
        runCatching {
            crashlytics?.setUserId(uid.orEmpty())
            crashlytics?.setCustomKey("is_pro", isPro)
            crashlytics?.setCustomKey("plan", plan)
            analytics?.setUserProperty("plan", plan)
        }
    }

    fun logPlotSaved(isUpdate: Boolean, pointCount: Int) {
        logEvent("plot_saved") {
            putBoolean("is_update", isUpdate)
            putInt("point_count", pointCount)
        }
    }

    fun logPdfExported(isPro: Boolean, hasBranding: Boolean) {
        logEvent("pdf_exported") {
            putBoolean("is_pro", isPro)
            putBoolean("has_branding", hasBranding)
        }
    }

    fun logPaywallOpened(source: String) {
        logEvent("paywall_opened") {
            putString("source", source)
        }
    }

    fun logPurchaseCompleted(planOption: String) {
        logEvent("purchase_completed") {
            putString("plan_option", planOption)
        }
    }

    fun logRewardedAdOutcome(placement: String, outcome: String) {
        logEvent("rewarded_ad_outcome") {
            putString("placement", placement)
            putString("outcome", outcome)
        }
    }

    fun recordNonFatal(throwable: Throwable, contextMessage: String? = null) {
        runCatching {
            if (!contextMessage.isNullOrBlank()) {
                crashlytics?.log(contextMessage)
            }
            crashlytics?.recordException(throwable)
        }
    }

    private inline fun logEvent(name: String, block: Bundle.() -> Unit) {
        runCatching {
            val bundle = Bundle().apply(block)
            analytics?.logEvent(name, bundle)
        }
    }
}
