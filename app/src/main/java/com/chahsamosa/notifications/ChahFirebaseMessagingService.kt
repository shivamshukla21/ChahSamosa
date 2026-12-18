package com.chahsamosa.notifications

import com.chahsamosa.data.ChahContainer
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ChahFirebaseMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        val appCtx = applicationContext
        serviceScope.launch {
            runCatching {
                ChahContainer.getInstance(appCtx).repository.syncSavedPushTokenIfLoggedIn(token)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val channelId = data["channelId"]?.takeIf { it.isNotBlank() }
            ?: when (data["type"]) {
                "ORDER_CREATED" -> ChahNotificationManager.CHANNEL_VENDOR_ORDERS
                "ORDER_STATUS" -> {
                    if (data["status"] == "READY") ChahNotificationManager.CHANNEL_CUSTOMER_READY
                    else ChahNotificationManager.CHANNEL_CUSTOMER_UPDATES
                }
                else -> ChahNotificationManager.CHANNEL_CUSTOMER_UPDATES
            }

        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: when (data["status"]) {
                "READY" -> "Order #${data["tokenCode"].orEmpty()} Ready!"
                else -> "ChahSamosa Update"
            }

        val body = remoteMessage.notification?.body
            ?: data["body"]
            ?: when (data["status"]) {
                "READY" -> "Your order is ready for pickup at the counter."
                else -> "Tap to open your live order status."
            }

        val seedKey = data["orderId"] ?: data["tokenCode"] ?: (System.currentTimeMillis().toString())
        val notificationId = (seedKey.hashCode() and 0x7FFFFFFF).coerceAtLeast(1001)
        val playReadySound = channelId == ChahNotificationManager.CHANNEL_CUSTOMER_READY ||
            channelId == ChahNotificationManager.CHANNEL_VENDOR_ORDERS ||
            data["status"] == "READY"

        ChahNotificationManager.showPushNotification(
            context = applicationContext,
            channelId = channelId,
            title = title,
            body = body,
            notificationId = notificationId,
            highPriorityWithSound = playReadySound,
        )
    }
}
