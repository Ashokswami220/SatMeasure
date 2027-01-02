package com.pixxelight.satmeasure.data.referral

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.provider.Settings
import android.util.Log
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import com.pixxelight.satmeasure.domain.referral.ReferralPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class PendingReferralAttribution(
    val code: String,
    val source: String,
    val linkOpenedAtMillis: Long?,
    val installedAtMillis: Long?
)

/**
 * Captures and persists referral attribution from both:
 * 1. Google Play Install Referrer API (automatic, one-time on first launch)
 * 2. Direct deep links (`https://pinplot.pixxelight.com/r/ABC123`)
 *
 * Also computes a deterministic, one-way SHA-256 device hash used by the server
 * to enforce one welcome reward per physical device across multiple Google accounts.
 */
@Singleton
class InstallReferrerCapture @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "InstallReferrerCapture"
        private const val PREFS_NAME = "pinplot_referral_prefs"
        private const val KEY_CHECKED_INSTALL_REFERRER = "checked_install_referrer"
        private const val KEY_PENDING_CODE = "pending_code"
        private const val KEY_PENDING_SOURCE = "pending_source"
        private const val KEY_PENDING_LINK_OPENED_MS = "pending_link_opened_ms"
        private const val KEY_PENDING_INSTALLED_MS = "pending_installed_ms"
        private const val KEY_CLAIMED_DONE = "claimed_done"
    }

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Queries Google Play Install Referrer once per install without blocking the UI thread.
     */
    fun captureFromPlayStoreIfNeeded(onCaptured: (() -> Unit)? = null) {
        if (prefs.getBoolean(KEY_CHECKED_INSTALL_REFERRER, false)) return

        runCatching {
            val client = InstallReferrerClient.newBuilder(context).build()
            client.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(responseCode: Int) {
                    try {
                        if (responseCode == InstallReferrerClient.InstallReferrerResponse.OK) {
                            val details = client.installReferrer
                            val rawUrl = details.installReferrer
                            val installBeginMs = details.installBeginTimestampSeconds
                                .takeIf { it > 0L }
                                ?.times(1000L)
                            val clickMs = details.referrerClickTimestampSeconds
                                .takeIf { it > 0L }
                                ?.times(1000L)

                            val parsed = ReferralPolicy.parseInstallReferrer(rawUrl)
                            if (parsed != null && getPendingAttribution() == null) {
                                savePendingAttribution(
                                    code = parsed.code,
                                    source = "AUTO_INSTALL_REFERRER",
                                    linkOpenedAtMillis = parsed.linkOpenedAtMillis ?: clickMs,
                                    installedAtMillis = installBeginMs
                                )
                                onCaptured?.invoke()
                            }
                            prefs.edit().putBoolean(KEY_CHECKED_INSTALL_REFERRER, true).apply()
                        } else if (
                            responseCode == InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED ||
                            responseCode == InstallReferrerClient.InstallReferrerResponse.DEVELOPER_ERROR
                        ) {
                            prefs.edit().putBoolean(KEY_CHECKED_INSTALL_REFERRER, true).apply()
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Install referrer read error: ${e.message}")
                    } finally {
                        runCatching { client.endConnection() }
                    }
                }

                override fun onInstallReferrerServiceDisconnected() {
                    // Retry naturally on next launch if not yet checked
                }
            })
        }.onFailure {
            Log.w(TAG, "Install referrer client init failed: ${it.message}")
        }
    }

    /**
     * Captures a referral code from an incoming `https://pinplot.pixxelight.com/r/CODE` URI.
     */
    fun acceptDeepLink(uri: Uri?): Boolean {
        if (uri == null) return false
        val parsed = ReferralPolicy.parseReferralPath(
            path = uri.path,
            openedAtQuery = uri.getQueryParameter("openedAt")
        ) ?: return false

        savePendingAttribution(
            code = parsed.code,
            source = "DEEP_LINK",
            linkOpenedAtMillis = parsed.linkOpenedAtMillis ?: System.currentTimeMillis(),
            installedAtMillis = null
        )
        return true
    }

    private fun savePendingAttribution(
        code: String,
        source: String,
        linkOpenedAtMillis: Long?,
        installedAtMillis: Long?
    ) {
        if (prefs.getBoolean(KEY_CLAIMED_DONE, false)) return
        prefs.edit()
            .putString(KEY_PENDING_CODE, code)
            .putString(KEY_PENDING_SOURCE, source)
            .putLong(KEY_PENDING_LINK_OPENED_MS, linkOpenedAtMillis ?: 0L)
            .putLong(KEY_PENDING_INSTALLED_MS, installedAtMillis ?: 0L)
            .apply()
    }

    fun getPendingAttribution(): PendingReferralAttribution? {
        if (prefs.getBoolean(KEY_CLAIMED_DONE, false)) return null
        val code = prefs.getString(KEY_PENDING_CODE, null)?.takeIf { it.isNotBlank() } ?: return null
        val source = prefs.getString(KEY_PENDING_SOURCE, "AUTO_INSTALL_REFERRER")
            ?: "AUTO_INSTALL_REFERRER"
        val linkOpened = prefs.getLong(KEY_PENDING_LINK_OPENED_MS, 0L).takeIf { it > 0L }
        val installed = prefs.getLong(KEY_PENDING_INSTALLED_MS, 0L).takeIf { it > 0L }
        return PendingReferralAttribution(
            code = code,
            source = source,
            linkOpenedAtMillis = linkOpened,
            installedAtMillis = installed
        )
    }

    fun clearPendingAttribution(markClaimed: Boolean = false) {
        prefs.edit()
            .remove(KEY_PENDING_CODE)
            .remove(KEY_PENDING_SOURCE)
            .remove(KEY_PENDING_LINK_OPENED_MS)
            .remove(KEY_PENDING_INSTALLED_MS)
            .apply {
                if (markClaimed) putBoolean(KEY_CLAIMED_DONE, true)
            }
            .apply()
    }

    @SuppressLint("HardwareIds")
    fun computeDeviceHash(): String {
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()
        if (androidId.isBlank()) return ""
        val input = "pinplot_dev_v1:${context.packageName}:$androidId"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun fallbackLocaleCountry(): String {
        val country = Locale.getDefault().country.trim().uppercase(Locale.US)
        return if (country.length == 2) country else ""
    }
}
