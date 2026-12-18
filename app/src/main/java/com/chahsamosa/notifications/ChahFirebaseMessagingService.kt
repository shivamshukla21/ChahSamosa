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
        val msgType = data["type"].orEmpty().uppercase()
        val msgStatus = data["status"].orEmpty().uppercase()

        val channelId = data["channelId"]?.takeIf { it.isNotBlank() }
            ?: when (msgType) {
                "NEW_ORDER", "ORDER_CREATED" -> ChahNotificationManager.CHANNEL_VENDOR_ORDERS
                "FRESH_BATCH_ALERT" -> ChahNotificationManager.CHANNEL_FRESH_BATCH
                "ORDER_READY" -> ChahNotificationManager.CHANNEL_CUSTOMER_READY
                "ORDER_STATUS", "TEST_PUSH", "ORDER_CANCELLED_REFUND" -> {
                    if (msgStatus == "READY") ChahNotificationManager.CHANNEL_CUSTOMER_READY
                    else ChahNotificationManager.CHANNEL_CUSTOMER_UPDATES
                }
                else -> ChahNotificationManager.CHANNEL_CUSTOMER_UPDATES
            }

        val tokenCode = data["tokenCode"].orEmpty()
        val prepMins = data["vendorPrepMinutes"]?.toIntOrNull()
        val vendorNote = data["vendorNote"]?.takeIf { it.isNotBlank() }

        val title = remoteMessage.notification?.title?.takeIf { it.isNotBlank() }
            ?: data["title"]?.takeIf { it.isNotBlank() }
            ?: when {
                msgType == "NEW_ORDER" || msgType == "ORDER_CREATED" ->
                    "New Paid Order #$tokenCode!"
                msgType == "FRESH_BATCH_ALERT" ->
                    "Fresh Hot Batch Alert!"
                msgStatus == "READY" ->
                    "Order #$tokenCode is Ready!"
                prepMins != null && prepMins > 0 ->
                    "Order #$tokenCode • Ready in ~$prepMins mins"
                else -> "ChahSamosa Update"
            }

        val body = remoteMessage.notification?.body?.takeIf { it.isNotBlank() }
            ?: data["body"]?.takeIf { it.isNotBlank() }
            ?: when {
                msgStatus == "READY" ->
                    "Your order is ready for pickup at the counter.${vendorNote?.let { " ($it)" } ?: ""}"
                prepMins != null && prepMins > 0 ->
                    "Counter ETA: ~$prepMins mins.${vendorNote?.let { " $it" } ?: ""}"
                vendorNote != null -> vendorNote
                else -> "Tap to view live order & counter updates."
            }

        val seedKey = data["orderId"]
            ?: data["alertId"]
            ?: data["tokenCode"]
            ?: System.currentTimeMillis().toString()
        val notificationId = (seedKey.hashCode() and 0x7FFFFFFF).coerceAtLeast(1001)

        ChahNotificationManager.showPushNotification(
            context = applicationContext,
            channelId = channelId,
            title = title,
            body = body,
            notificationId = notificationId,
            highPriorityWithSound = true,
        )
    }
}
