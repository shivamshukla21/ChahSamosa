package com.chahsamosa.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.chahsamosa.MainActivity
import com.chahsamosa.R
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging

object ChahNotificationManager {
    const val CHANNEL_VENDOR_ORDERS = "chah_vendor_orders"
    const val CHANNEL_CUSTOMER_READY = "chah_customer_ready"
    const val CHANNEL_CUSTOMER_UPDATES = "chah_customer_updates_v2"
    const val CHANNEL_CUSTOMER_UPDATES_LEGACY = "chah_customer_updates"
    const val CHANNEL_FRESH_BATCH = "chah_fresh_batches"

    fun isFirebaseMessagingConfigured(context: Context): Boolean =
        runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    fun hasNotificationPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val vendorChannel = NotificationChannel(
            CHANNEL_VENDOR_ORDERS,
            context.getString(R.string.notif_channel_vendor_orders_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_vendor_orders_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 280L, 140L, 320L)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setSound(soundUri, audioAttributes)
        }

        val readyChannel = NotificationChannel(
            CHANNEL_CUSTOMER_READY,
            context.getString(R.string.notif_channel_customer_ready_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_customer_ready_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 250L, 120L, 250L, 120L, 350L)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setSound(soundUri, audioAttributes)
        }

        val updatesChannel = NotificationChannel(
            CHANNEL_CUSTOMER_UPDATES,
            context.getString(R.string.notif_channel_customer_updates_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_customer_updates_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 180L, 100L, 180L)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setSound(soundUri, audioAttributes)
        }

        val freshBatchChannel = NotificationChannel(
            CHANNEL_FRESH_BATCH,
            context.getString(R.string.notif_channel_fresh_batches_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_fresh_batches_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 200L, 100L, 220L)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setSound(soundUri, audioAttributes)
        }

        manager.createNotificationChannels(listOf(vendorChannel, readyChannel, updatesChannel, freshBatchChannel))
    }

    fun showPushNotification(
        context: Context,
        channelId: String,
        title: String,
        body: String,
        notificationId: Int,
        highPriorityWithSound: Boolean = true,
    ) {
        createChannels(context)

        if (!hasNotificationPermission(context)) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val resolvedChannel = when (channelId) {
            CHANNEL_VENDOR_ORDERS,
            CHANNEL_CUSTOMER_READY,
            CHANNEL_CUSTOMER_UPDATES,
            CHANNEL_FRESH_BATCH,
            -> channelId
            CHANNEL_CUSTOMER_UPDATES_LEGACY -> CHANNEL_CUSTOMER_UPDATES
            else -> CHANNEL_CUSTOMER_UPDATES
        }

        val priority = if (highPriorityWithSound) {
            NotificationCompat.PRIORITY_HIGH
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }

        val builder = NotificationCompat.Builder(context, resolvedChannel)
            .setSmallIcon(R.drawable.ic_stat_chahsamosa)
            .setContentTitle(title.ifBlank { "ChahSamosa" })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(priority)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(pendingIntent)

        if (highPriorityWithSound) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            builder.setSound(soundUri)
            builder.setDefaults(NotificationCompat.DEFAULT_LIGHTS or NotificationCompat.DEFAULT_VIBRATE)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }.onFailure { err ->
            Log.w("ChahPush", "Failed to show notification: ${err.message}")
        }
    }

    fun fetchFcmTokenIfConfigured(
        context: Context,
        onToken: (String) -> Unit,
    ) {
        try {
            if (!isFirebaseMessagingConfigured(context)) {
                Log.w("ChahPush", "FirebaseApp not initialized — check app/google-services.json")
                return
            }
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        onToken(token)
                    }
                }
                .addOnFailureListener { err ->
                    Log.w("ChahPush", "FCM token fetch skipped/failed: ${err.message}")
                }
        } catch (err: Throwable) {
            Log.w("ChahPush", "Firebase Messaging unavailable: ${err.message}")
        }
    }
}
