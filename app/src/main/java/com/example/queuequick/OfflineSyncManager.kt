package com.example.queuequick

import android.content.Context
import android.util.Log

object OfflineSyncManager {

    private const val TAG = "OfflineSyncManager"

    fun syncPendingActions(context: Context, onComplete: ((Int) -> Unit)? = null) {
        if (!NetworkUtils.isNetworkAvailable(context)) {
            onComplete?.invoke(0)
            return
        }

        syncOfflineActions(context)
        val dbHelper = OfflineQueueDbHelper.getInstance(context)
        val pending = dbHelper.getAllPendingActions()
        if (pending.isEmpty()) {
            onComplete?.invoke(0)
            return
        }

        var syncedCount = 0
        val total = pending.size

        for (action in pending) {
            when (action.actionType) {
                "JOIN_QUEUE" -> {
                    // payload format: patientUid|patientName|priority|queueId
                    val parts = action.payload.split("|")
                    if (parts.size >= 4) {
                        val uid = parts[0]
                        val name = parts[1]
                        val priority = parts[2]
                        val queueId = parts[3]
                        QueueRepository.joinQueue(
                            patientUid = uid,
                            patientName = name,
                            priority = priority,
                            queueId = queueId,
                            onSuccess = {
                                dbHelper.removePendingAction(action.id)
                                syncedCount++
                                checkDone(syncedCount, total, onComplete)
                            },
                            onError = {
                                Log.e(TAG, "Failed to sync joinQueue: ${it.message}")
                                checkDone(syncedCount, total, onComplete)
                            }
                        )
                    } else {
                        dbHelper.removePendingAction(action.id)
                        syncedCount++
                        checkDone(syncedCount, total, onComplete)
                    }
                }
                "MARK_DONE" -> {
                    // payload format: entryId|queueId
                    val parts = action.payload.split("|")
                    if (parts.size >= 2) {
                        val entryId = parts[0]
                        val queueId = parts[1]
                        QueueRepository.markEntryDone(entryId, queueId) { ok ->
                            if (ok) {
                                dbHelper.removePendingAction(action.id)
                                syncedCount++
                            }
                            checkDone(syncedCount, total, onComplete)
                        }
                    } else {
                        dbHelper.removePendingAction(action.id)
                        syncedCount++
                        checkDone(syncedCount, total, onComplete)
                    }
                }
                "SKIP_ENTRY" -> {
                    // payload format: entryId|queueId
                    val parts = action.payload.split("|")
                    if (parts.size >= 2) {
                        val entryId = parts[0]
                        val queueId = parts[1]
                        QueueRepository.skipEntry(entryId, queueId) { ok ->
                            if (ok) {
                                dbHelper.removePendingAction(action.id)
                                syncedCount++
                            }
                            checkDone(syncedCount, total, onComplete)
                        }
                    } else {
                        dbHelper.removePendingAction(action.id)
                        syncedCount++
                        checkDone(syncedCount, total, onComplete)
                    }
                }
                "CALL_NEXT" -> {
                    // payload format: queueId
                    val queueId = action.payload
                    QueueRepository.callNext("Staff", queueId) { entry ->
                        if (entry != null) {
                            dbHelper.removePendingAction(action.id)
                            syncedCount++
                        }
                        checkDone(syncedCount, total, onComplete)
                    }
                }
                else -> {
                    dbHelper.removePendingAction(action.id)
                    syncedCount++
                    checkDone(syncedCount, total, onComplete)
                }
            }
        }
    }

    fun syncOfflineActions(
        context: Context,
        onActionSynced: ((OfflineQueueDbHelper.LocalTicket) -> Unit)? = null
    ) {
        if (!NetworkUtils.isNetworkAvailable(context)) return

        val dbHelper = OfflineQueueDbHelper.getInstance(context)
        val pending = dbHelper.getPendingSyncActions()
        fun processNext(index: Int) {
            if (index >= pending.size || !NetworkUtils.isNetworkAvailable(context)) return
            val action = pending[index]
            val ticket = dbHelper.getLocalTicket(action.ticketId)
            if (ticket == null) {
                Log.e(TAG, "Cannot sync ${action.actionType}: local ticket ${action.ticketId} is missing")
                return
            }

            when (action.actionType) {
                "JOIN" -> QueueRepository.syncPendingJoin(
                    context = context,
                    ticket = ticket,
                    onSuccess = {
                        dbHelper.deleteSyncAction(action.syncId)
                        dbHelper.getLocalTicket(ticket.ticketId)?.let { onActionSynced?.invoke(it) }
                        processNext(index + 1)
                    },
                    onError = { Log.e(TAG, "Failed to sync join ${ticket.ticketId}: ${it.message}") }
                )
                "CANCEL" -> QueueRepository.syncPendingCancel(
                    context = context,
                    ticket = ticket,
                    onHandled = {
                        dbHelper.deleteSyncAction(action.syncId)
                        dbHelper.getLocalTicket(ticket.ticketId)?.let { onActionSynced?.invoke(it) }
                        processNext(index + 1)
                    },
                    onError = { Log.e(TAG, "Failed to sync cancel ${ticket.ticketId}: ${it.message}") }
                )
                else -> Log.e(TAG, "Unsupported offline action type: ${action.actionType}")
            }
        }
        processNext(0)
    }

    private fun checkDone(synced: Int, total: Int, onComplete: ((Int) -> Unit)?) {
        if (synced >= total) {
            onComplete?.invoke(synced)
        }
    }
}
