package com.example.queuequick

import android.content.Context
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import java.util.UUID

/**
 * All queue-related Firestore operations in one place.
 */
object QueueRepository {

    private const val QUEUES = "queues"
    private const val ENTRIES = "entries"

    /** The single queue for this prototype. */
    const val DEMO_QUEUE_ID = "casualty-trauma"

    data class QueueInfo(
        val facilityName: String = "",
        val address: String = "",
        val departmentName: String = "",
        val location: String = "",
        val hours: String = "",
        val status: String = "CLOSED",
        val avgServiceMinutes: Long = 10,
        val currentTicketNumber: Long = 0,
        val nextTicketNumber: Long = 1,
        val currentPositionCount: Long = 0
    )

    data class Entry(
        val id: String = "",
        val patientUid: String = "",
        val patientName: String = "",
        val ticketNumber: Long = 0,
        val status: String = "WAITING",
        val joinedAt: Long = 0,
        val calledAt: Long? = null,
        val doneAt: Long? = null,
        val priority: String = "STANDARD"
    )

    enum class JoinOutcome { SYNCED, PENDING_OFFLINE }
    enum class CancelOutcome { CANCELLED, PENDING_OFFLINE, EXPIRED }

    private fun fs() = FirebaseFirestore.getInstance()
    private fun queueDoc(id: String = DEMO_QUEUE_ID) = fs().collection(QUEUES).document(id)
    private fun entriesCol(id: String = DEMO_QUEUE_ID) = queueDoc(id).collection(ENTRIES)

    fun joinQueueWithOfflineSupport(
        context: Context,
        patientUid: String,
        patientName: String,
        priority: String = "STANDARD",
        queueId: String = DEMO_QUEUE_ID,
        onComplete: (JoinOutcome, Entry?) -> Unit,
        onError: (Exception) -> Unit
    ) {
        // Keep one ID across local storage and Firestore so a retried join can be recognized.
        val ticketId = UUID.randomUUID().toString()
        val localDb = OfflineQueueDbHelper.getInstance(context)
        if (!NetworkUtils.isNetworkAvailable(context)) {
            localDb.insertTicketAndSyncAction(
                OfflineQueueDbHelper.LocalTicket(
                    ticketId = ticketId,
                    queueId = queueId,
                    status = "PENDING_SYNC",
                    timestamp = System.currentTimeMillis(),
                    patientUid = patientUid,
                    patientName = patientName,
                    priority = priority
                ),
                "JOIN"
            )
            OfflineQueueSyncScheduler.enqueue(context)
            LocalNotificationHelper.showNotification(
                context,
                context.getString(R.string.queue_join_pending_title),
                context.getString(R.string.queue_join_pending),
                vibrate = false,
                notificationId = LocalNotificationHelper.queueActionNotificationId(ticketId)
            )
            onComplete(JoinOutcome.PENDING_OFFLINE, null)
            return
        }

        joinQueue(
            patientUid = patientUid,
            patientName = patientName,
            priority = priority,
            queueId = queueId,
            ticketId = ticketId,
            onSuccess = { entry ->
                localDb.updateLocalTicket(
                    OfflineQueueDbHelper.LocalTicket(
                        ticketId = entry.id,
                        queueId = queueId,
                        status = "ACTIVE",
                        timestamp = entry.joinedAt,
                        patientUid = patientUid,
                        patientName = patientName,
                        priority = priority,
                        ticketNumber = entry.ticketNumber
                    )
                )
                LocalNotificationHelper.showNotification(
                    context,
                    context.getString(R.string.queue_joined_notification_title),
                    context.getString(R.string.queue_joined_notification_body, entry.ticketNumber),
                    notificationId = LocalNotificationHelper.queueActionNotificationId(entry.id)
                )
                onComplete(JoinOutcome.SYNCED, entry)
            },
            onError = { error ->
                if (!isOfflineFailure(context, error)) {
                    onError(error)
                    return@joinQueue
                }
                localDb.insertTicketAndSyncAction(
                    OfflineQueueDbHelper.LocalTicket(
                        ticketId = ticketId,
                        queueId = queueId,
                        status = "PENDING_SYNC",
                        timestamp = System.currentTimeMillis(),
                        patientUid = patientUid,
                        patientName = patientName,
                        priority = priority
                    ),
                    "JOIN"
                )
                OfflineQueueSyncScheduler.enqueue(context)
                LocalNotificationHelper.showNotification(
                    context,
                    context.getString(R.string.queue_join_pending_title),
                    context.getString(R.string.queue_join_pending),
                    vibrate = false,
                    notificationId = LocalNotificationHelper.queueActionNotificationId(ticketId)
                )
                onComplete(JoinOutcome.PENDING_OFFLINE, null)
            }
        )
    }

    /** Subscribe to a queue's live info. Returns a listener you can remove in onStop. */
    fun observeQueue(
        queueId: String = DEMO_QUEUE_ID,
        onUpdate: (QueueInfo?) -> Unit
    ): ListenerRegistration {
        return queueDoc(queueId).addSnapshotListener { snap, err ->
            if (err != null || snap == null || !snap.exists()) {
                onUpdate(null)
                return@addSnapshotListener
            }
            val q = snap.toObject(QueueInfo::class.java)
            onUpdate(q)
        }
    }

    /** Subscribe to a patient's own entry. */
    fun observeMyEntry(
        patientUid: String,
        queueId: String = DEMO_QUEUE_ID,
        onUpdate: (Entry?) -> Unit
    ): ListenerRegistration {
        return entriesCol(queueId)
            .whereEqualTo("patientUid", patientUid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null || snap.isEmpty) {
                    onUpdate(null)
                    return@addSnapshotListener
                }

                val active = snap.documents
                    .mapNotNull { doc -> doc.toObject(Entry::class.java)?.copy(id = doc.id) }
                    .filter { it.status == "WAITING" || it.status == "CALLED" || it.status == "SERVING" }
                    .maxByOrNull { it.joinedAt }

                onUpdate(active)
            }
    }
    /** Join the queue: assign a ticket number atomically, then write the entry. */
    fun joinQueue(
        patientUid: String,
        patientName: String,
        priority: String = "STANDARD",
        queueId: String = DEMO_QUEUE_ID,
        ticketId: String = UUID.randomUUID().toString(),
        onSuccess: (Entry) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val queueRef = queueDoc(queueId)
        val entryRef = entriesCol(queueId).document(ticketId)

        fs().runTransaction { txn ->
            val snapshot = txn.get(queueRef)
            if (!snapshot.exists()) {
                throw IllegalStateException("Queue does not exist")
            }
            val nextTicket = snapshot.getLong("nextTicketNumber") ?: 1L
            val positionCount = snapshot.getLong("currentPositionCount") ?: 0L

            // Increment ticket + position count on the queue
            txn.update(queueRef, "nextTicketNumber", nextTicket + 1)
            txn.update(queueRef, "currentPositionCount", positionCount + 1)
            txn.update(queueRef, "updatedAt", FieldValue.serverTimestamp())

            nextTicket // returned to the completion listener
        }.addOnSuccessListener { ticket ->
            val entry = hashMapOf(
                "patientUid" to patientUid,
                "patientName" to patientName,
                "ticketNumber" to ticket,
                "status" to "WAITING",
                "priority" to priority,
                "joinedAt" to System.currentTimeMillis(),
                "calledAt" to null,
                "doneAt" to null
            )
            entryRef.set(entry)
                .addOnSuccessListener { doc ->
                    onSuccess(
                        Entry(
                            id = ticketId,
                            patientUid = patientUid,
                            patientName = patientName,
                            ticketNumber = ticket,
                            status = "WAITING",
                            priority = priority,
                            joinedAt = System.currentTimeMillis()
                        )
                    )
                }
                .addOnFailureListener { onError(it) }
        }.addOnFailureListener { onError(it) }
    }

    fun syncPendingJoin(
        context: Context,
        ticket: OfflineQueueDbHelper.LocalTicket,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val entryRef = entriesCol(ticket.queueId).document(ticket.ticketId)
        val queueRef = queueDoc(ticket.queueId)
        fs().runTransaction { txn ->
            // A previous attempt may have reached Firestore before its callback was lost;
            // reuse that ticket instead of allocating a second queue number.
            val existing = txn.get(entryRef)
            if (existing.exists()) {
                existing.getLong("ticketNumber") ?: 0L
            } else {
                val queue = txn.get(queueRef)
                if (!queue.exists()) throw IllegalStateException("Queue does not exist")
                val nextTicket = queue.getLong("nextTicketNumber") ?: 1L
                val positionCount = queue.getLong("currentPositionCount") ?: 0L
                txn.update(queueRef, "nextTicketNumber", nextTicket + 1)
                txn.update(queueRef, "currentPositionCount", positionCount + 1)
                txn.update(queueRef, "updatedAt", FieldValue.serverTimestamp())
                txn.set(
                    entryRef,
                    hashMapOf(
                        "patientUid" to ticket.patientUid,
                        "patientName" to ticket.patientName,
                        "ticketNumber" to nextTicket,
                        "status" to "WAITING",
                        "priority" to ticket.priority,
                        "joinedAt" to ticket.timestamp,
                        "calledAt" to null,
                        "doneAt" to null
                    )
                )
                nextTicket
            }
        }.addOnSuccessListener { ticketNumber ->
            OfflineQueueDbHelper.getInstance(context).updateLocalTicket(
                ticket.copy(status = "JOIN_SYNCED", ticketNumber = ticketNumber)
            )
            onSuccess()
        }.addOnFailureListener(onError)
    }

    fun cancelQueue(
        context: Context,
        ticketId: String,
        queueId: String = DEMO_QUEUE_ID,
        onComplete: (CancelOutcome) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val localDb = OfflineQueueDbHelper.getInstance(context)
        val ticket = localDb.getLocalTicket(ticketId)
        // If a join is still pending, queue its cancellation after the join instead of
        // trying to cancel a Firestore entry that does not exist yet.
        if (!NetworkUtils.isNetworkAvailable(context) ||
            ticket?.status == "PENDING_SYNC" ||
            ticket?.status == "PENDING_CANCEL"
        ) {
            localDb.updateLocalTicketStatusAndQueueAction(
                ticketId = ticketId,
                queueId = queueId,
                status = "PENDING_CANCEL",
                actionType = "CANCEL"
            )
            OfflineQueueSyncScheduler.enqueue(context)
            LocalNotificationHelper.showNotification(
                context,
                context.getString(R.string.queue_cancel_pending_title),
                context.getString(R.string.queue_cancel_pending),
                vibrate = false,
                notificationId = LocalNotificationHelper.queueActionNotificationId(ticketId, cancellation = true)
            )
            onComplete(CancelOutcome.PENDING_OFFLINE)
            return
        }

        cancelRemote(ticketId, queueId) { result, error ->
            if (error != null) {
                if (isOfflineFailure(context, error)) {
                    localDb.updateLocalTicketStatusAndQueueAction(
                        ticketId = ticketId,
                        queueId = queueId,
                        status = "PENDING_CANCEL",
                        actionType = "CANCEL"
                    )
                    OfflineQueueSyncScheduler.enqueue(context)
                    LocalNotificationHelper.showNotification(
                        context,
                        context.getString(R.string.queue_cancel_pending_title),
                        context.getString(R.string.queue_cancel_pending),
                        vibrate = false,
                        notificationId = LocalNotificationHelper.queueActionNotificationId(
                            ticketId,
                            cancellation = true
                        )
                    )
                    onComplete(CancelOutcome.PENDING_OFFLINE)
                    return@cancelRemote
                }
                onError(error)
                return@cancelRemote
            }
            val status = if (result == CancelOutcome.EXPIRED) "EXPIRED" else "CANCELLED"
            val updatedTicket = ticket?.copy(status = status)
            if (updatedTicket != null) {
                localDb.updateLocalTicket(updatedTicket)
            } else {
                localDb.updateLocalTicketStatus(ticketId, queueId, status)
            }
            if (result == CancelOutcome.CANCELLED) {
                LocalNotificationHelper.showNotification(
                    context,
                    context.getString(R.string.queue_cancelled_notification_title),
                    context.getString(R.string.queue_cancelled_notification_body),
                    notificationId = LocalNotificationHelper.queueActionNotificationId(
                        ticketId,
                        cancellation = true
                    )
                )
            }
            onComplete(result ?: CancelOutcome.CANCELLED)
        }
    }

    private fun isOfflineFailure(context: Context, error: Exception): Boolean {
        if (!NetworkUtils.isNetworkAvailable(context)) return true
        val firestoreError = error as? FirebaseFirestoreException ?: return false
        return firestoreError.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            firestoreError.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
    }

    fun syncPendingCancel(
        context: Context,
        ticket: OfflineQueueDbHelper.LocalTicket,
        onHandled: (CancelOutcome) -> Unit,
        onError: (Exception) -> Unit
    ) {
        cancelRemote(ticket.ticketId, ticket.queueId) { result, error ->
            if (error != null) {
                onError(error)
                return@cancelRemote
            }
            OfflineQueueDbHelper.getInstance(context).updateLocalTicket(
                ticket.copy(status = if (result == CancelOutcome.EXPIRED) "EXPIRED" else "CANCEL_SYNCED")
            )
            onHandled(result ?: CancelOutcome.CANCELLED)
        }
    }

    private fun cancelRemote(
        ticketId: String,
        queueId: String,
        onComplete: (CancelOutcome?, Exception?) -> Unit
    ) {
        val doc = entriesCol(queueId).document(ticketId)
        fs().runTransaction { txn ->
            val snap = txn.get(doc)
            if (!snap.exists()) throw IllegalStateException("Entry not found: $ticketId")
            when (snap.getString("status")) {
                "SERVED", "DONE" -> CancelOutcome.EXPIRED
                "CANCELLED" -> CancelOutcome.CANCELLED
                else -> {
                    txn.update(doc, "status", "CANCELLED")
                    txn.update(doc, "doneAt", System.currentTimeMillis())
                    CancelOutcome.CANCELLED
                }
            }
        }.addOnSuccessListener { onComplete(it, null) }
            .addOnFailureListener { onComplete(null, it) }
    }

    /**
     * Observe the number of WAITING entries with a lower ticket number than [myTicketNumber].
     * Fires whenever the waiting list changes. Passes the count, or null on error.
     */
    fun observeWaitingAhead(
        myTicketNumber: Long,
        queueId: String = DEMO_QUEUE_ID,
        onUpdate: (Int?) -> Unit
    ): ListenerRegistration {
        return entriesCol(queueId)
            .whereEqualTo("status", "WAITING")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    onUpdate(null)
                    return@addSnapshotListener
                }
                val ahead = snap.documents.count { doc ->
                    (doc.getLong("ticketNumber") ?: Long.MAX_VALUE) < myTicketNumber
                }
                onUpdate(ahead)
            }
    }

    /** Set the entry's status to CANCELLED. */
    fun cancelMyEntry(
        entryId: String,
        queueId: String = DEMO_QUEUE_ID,
        onDone: (Boolean) -> Unit
    ) {
        val doc = entriesCol(queueId).document(entryId)
        val queueRef = queueDoc(queueId)

        fs().runTransaction { txn ->
            // --- ALL READS FIRST ---
            val snap = txn.get(doc)


            if (!snap.exists()) throw IllegalStateException("Entry not found: $entryId")
            if (snap.getString("status") == "CANCELLED") return@runTransaction


            // --- THEN ALL WRITES ---
            txn.update(doc, "status", "CANCELLED")
            txn.update(doc, "doneAt", System.currentTimeMillis())

        }
            .addOnSuccessListener { onDone(true) }
            .addOnFailureListener { e ->

                onDone(false)
            }
    }
    /**
     * Check if [patientUid] already has an active entry (WAITING / CALLED / SERVING).
     * Returns the existing entry if so, null otherwise.
     */
    fun findActiveEntry(
        patientUid: String,
        queueId: String = DEMO_QUEUE_ID,
        onResult: (Entry?) -> Unit
    ) {
        entriesCol(queueId)
            .whereEqualTo("patientUid", patientUid)
            .get()
            .addOnSuccessListener { snap ->
                val active = snap.documents.firstOrNull { doc ->
                    val status = doc.getString("status") ?: ""
                    status == "WAITING" || status == "CALLED" || status == "SERVING"
                }
                onResult(active?.toObject(Entry::class.java)?.copy(id = active.id))
            }
            .addOnFailureListener { onResult(null) }
    }
    /** Observe the total count of WAITING entries in the queue. */
    fun observeWaitingCount(
        queueId: String = DEMO_QUEUE_ID,
        onUpdate: (Int?) -> Unit
    ): ListenerRegistration {
        return entriesCol(queueId)
            .whereEqualTo("status", "WAITING")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    onUpdate(null)
                    return@addSnapshotListener
                }
                onUpdate(snap.size())
            }
    }
    // ───────────────────────────────────────────────────────────
    // Staff-side operations
    // ───────────────────────────────────────────────────────────

    /** Observe ALL entries in a queue, sorted by ticket number ascending. */
    fun observeAllEntries(
        queueId: String = DEMO_QUEUE_ID,
        onUpdate: (List<Entry>) -> Unit
    ): ListenerRegistration {
        return entriesCol(queueId)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    onUpdate(emptyList())
                    return@addSnapshotListener
                }
                val list = snap.documents
                    .mapNotNull { doc -> doc.toObject(Entry::class.java)?.copy(id = doc.id) }
                    .sortedBy { it.ticketNumber }
                onUpdate(list)
            }
    }

    /**
     * Staff taps "Call Next":
     * Finds the lowest-ticket WAITING entry, sets it to CALLED,
     * and writes a notification to that patient's feed.
     */
    fun callNext(
        staffName: String = "Staff",
        queueId: String = DEMO_QUEUE_ID,
        onDone: (Entry?) -> Unit
    ) {
        // Step 1: read all WAITING entries, pick the lowest
        entriesCol(queueId)
            .whereEqualTo("status", "WAITING")
            .get()
            .addOnSuccessListener { snap ->
                val next = snap.documents
                    .mapNotNull { doc -> doc.toObject(Entry::class.java)?.copy(id = doc.id) }
                    .minByOrNull { it.ticketNumber }

                if (next == null) {
                    onDone(null)  // nothing to call
                    return@addOnSuccessListener
                }

                // Step 2: mark as CALLED
                entriesCol(queueId).document(next.id).update(
                    mapOf(
                        "status" to "CALLED",
                        "calledAt" to System.currentTimeMillis()
                    )
                ).addOnSuccessListener {
                    // Step 3: fire a notification to the patient
                    NotificationRepository.sendToUser(
                        patientUid = next.patientUid,
                        title = "You're up!",
                        body = "Ticket Q-${next.ticketNumber} — please proceed to the desk.",
                        type = "CALLED",
                        entryId = next.id,
                        ticketNumber = next.ticketNumber
                    )
                    onDone(next)
                }.addOnFailureListener {
                    onDone(null)
                }
            }
            .addOnFailureListener { onDone(null) }
    }

    /** Staff marks a specific entry as DONE. */
    fun markEntryDone(
        entryId: String,
        queueId: String = DEMO_QUEUE_ID,
        onDone: (Boolean) -> Unit
    ) {
        val doc = entriesCol(queueId).document(entryId)
        doc.get().addOnSuccessListener { snap ->
            val ticket = snap.getLong("ticketNumber") ?: 0L
            val uid = snap.getString("patientUid").orEmpty()
            doc.update(
                mapOf(
                    "status" to "DONE",
                    "doneAt" to System.currentTimeMillis()
                )
            ).addOnSuccessListener {
                if (uid.isNotEmpty()) {
                    NotificationRepository.sendToUser(
                        patientUid = uid,
                        title = "Visit complete",
                        body = "Ticket Q-$ticket — thanks for using QueueQuick.",
                        type = "DONE",
                        entryId = entryId,
                        ticketNumber = ticket
                    )
                }
                onDone(true)
            }.addOnFailureListener { onDone(false) }
        }.addOnFailureListener { onDone(false) }
    }

    /** Staff marks a specific entry as SKIPPED. */
    fun skipEntry(
        entryId: String,
        queueId: String = DEMO_QUEUE_ID,
        onDone: (Boolean) -> Unit
    ) {
        val doc = entriesCol(queueId).document(entryId)
        doc.get().addOnSuccessListener { snap ->
            val ticket = snap.getLong("ticketNumber") ?: 0L
            val uid = snap.getString("patientUid").orEmpty()
            doc.update(
                mapOf(
                    "status" to "SKIPPED",
                    "doneAt" to System.currentTimeMillis()
                )
            ).addOnSuccessListener {
                if (uid.isNotEmpty()) {
                    NotificationRepository.sendToUser(
                        patientUid = uid,
                        title = "Ticket skipped",
                        body = "Ticket Q-$ticket was skipped. Please ask at the desk if you're still present.",
                        type = "SKIPPED",
                        entryId = entryId,
                        ticketNumber = ticket
                    )
                }
                onDone(true)
            }.addOnFailureListener { onDone(false) }
        }.addOnFailureListener { onDone(false) }
    }
}