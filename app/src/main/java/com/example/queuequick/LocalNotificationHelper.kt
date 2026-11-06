package com.example.queuequick

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

object LocalNotificationHelper {

    private const val CHANNEL_ID = "queue_quick_updates"

    fun queueActionNotificationId(ticketId: String, cancellation: Boolean = false): Int {
        // Reuse an ID for retries of the same ticket while keeping join/cancel notices distinct.
        val base = 10000 + Math.floorMod(ticketId.hashCode(), 1_000_000) * 2
        return base + if (cancellation) 1 else 0
    }

    fun showNotification(
        context: Context,
        title: String,
        body: String,
        vibrate: Boolean = true,
        notificationId: Int = 1001
    ) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Queue Updates",
                if (vibrate) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when your queue position changes or it's your turn."
                if (vibrate) enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(context, ViewQueueActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (vibrate) {
            builder.setDefaults(NotificationCompat.DEFAULT_VIBRATE)
            builder.setPriority(NotificationCompat.PRIORITY_HIGH)
        } else {
            builder.setPriority(NotificationCompat.PRIORITY_DEFAULT)
        }

        notificationManager.notify(notificationId, builder.build())
    }
}