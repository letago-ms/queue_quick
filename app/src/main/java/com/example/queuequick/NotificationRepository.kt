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
        userNotifs(patientUid).add(doc)
    }

    /** Live stream of the current user's notifications, newest first. */
    fun observeMyNotifications(
        uid: String,
        onUpdate: (List<Notification>) -> Unit
    ): ListenerRegistration {
        return userNotifs(uid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    onUpdate(emptyList())
                    return@addSnapshotListener
                }
                val list = snap.documents
                    .mapNotNull { doc ->
                        doc.toObject(Notification::class.java)?.copy(id = doc.id)
                    }
                    .sortedByDescending { it.createdAt }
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