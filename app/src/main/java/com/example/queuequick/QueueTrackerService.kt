package com.example.queuequick

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class QueueTrackerService : Service() {

    private var entryListener: ListenerRegistration? = null
    private var previousStatus: String? = null

    companion object {
        private const val CHANNEL_ID = "queue_tracking"
        private const val NOTIF_ID = 100
    }

    override fun onCreate() {
        super.onCreate()
        android.util.Log.d("QueueTracker", "=== onCreate fired ===")
        createServiceChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        android.util.Log.d("QueueTracker", "=== onStartCommand fired ===")
        try {
            val notification = buildServiceNotification()
            startForeground(NOTIF_ID, notification)
            android.util.Log.d("QueueTracker", "=== startForeground succeeded ===")
        } catch (e: Exception) {
            android.util.Log.e("QueueTracker", "=== startForeground FAILED: ${e.message} ===", e)
            stopSelf()
            return START_NOT_STICKY
        }

        startTracking()
        return START_STICKY
    }

    private fun startTracking() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        android.util.Log.d("QueueTracker", "=== startTracking with uid: $uid ===")
        if (uid == null) return

        entryListener = QueueRepository.observeMyEntry(uid) { entry ->
            android.util.Log.d(
                "QueueTracker",
                "=== snapshot: entry=${entry?.status}, previous=$previousStatus ==="
            )

            if (entry == null) {
                android.util.Log.d("QueueTracker", "Entry is null — stopping service")
                stopSelf()
                return@observeMyEntry
            }

            if (previousStatus == null) {
                if (entry.status == "CALLED") {
                    showAlertNotification(entry.ticketNumber, isRestart = true)
                }
            } else if (previousStatus != entry.status) {
                if (entry.status == "CALLED") {
                    showAlertNotification(entry.ticketNumber, isRestart = false)
                } else if (entry.status == "DONE" || entry.status == "CANCELLED") {
                    stopSelf()
                }
            }

            previousStatus = entry.status
        }
    }

    private fun showAlertNotification(ticketNumber: Long, isRestart: Boolean) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        // Check preferences before showing the notification
        FirebaseFirestore.getInstance()
            .collection("users").document(uid)
            .collection("preferences").document("default")
            .get()
            .addOnSuccessListener { doc ->
                val callUpAlertsEnabled = doc.getBoolean("callUpAlerts") ?: true
                val hapticsEnabled = doc.getBoolean("haptics") ?: true

                if (!callUpAlertsEnabled) {
                    android.util.Log.d("QueueTracker", "Notifications disabled by user preferences")
                    return@addOnSuccessListener
                }

                val title = if (isRestart) "Still waiting?" else "You're up!"
                val body = if (isRestart)
                    "Ticket Q-$ticketNumber was called while you were away."
                else
                    "Ticket Q-$ticketNumber — please proceed to the desk."

                LocalNotificationHelper.showNotification(
                    context = this,
                    title = title,
                    body = body,
                    vibrate = hapticsEnabled
                )
            }
            .addOnFailureListener {
                // Fallback: Show notification with defaults if Firestore fails
                val title = if (isRestart) "Still waiting?" else "You're up!"
                val body = if (isRestart)
                    "Ticket Q-$ticketNumber was called while you were away."
                else
                    "Ticket Q-$ticketNumber — please proceed to the desk."

                LocalNotificationHelper.showNotification(this, title, body)
            }
    }

    private fun buildServiceNotification(): Notification {
        val intent = Intent(this, ViewQueueActivity::class.java)
        val pending = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("QueueQuick")
            .setContentText("Tracking your queue position...")
            .setSmallIcon(R.drawable.ic_bell)
            .setContentIntent(pending)
            .setOngoing(true)
            .build()
    }

    private fun createServiceChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Queue Tracking",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        entryListener?.remove()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}