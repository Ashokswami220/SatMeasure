package com.pixxelight.satmeasure.data.notifications

import android.content.Context
import android.util.Log
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.google.firebase.messaging.FirebaseMessaging
import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.domain.notifications.LocalReminderPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates both FCM audience topics (`all_users`, `free_users`, `pro_users`) and
 * 100% local WorkManager reminders (Prepaid Yearly Expiry, Monthly Free PDF Refresh, Gentle Win-Back).
 */
@Singleton
class NotificationScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "NotificationScheduler"

        const val TOPIC_ALL = "all_users"
        const val TOPIC_FREE = "free_users"
        const val TOPIC_PRO = "pro_users"

        private const val WORK_EXPIRY_7D = "pinplot_work_expiry_7d"
        private const val WORK_EXPIRY_1D = "pinplot_work_expiry_1d"
        private const val WORK_PDF_REFRESH = "pinplot_work_pdf_refresh"
        private const val WORK_WINBACK = "pinplot_work_winback"
    }

    private var lastSyncedProTopic: Boolean? = null
    private var lastScheduledExpiryAtMs: Long? = null
    private var lastScheduledPdfMonth: String? = null

    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    /**
     * Subscribes the device to `all_users` and switches cleanly between `free_users` and `pro_users`
     * so Super Admin broadcasts can target All / Free / Paid audiences with zero Firestore token reads.
     */
    fun syncAudienceTopics(isPro: Boolean) {
        if (lastSyncedProTopic == isPro) return
        lastSyncedProTopic = isPro

        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            messaging.subscribeToTopic(TOPIC_ALL)
            if (isPro) {
                messaging.subscribeToTopic(TOPIC_PRO)
                messaging.unsubscribeFromTopic(TOPIC_FREE)
            } else {
                messaging.subscribeToTopic(TOPIC_FREE)
                messaging.unsubscribeFromTopic(TOPIC_PRO)
            }
        }.onFailure { err ->
            Log.w(TAG, "FCM topic sync skipped: ${err.message}")
        }
    }

    /**
     * Schedules local Prepaid Yearly Plan expiry reminders (7 days & 1 day before expiry).
     * Automatically cancels if the user is Free, Lifetime, or has already renewed.
     */
    fun syncPrepaidExpiryReminders(entitlement: EntitlementState) {
        val now = System.currentTimeMillis()
        val plan = LocalReminderPolicy.computePrepaidExpiryPlan(entitlement, now)

        if (plan.delay7dMs == null && plan.delay1dMs == null) {
            if (lastScheduledExpiryAtMs != -1L) {
                lastScheduledExpiryAtMs = -1L
                workManager.cancelUniqueWork(WORK_EXPIRY_7D)
                workManager.cancelUniqueWork(WORK_EXPIRY_1D)
            }
            return
        }

        val expiresAt = entitlement.proExpiresAtMillis
        if (lastScheduledExpiryAtMs == expiresAt) return
        lastScheduledExpiryAtMs = expiresAt

        if (plan.delay7dMs != null) {
            enqueueReminder(WORK_EXPIRY_7D, LocalReminderWorker.TYPE_EXPIRY_7D, plan.delay7dMs)
        } else {
            workManager.cancelUniqueWork(WORK_EXPIRY_7D)
        }

        if (plan.delay1dMs != null) {
            enqueueReminder(WORK_EXPIRY_1D, LocalReminderWorker.TYPE_EXPIRY_1D, plan.delay1dMs)
        } else {
            workManager.cancelUniqueWork(WORK_EXPIRY_1D)
        }
    }

    /**
     * Schedules a one-time notification for the 1st of next month at 10:00 AM local time ONLY
     * when a Free user has actually exhausted their monthly free PDF export quota (3/3).
     */
    fun syncMonthlyPdfRefreshReminder(entitlement: EntitlementState) {
        val delayMs = LocalReminderPolicy.computeMonthlyPdfRefreshDelayMs(
            entitlement = entitlement,
            nowMillis = System.currentTimeMillis()
        )
        if (delayMs == null) {
            if (lastScheduledPdfMonth != "") {
                lastScheduledPdfMonth = ""
                workManager.cancelUniqueWork(WORK_PDF_REFRESH)
            }
            return
        }

        val monthTag = entitlement.currentIstMonth
        if (lastScheduledPdfMonth == monthTag) return
        lastScheduledPdfMonth = monthTag

        enqueueReminder(WORK_PDF_REFRESH, LocalReminderWorker.TYPE_PDF_REFRESH, delayMs)
    }

    /**
     * Resets the 14-day inactivity timer on every app open (`REPLACE`). Active users never receive
     * this reminder; inactive users receive one gentle nudge after 14 full days away at 10:30 AM.
     */
    fun scheduleGentleWinBack() {
        val delayMs = LocalReminderPolicy.computeGentleWinBackDelayMs(System.currentTimeMillis())
        enqueueReminder(WORK_WINBACK, LocalReminderWorker.TYPE_WINBACK, delayMs)
    }

    private fun enqueueReminder(
        uniqueName: String,
        type: String,
        delayMs: Long
    ) {
        val request = OneTimeWorkRequestBuilder<LocalReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(LocalReminderWorker.KEY_REMINDER_TYPE to type))
            .build()

        workManager.enqueueUniqueWork(
            uniqueName,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
