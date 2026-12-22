package com.pixxelight.satmeasure.data.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Receives custom Super Admin FCM topic broadcasts (`all_users`, `free_users`, `pro_users`)
 * for Seasonal/Festival Discount Blasts and Major Feature / State-Unit Launches.
 */
class PinPlotFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        // Topic-based broadcasts (`all_users`, `free_users`, `pro_users`) require no per-device token DB.
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val title = data["title"]?.trim()?.takeIf { it.isNotBlank() }
            ?: message.notification?.title?.trim().orEmpty()
        val body = data["body"]?.trim()?.takeIf { it.isNotBlank() }
            ?: message.notification?.body?.trim().orEmpty()

        if (title.isBlank() && body.isBlank()) return

        val action = data["action"]?.trim()?.takeIf { it.isNotBlank() }
            ?: PinPlotNotificationHelper.ACTION_OPEN_HOME
        val plan = data["plan"]?.trim().orEmpty()
        val externalUrl = data["externalUrl"]?.trim().orEmpty()
        val discountPercent = data["discountPercent"]?.trim()?.toIntOrNull() ?: 0
        val offeringId = data["offeringId"]?.trim().orEmpty()

        val notifId = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        PinPlotNotificationHelper.showNotification(
            context = applicationContext,
            channelId = PinPlotNotificationHelper.CHANNEL_ANNOUNCEMENTS,
            notificationId = notifId,
            title = title.ifBlank { "PinPlot" },
            body = body,
            action = action,
            plan = plan,
            externalUrl = externalUrl,
            discountPercent = discountPercent,
            offeringId = offeringId
        )
    }
}
