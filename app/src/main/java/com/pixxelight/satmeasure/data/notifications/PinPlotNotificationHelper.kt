package com.pixxelight.satmeasure.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.pixxelight.satmeasure.MainActivity
import com.pixxelight.satmeasure.R
import java.util.Locale

object PinPlotNotificationHelper {
    const val CHANNEL_ANNOUNCEMENTS = "pinplot_announcements"
    const val CHANNEL_ACCOUNT = "pinplot_account"

    const val EXTRA_NOTIF_ACTION = "pinplot_notif_action"
    const val EXTRA_NOTIF_PLAN = "pinplot_notif_plan"
    const val EXTRA_NOTIF_URL = "pinplot_notif_url"
    const val EXTRA_NOTIF_DISCOUNT_PERCENT = "pinplot_notif_discount_percent"
    const val EXTRA_NOTIF_OFFERING_ID = "pinplot_notif_offering_id"
    const val EXTRA_NOTIF_TITLE = "pinplot_notif_title"
    const val EXTRA_NOTIF_BODY = "pinplot_notif_body"

    const val ACTION_OPEN_HOME = "OPEN_HOME"
    const val ACTION_OPEN_PAYWALL = "OPEN_PAYWALL"
    const val ACTION_OPEN_SAVED = "OPEN_SAVED"
    const val ACTION_OPEN_REFERRAL = "OPEN_REFERRAL"
    const val ACTION_OPEN_URL = "OPEN_URL"

    const val NOTIF_ID_EXPIRY_7D = 2001
    const val NOTIF_ID_EXPIRY_1D = 2002
    const val NOTIF_ID_PDF_REFRESH = 2003
    const val NOTIF_ID_WINBACK = 2004

    /**
     * Creates localized Android O+ notification channels once at app startup.
     */
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val localized = localizedContext(context)

        val announcements = NotificationChannel(
            CHANNEL_ANNOUNCEMENTS,
            localized.getString(R.string.notif_channel_announcements),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Seasonal offers, major feature releases, and helpful reminders"
        }

        val account = NotificationChannel(
            CHANNEL_ACCOUNT,
            localized.getString(R.string.notif_channel_account),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Prepaid plan expiry reminders and monthly PDF quota resets"
        }

        manager.createNotificationChannel(announcements)
        manager.createNotificationChannel(account)
    }

    /**
     * Wraps [context] with the user's saved in-app language (`satmeasure_ui_cache`) so background
     * WorkManager notifications render in the exact language they chose inside PinPlot.
     */
    fun localizedContext(context: Context): Context {
        val prefs = context.getSharedPreferences("satmeasure_ui_cache", Context.MODE_PRIVATE)
        val langTag = prefs.getString("app_language", null)?.takeIf { it.isNotBlank() }
            ?: return context
        val locale = Locale.forLanguageTag(langTag)
        val config = Configuration(context.resources.configuration).apply {
            setLocale(locale)
        }
        return context.createConfigurationContext(config)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        action: String = ACTION_OPEN_HOME,
        plan: String = "",
        externalUrl: String = "",
        discountPercent: Int = 0,
        offeringId: String = ""
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIF_ACTION, action)
            if (plan.isNotBlank()) putExtra(EXTRA_NOTIF_PLAN, plan)
            if (externalUrl.isNotBlank()) putExtra(EXTRA_NOTIF_URL, externalUrl)
            if (discountPercent > 0) putExtra(EXTRA_NOTIF_DISCOUNT_PERCENT, discountPercent)
            if (offeringId.isNotBlank()) putExtra(EXTRA_NOTIF_OFFERING_ID, offeringId)
            putExtra(EXTRA_NOTIF_TITLE, title)
            putExtra(EXTRA_NOTIF_BODY, body)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val priority = if (channelId == CHANNEL_ACCOUNT) {
            NotificationCompat.PRIORITY_HIGH
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }

        val largeLogoBitmap = runCatching {
            ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
                ?.toBitmap(width = 192, height = 192)
        }.getOrNull()

        val notificationBuilder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_pinplot)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(priority)
            .setContentIntent(pendingIntent)

        if (largeLogoBitmap != null) {
            notificationBuilder.setLargeIcon(largeLogoBitmap)
        }

        val notification = notificationBuilder.build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
