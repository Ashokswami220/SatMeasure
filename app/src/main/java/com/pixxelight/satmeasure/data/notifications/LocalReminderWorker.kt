package com.pixxelight.satmeasure.data.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pixxelight.satmeasure.R

/**
 * Lightweight background worker that renders PinPlot's 100% local, zero-cost scheduled reminders:
 * 1. Prepaid Yearly Plan Expiry Reminders (7 days & 1 day before expiry)
 * 2. Monthly Free PDF Quota Refresh (1st of next month at 10:00 AM after hitting 3-PDF limit)
 * 3. Gentle Win-Back (after 14 full days of inactivity)
 */
class LocalReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_REMINDER_TYPE = "reminder_type"

        const val TYPE_EXPIRY_7D = "expiry_7d"
        const val TYPE_EXPIRY_1D = "expiry_1d"
        const val TYPE_PDF_REFRESH = "pdf_refresh"
        const val TYPE_WINBACK = "winback"
    }

    override suspend fun doWork(): Result {
        val type = inputData.getString(KEY_REMINDER_TYPE) ?: return Result.success()
        val localized = PinPlotNotificationHelper.localizedContext(applicationContext)

        when (type) {
            TYPE_EXPIRY_7D -> {
                PinPlotNotificationHelper.showNotification(
                    context = applicationContext,
                    channelId = PinPlotNotificationHelper.CHANNEL_ACCOUNT,
                    notificationId = PinPlotNotificationHelper.NOTIF_ID_EXPIRY_7D,
                    title = localized.getString(R.string.notif_expiry_7d_title),
                    body = localized.getString(R.string.notif_expiry_7d_body),
                    action = PinPlotNotificationHelper.ACTION_OPEN_PAYWALL,
                    plan = "YEARLY"
                )
            }

            TYPE_EXPIRY_1D -> {
                PinPlotNotificationHelper.showNotification(
                    context = applicationContext,
                    channelId = PinPlotNotificationHelper.CHANNEL_ACCOUNT,
                    notificationId = PinPlotNotificationHelper.NOTIF_ID_EXPIRY_1D,
                    title = localized.getString(R.string.notif_expiry_1d_title),
                    body = localized.getString(R.string.notif_expiry_1d_body),
                    action = PinPlotNotificationHelper.ACTION_OPEN_PAYWALL,
                    plan = "YEARLY"
                )
            }

            TYPE_PDF_REFRESH -> {
                PinPlotNotificationHelper.showNotification(
                    context = applicationContext,
                    channelId = PinPlotNotificationHelper.CHANNEL_ACCOUNT,
                    notificationId = PinPlotNotificationHelper.NOTIF_ID_PDF_REFRESH,
                    title = localized.getString(R.string.notif_pdf_refresh_title),
                    body = localized.getString(R.string.notif_pdf_refresh_body),
                    action = PinPlotNotificationHelper.ACTION_OPEN_HOME
                )
            }

            TYPE_WINBACK -> {
                PinPlotNotificationHelper.showNotification(
                    context = applicationContext,
                    channelId = PinPlotNotificationHelper.CHANNEL_ANNOUNCEMENTS,
                    notificationId = PinPlotNotificationHelper.NOTIF_ID_WINBACK,
                    title = localized.getString(R.string.notif_winback_title),
                    body = localized.getString(R.string.notif_winback_body),
                    action = PinPlotNotificationHelper.ACTION_OPEN_HOME
                )
            }
        }

        return Result.success()
    }
}
