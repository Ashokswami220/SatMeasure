package com.pixxelight.satmeasure.data.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.pixxelight.satmeasure.BuildConfig
import com.pixxelight.satmeasure.utils.NetworkMonitor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

enum class AdPlacement(val adUnitId: String) {
    CLOUD_SAVE(BuildConfig.ADMOB_REWARDED_CLOUD_SAVE_ID),
    PDF_EXPORT(BuildConfig.ADMOB_REWARDED_PDF_EXPORT_ID)
}

enum class RewardedAdOutcome {
    /** User completed watching the ad and earned the reward. */
    REWARDED,
    /** User closed the ad early before earning the reward. */
    DISMISSED_WITHOUT_REWARD,
    /** Device has no active internet connection — prompt user to turn on internet (prevents offline bypass). */
    OFFLINE,
    /** Device IS online, but AdMob failed to load / timed out / no fill — grant gracefully (never hard-block). */
    UNAVAILABLE_FALLBACK
}

/**
 * Manages preloading and showing AdMob Rewarded Ads for Free-tier quota unlocks.
 * Requires an active internet connection (so offline mode cannot bypass ads), while still
 * granting a graceful fallback if the device is online and AdMob returns no fill.
 */
@Singleton
class RewardedAdRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val consentManager: ConsentManager,
    private val networkMonitor: NetworkMonitor
) {
    companion object {
        private const val TAG = "RewardedAdRepository"
        private const val ON_DEMAND_LOAD_TIMEOUT_MS = 5_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val isMobileAdsInitialized = AtomicBoolean(false)
    private val loadedAds = ConcurrentHashMap<AdPlacement, RewardedAd>()
    private val loadingFlags = ConcurrentHashMap<AdPlacement, Boolean>()

    fun initializeAndPreload() {
        if (!consentManager.canRequestAds) return

        if (isMobileAdsInitialized.compareAndSet(false, true)) {
            val config = RequestConfiguration.Builder()
                .setTagForChildDirectedTreatment(
                    RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_FALSE
                )
                .build()
            MobileAds.setRequestConfiguration(config)

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    MobileAds.initialize(context) {
                        scope.launch { preloadAll() }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "MobileAds.initialize failed: ${e.message}")
                    isMobileAdsInitialized.set(false)
                }
            }
        } else {
            scope.launch { preloadAll() }
        }
    }

    fun preloadAll() {
        if (!consentManager.canRequestAds || !isMobileAdsInitialized.get()) return
        AdPlacement.entries.forEach { preload(it) }
    }

    fun preload(placement: AdPlacement) {
        if (!consentManager.canRequestAds || !isMobileAdsInitialized.get()) return
        if (loadedAds.containsKey(placement) || loadingFlags[placement] == true) return

        loadingFlags[placement] = true
        scope.launch {
            try {
                RewardedAd.load(
                    context,
                    placement.adUnitId,
                    AdRequest.Builder().build(),
                    object : RewardedAdLoadCallback() {
                        override fun onAdLoaded(ad: RewardedAd) {
                            loadingFlags[placement] = false
                            loadedAds[placement] = ad
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            loadingFlags[placement] = false
                            Log.w(TAG, "Preload failed for $placement: ${error.message}")
                        }
                    }
                )
            } catch (e: Exception) {
                loadingFlags[placement] = false
                Log.w(TAG, "Preload exception for $placement: ${e.message}")
            }
        }
    }

    /**
     * Shows a rewarded ad for [placement]. If not already preloaded, waits up to 5 seconds
     * to fetch one on demand; if still unavailable, falls back to [RewardedAdOutcome.UNAVAILABLE_FALLBACK]
     * so the user is never hard-blocked.
     */
    suspend fun showRewardedAd(
        activity: Activity,
        placement: AdPlacement
    ): RewardedAdOutcome = withContext(Dispatchers.Main) {
        if (!networkMonitor.isOnline()) {
            return@withContext RewardedAdOutcome.OFFLINE
        }

        if (!consentManager.canRequestAds) {
            return@withContext RewardedAdOutcome.UNAVAILABLE_FALLBACK
        }

        if (!isMobileAdsInitialized.get()) {
            initializeAndPreload()
        }

        val adToShow = loadedAds.remove(placement) ?: loadOnDemandWithTimeout(placement)
        if (adToShow == null) {
            Log.w(TAG, "Ad unavailable for $placement after timeout — granting graceful fallback")
            preload(placement)
            return@withContext RewardedAdOutcome.UNAVAILABLE_FALLBACK
        }

        suspendCancellableCoroutine { cont ->
            var earnedReward = false

            adToShow.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    preload(placement)
                    if (cont.isActive) {
                        cont.resume(
                            if (earnedReward) RewardedAdOutcome.REWARDED
                            else RewardedAdOutcome.DISMISSED_WITHOUT_REWARD
                        )
                    }
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    Log.w(TAG, "Ad failed to show for $placement: ${adError.message}")
                    preload(placement)
                    if (cont.isActive) {
                        cont.resume(RewardedAdOutcome.UNAVAILABLE_FALLBACK)
                    }
                }
            }

            try {
                adToShow.show(activity) {
                    earnedReward = true
                }
            } catch (e: Exception) {
                Log.w(TAG, "Exception showing ad for $placement: ${e.message}")
                preload(placement)
                if (cont.isActive) {
                    cont.resume(RewardedAdOutcome.UNAVAILABLE_FALLBACK)
                }
            }
        }
    }

    private suspend fun loadOnDemandWithTimeout(placement: AdPlacement): RewardedAd? {
        return withTimeoutOrNull(ON_DEMAND_LOAD_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                try {
                    RewardedAd.load(
                        context,
                        placement.adUnitId,
                        AdRequest.Builder().build(),
                        object : RewardedAdLoadCallback() {
                            override fun onAdLoaded(ad: RewardedAd) {
                                if (cont.isActive) cont.resume(ad)
                                else loadedAds[placement] = ad
                            }

                            override fun onAdFailedToLoad(error: LoadAdError) {
                                Log.w(TAG, "On-demand load failed for $placement: ${error.message}")
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "On-demand load exception for $placement: ${e.message}")
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }
}
