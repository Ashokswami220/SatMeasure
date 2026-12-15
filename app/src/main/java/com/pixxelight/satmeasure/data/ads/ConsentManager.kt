package com.pixxelight.satmeasure.data.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages Google UMP (User Messaging Platform) GDPR / EEA / UK consent
 * and exposes whether privacy options entry point is required in Settings.
 */
@Singleton
class ConsentManager @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "ConsentManager"
    }

    private val consentInformation: ConsentInformation =
        UserMessagingPlatform.getConsentInformation(context)

    private val _isPrivacyOptionsRequired = MutableStateFlow(
        consentInformation.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    )
    val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    val canRequestAds: Boolean
        get() = consentInformation.canRequestAds()

    fun gatherConsent(
        activity: Activity,
        onComplete: (canRequestAds: Boolean) -> Unit
    ) {
        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()

        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (formError != null) {
                        Log.w(TAG, "UMP form error (${formError.errorCode}): ${formError.message}")
                    }
                    refreshPrivacyRequirement()
                    onComplete(consentInformation.canRequestAds())
                }
            },
            { requestError ->
                Log.w(TAG, "UMP info update error (${requestError.errorCode}): ${requestError.message}")
                refreshPrivacyRequirement()
                onComplete(consentInformation.canRequestAds())
            }
        )
    }

    fun showPrivacyOptionsForm(
        activity: Activity,
        onDismissed: () -> Unit = {}
    ) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            if (formError != null) {
                Log.w(TAG, "Privacy options form error (${formError.errorCode}): ${formError.message}")
            }
            refreshPrivacyRequirement()
            onDismissed()
        }
    }

    private fun refreshPrivacyRequirement() {
        _isPrivacyOptionsRequired.value =
            consentInformation.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }
}
