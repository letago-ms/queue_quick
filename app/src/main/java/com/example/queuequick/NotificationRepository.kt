package com.example.queuequick

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

object NotificationRepository {

    data class Notification(
        val id: String = "",
        val title: String = "",
        val body: String = "",
        val type: String = "INFO",     // INFO | CALLED | DONE | SKIPPED
        val entryId: String = "",
        val ticketNumber: Long = 0,
        val read: Boolean = false,
        val createdAt: Long = 0
    )

    private fun fs() = FirebaseFirestore.getInstance()
    private fun userNotifs(uid: String) =
        fs().collection("users").document(uid).collection("notifications")

    /** Staff writes a notification to a patient's feed. */
    fun sendToUser(
        patientUid: String,
        title: String,
        body: String,
        type: String = "INFO",
        entryId: String = "",
        ticketNumber: Long = 0
    ) {
        val doc = hashMapOf(
            "title" to title,
            "body" to body,
            "type" to type,
            "entryId" to entryId,
            "ticketNumber" to ticketNumber,
            "read" to false,
            "createdAt" to System.currentTimeMillis()
        )
        android.util.Log.d("NotifRepo", "Sending to users/$patientUid/notifications: $doc")
        userNotifs(patientUid).add(doc)
            .addOnSuccessListener { ref ->
                android.util.Log.d("NotifRepo", "Notification written: ${ref.id}")
            }
            .addOnFailureListener { e ->
                android.util.Log.e("NotifRepo", "Notification write FAILED: ${e.message}", e)
            }
    }

    /** Live stream of the current user's notifications, newest first. */
    fun observeMyNotifications(
        uid: String,
        onUpdate: (List<Notification>) -> Unit
    ): ListenerRegistration {
        android.util.Log.d("NotifRepo", "Observing users/$uid/notifications")
        return userNotifs(uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    android.util.Log.e("NotifRepo", "Listener error: ${err.message}", err)
                    onUpdate(emptyList())
                    return@addSnapshotListener
                }
                if (snap == null) {
                    android.util.Log.w("NotifRepo", "Snapshot null")
                    onUpdate(emptyList())
                    return@addSnapshotListener
                }
                android.util.Log.d("NotifRepo", "Listener fired — doc count: ${snap.size()}")
                val list = snap.documents
                    .mapNotNull { doc ->
                        doc.toObject(Notification::class.java)?.copy(id = doc.id)
                    }
                    .sortedByDescending { it.createdAt }
                android.util.Log.d("NotifRepo", "Parsed ${list.size} notifications")
                onUpdate(list)
            }
    }

    fun markAsRead(uid: String, notifId: String) {
        userNotifs(uid).document(notifId).update("read", true)
    }

    fun markAllAsRead(uid: String) {
        userNotifs(uid).get().addOnSuccessListener { snap ->
            snap.documents.forEach { doc ->
                if (doc.getBoolean("read") != true) {
                    doc.reference.update("read", true)
                }
            }
        }
    }
}