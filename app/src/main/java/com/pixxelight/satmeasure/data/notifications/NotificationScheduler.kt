package com.pixxelight.satmeasure.data.notifications

import android.content.Context
import android.util.Log
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.google.firebase.messaging.FirebaseMessaging
import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.domain.model.SubscriptionPlan
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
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

        private val SEVEN_DAYS_MS = TimeUnit.DAYS.toMillis(7)
        private val ONE_DAY_MS = TimeUnit.DAYS.toMillis(1)
        private const val WINBACK_INACTIVE_DAYS = 14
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
        val expiresAt = entitlement.proExpiresAtMillis
        val isExpiringPro = entitlement.isPro &&
            entitlement.plan == SubscriptionPlan.PRO &&
            expiresAt != null

        if (!isExpiringPro) {
            if (lastScheduledExpiryAtMs != -1L) {
                lastScheduledExpiryAtMs = -1L
                workManager.cancelUniqueWork(WORK_EXPIRY_7D)
                workManager.cancelUniqueWork(WORK_EXPIRY_1D)
            }
            return
        }

        if (lastScheduledExpiryAtMs == expiresAt) return
        lastScheduledExpiryAtMs = expiresAt

        val now = System.currentTimeMillis()
        val delay7d = (expiresAt - SEVEN_DAYS_MS) - now
        if (delay7d > TimeUnit.MINUTES.toMillis(5)) {
            enqueueReminder(
                uniqueName = WORK_EXPIRY_7D,
                type = LocalReminderWorker.TYPE_EXPIRY_7D,
                delayMs = delay7d
            )
        } else {
            workManager.cancelUniqueWork(WORK_EXPIRY_7D)
        }

        val delay1d = (expiresAt - ONE_DAY_MS) - now
        if (delay1d > TimeUnit.MINUTES.toMillis(5)) {
            enqueueReminder(
                uniqueName = WORK_EXPIRY_1D,
                type = LocalReminderWorker.TYPE_EXPIRY_1D,
                delayMs = delay1d
            )
        } else {
            workManager.cancelUniqueWork(WORK_EXPIRY_1D)
        }
    }

    /**
     * Schedules a one-time notification for the 1st of next month at 10:00 AM local time ONLY
     * when a Free user has actually exhausted their monthly free PDF export quota (3/3).
     */
    fun syncMonthlyPdfRefreshReminder(entitlement: EntitlementState) {
        val exhaustedFreePdf = !entitlement.isPro &&
            entitlement.monthlyPdfCount >= entitlement.freeMonthlyPdfLimit

        if (!exhaustedFreePdf) {
            if (lastScheduledPdfMonth != "") {
                lastScheduledPdfMonth = ""
                workManager.cancelUniqueWork(WORK_PDF_REFRESH)
            }
            return
        }

        val monthTag = entitlement.currentIstMonth
        if (lastScheduledPdfMonth == monthTag) return
        lastScheduledPdfMonth = monthTag

        val nextMonthFirstAt10Am = Calendar.getInstance().apply {
            add(Calendar.MONTH, 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val delayMs = (nextMonthFirstAt10Am - System.currentTimeMillis())
            .coerceAtLeast(TimeUnit.HOURS.toMillis(1))

        enqueueReminder(
            uniqueName = WORK_PDF_REFRESH,
            type = LocalReminderWorker.TYPE_PDF_REFRESH,
            delayMs = delayMs
        )
    }

    /**
     * Resets the 14-day inactivity timer on every app open (`REPLACE`). Active users never receive
     * this reminder; inactive users receive one gentle nudge after 14 full days away at 10:30 AM.
     */
    fun scheduleGentleWinBack() {
        val target = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, WINBACK_INACTIVE_DAYS)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val delayMs = (target - System.currentTimeMillis())
            .coerceAtLeast(TimeUnit.DAYS.toMillis(WINBACK_INACTIVE_DAYS.toLong()))

        enqueueReminder(
            uniqueName = WORK_WINBACK,
            type = LocalReminderWorker.TYPE_WINBACK,
            delayMs = delayMs
        )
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
