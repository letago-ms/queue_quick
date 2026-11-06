package com.example.queuequick

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class OfflineQueueDbHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "queue_quick_offline.db"
        private const val DATABASE_VERSION = 2

        const val TABLE_PENDING_ACTIONS = "pending_actions"
        const val COLUMN_ID = "id"
        const val COLUMN_ACTION_TYPE = "action_type"
        const val COLUMN_PAYLOAD = "payload"
        const val COLUMN_TIMESTAMP = "timestamp"

        const val TABLE_LOCAL_TICKETS = "local_tickets"
        const val COLUMN_TICKET_ID = "ticket_id"
        const val COLUMN_QUEUE_ID = "queue_id"
        const val COLUMN_STATUS = "status"
        const val COLUMN_PATIENT_UID = "patient_uid"
        const val COLUMN_PATIENT_NAME = "patient_name"
        const val COLUMN_PRIORITY = "priority"
        const val COLUMN_TICKET_NUMBER = "ticket_number"

        const val TABLE_SYNC_QUEUE = "sync_queue"
        const val COLUMN_SYNC_ID = "sync_id"

        @Volatile
        private var INSTANCE: OfflineQueueDbHelper? = null

        fun getInstance(context: Context): OfflineQueueDbHelper {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: OfflineQueueDbHelper(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE $TABLE_PENDING_ACTIONS (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_ACTION_TYPE TEXT NOT NULL,
                $COLUMN_PAYLOAD TEXT NOT NULL,
                $COLUMN_TIMESTAMP INTEGER NOT NULL
            )
        """.trimIndent())
        createOfflineTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Add the ticket and sync tables without discarding actions saved by older app versions.
        if (oldVersion < 2) createOfflineTables(db)
    }

    fun addPendingAction(actionType: String, payload: String) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_ACTION_TYPE, actionType)
            put(COLUMN_PAYLOAD, payload)
            put(COLUMN_TIMESTAMP, System.currentTimeMillis())
        }
        db.beginTransaction()
        try {
            check(db.insertOrThrow(TABLE_PENDING_ACTIONS, null, values) != -1L)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    data class PendingAction(val id: Long, val actionType: String, val payload: String, val timestamp: Long)

    fun getAllPendingActions(): List<PendingAction> {
        val list = mutableListOf<PendingAction>()
        val db = readableDatabase
        val cursor = db.query(TABLE_PENDING_ACTIONS, null, null, null, null, null, "$COLUMN_TIMESTAMP ASC")
        cursor.use {
            val idCol = it.getColumnIndex(COLUMN_ID)
            val typeCol = it.getColumnIndex(COLUMN_ACTION_TYPE)
            val payloadCol = it.getColumnIndex(COLUMN_PAYLOAD)
            val timeCol = it.getColumnIndex(COLUMN_TIMESTAMP)
            while (it.moveToNext()) {
                list.add(
                    PendingAction(
                        id = it.getLong(idCol),
                        actionType = it.getString(typeCol),
                        payload = it.getString(payloadCol),
                        timestamp = it.getLong(timeCol)
                    )
                )
            }
        }
        return list
    }

    fun removePendingAction(id: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_PENDING_ACTIONS, "$COLUMN_ID = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    data class LocalTicket(
        val ticketId: String,
        val queueId: String,
        val status: String,
        val timestamp: Long,
        val patientUid: String = "",
        val patientName: String = "",
        val priority: String = "STANDARD",
        val ticketNumber: Long? = null
    )

    // Staff actions and patient ticket changes use separate queues because their payloads differ.
    data class SyncAction(
        val syncId: Long,
        val ticketId: String,
        val actionType: String,
        val status: String
    )

    fun insertLocalTicket(ticket: LocalTicket) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertOrThrow(TABLE_LOCAL_TICKETS, null, ticketValues(ticket))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun updateLocalTicket(ticket: LocalTicket) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val updated = db.update(
                TABLE_LOCAL_TICKETS,
                ticketValues(ticket),
                "$COLUMN_TICKET_ID = ?",
                arrayOf(ticket.ticketId)
            )
            if (updated == 0) db.insertOrThrow(TABLE_LOCAL_TICKETS, null, ticketValues(ticket))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun updateLocalTicketStatus(ticketId: String, queueId: String, status: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put(COLUMN_STATUS, status)
            }
            val updated = db.update(
                TABLE_LOCAL_TICKETS,
                values,
                "$COLUMN_TICKET_ID = ?",
                arrayOf(ticketId)
            )
            if (updated == 0) {
                val ticketValues = ContentValues().apply {
                    put(COLUMN_TICKET_ID, ticketId)
                    put(COLUMN_QUEUE_ID, queueId)
                    put(COLUMN_STATUS, status)
                    put(COLUMN_TIMESTAMP, System.currentTimeMillis())
                    put(COLUMN_PATIENT_UID, "")
                    put(COLUMN_PATIENT_NAME, "")
                    put(COLUMN_PRIORITY, "STANDARD")
                }
                db.insertOrThrow(TABLE_LOCAL_TICKETS, null, ticketValues)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteLocalTicket(ticketId: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_LOCAL_TICKETS, "$COLUMN_TICKET_ID = ?", arrayOf(ticketId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getLocalTicket(ticketId: String): LocalTicket? {
        val cursor = readableDatabase.query(
            TABLE_LOCAL_TICKETS,
            null,
            "$COLUMN_TICKET_ID = ?",
            arrayOf(ticketId),
            null,
            null,
            null
        )
        cursor.use {
            if (!it.moveToFirst()) return null
            return it.toLocalTicket()
        }
    }

    fun getLatestLocalTicket(patientUid: String, queueId: String): LocalTicket? {
        val cursor = readableDatabase.query(
            TABLE_LOCAL_TICKETS,
            null,
            "$COLUMN_PATIENT_UID = ? AND $COLUMN_QUEUE_ID = ? AND $COLUMN_STATUS IN (?, ?, ?, ?, ?)",
            arrayOf(
                patientUid,
                queueId,
                "PENDING_SYNC",
                "PENDING_CANCEL",
                "ACTIVE",
                "JOIN_SYNCED",
                "CANCEL_SYNCED"
            ),
            null,
            null,
            "$COLUMN_TIMESTAMP DESC",
            "1"
        )
        cursor.use {
            if (!it.moveToFirst()) return null
            return it.toLocalTicket()
        }
    }

    fun insertSyncAction(ticketId: String, actionType: String, status: String = "PENDING") {
        val db = writableDatabase
        db.beginTransaction()
        try {
            addSyncActionIfMissing(db, ticketId, actionType, status)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun updateLocalTicketStatusAndQueueAction(
        ticketId: String,
        queueId: String,
        status: String,
        actionType: String
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply { put(COLUMN_STATUS, status) }
            val updated = db.update(
                TABLE_LOCAL_TICKETS,
                values,
                "$COLUMN_TICKET_ID = ?",
                arrayOf(ticketId)
            )
            if (updated == 0) {
                val ticketValues = ContentValues().apply {
                    put(COLUMN_TICKET_ID, ticketId)
                    put(COLUMN_QUEUE_ID, queueId)
                    put(COLUMN_STATUS, status)
                    put(COLUMN_TIMESTAMP, System.currentTimeMillis())
                    put(COLUMN_PATIENT_UID, "")
                    put(COLUMN_PATIENT_NAME, "")
                    put(COLUMN_PRIORITY, "STANDARD")
                }
                db.insertOrThrow(TABLE_LOCAL_TICKETS, null, ticketValues)
            }
            addSyncActionIfMissing(db, ticketId, actionType, "PENDING")
            // Persist the optimistic ticket state and its eventual remote update as one unit.
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun insertTicketAndSyncAction(ticket: LocalTicket, actionType: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertOrThrow(TABLE_LOCAL_TICKETS, null, ticketValues(ticket))
            val action = ContentValues().apply {
                put(COLUMN_TICKET_ID, ticket.ticketId)
                put(COLUMN_ACTION_TYPE, actionType)
                put(COLUMN_STATUS, "PENDING")
            }
            db.insertOrThrow(TABLE_SYNC_QUEUE, null, action)
            // A ticket must never appear locally without its corresponding sync request.
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getPendingSyncActions(): List<SyncAction> {
        val actions = mutableListOf<SyncAction>()
        val cursor = readableDatabase.query(
            TABLE_SYNC_QUEUE,
            null,
            "$COLUMN_STATUS = ?",
            arrayOf("PENDING"),
            null,
            null,
            "$COLUMN_SYNC_ID ASC"
        )
        cursor.use {
            while (it.moveToNext()) {
                actions.add(
                    SyncAction(
                        syncId = it.getLong(it.getColumnIndexOrThrow(COLUMN_SYNC_ID)),
                        ticketId = it.getString(it.getColumnIndexOrThrow(COLUMN_TICKET_ID)),
                        actionType = it.getString(it.getColumnIndexOrThrow(COLUMN_ACTION_TYPE)),
                        status = it.getString(it.getColumnIndexOrThrow(COLUMN_STATUS))
                    )
                )
            }
        }
        return actions
    }

    fun updateSyncAction(action: SyncAction) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put(COLUMN_TICKET_ID, action.ticketId)
                put(COLUMN_ACTION_TYPE, action.actionType)
                put(COLUMN_STATUS, action.status)
            }
            db.update(
                TABLE_SYNC_QUEUE,
                values,
                "$COLUMN_SYNC_ID = ?",
                arrayOf(action.syncId.toString())
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteSyncAction(syncId: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_SYNC_QUEUE, "$COLUMN_SYNC_ID = ?", arrayOf(syncId.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun ticketValues(ticket: LocalTicket) = ContentValues().apply {
        put(COLUMN_TICKET_ID, ticket.ticketId)
        put(COLUMN_QUEUE_ID, ticket.queueId)
        put(COLUMN_STATUS, ticket.status)
        put(COLUMN_TIMESTAMP, ticket.timestamp)
        put(COLUMN_PATIENT_UID, ticket.patientUid)
        put(COLUMN_PATIENT_NAME, ticket.patientName)
        put(COLUMN_PRIORITY, ticket.priority)
        ticket.ticketNumber?.let { put(COLUMN_TICKET_NUMBER, it) } ?: putNull(COLUMN_TICKET_NUMBER)
    }

    private fun android.database.Cursor.toLocalTicket() = LocalTicket(
        ticketId = getString(getColumnIndexOrThrow(COLUMN_TICKET_ID)),
        queueId = getString(getColumnIndexOrThrow(COLUMN_QUEUE_ID)),
        status = getString(getColumnIndexOrThrow(COLUMN_STATUS)),
        timestamp = getLong(getColumnIndexOrThrow(COLUMN_TIMESTAMP)),
        patientUid = getString(getColumnIndexOrThrow(COLUMN_PATIENT_UID)),
        patientName = getString(getColumnIndexOrThrow(COLUMN_PATIENT_NAME)),
        priority = getString(getColumnIndexOrThrow(COLUMN_PRIORITY)),
        ticketNumber = if (isNull(getColumnIndexOrThrow(COLUMN_TICKET_NUMBER))) null
        else getLong(getColumnIndexOrThrow(COLUMN_TICKET_NUMBER))
    )

    private fun createOfflineTables(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $TABLE_LOCAL_TICKETS (
                $COLUMN_TICKET_ID TEXT PRIMARY KEY,
                $COLUMN_QUEUE_ID TEXT NOT NULL,
                $COLUMN_STATUS TEXT NOT NULL,
                $COLUMN_TIMESTAMP INTEGER NOT NULL,
                $COLUMN_PATIENT_UID TEXT NOT NULL,
                $COLUMN_PATIENT_NAME TEXT NOT NULL,
                $COLUMN_PRIORITY TEXT NOT NULL,
                $COLUMN_TICKET_NUMBER INTEGER
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $TABLE_SYNC_QUEUE (
                $COLUMN_SYNC_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_TICKET_ID TEXT NOT NULL,
                $COLUMN_ACTION_TYPE TEXT NOT NULL,
                $COLUMN_STATUS TEXT NOT NULL
            )
        """.trimIndent())
    }

    private fun addSyncActionIfMissing(
        db: SQLiteDatabase,
        ticketId: String,
        actionType: String,
        status: String
    ) {
        val existing = db.query(
            TABLE_SYNC_QUEUE,
            arrayOf(COLUMN_SYNC_ID),
            "$COLUMN_TICKET_ID = ? AND $COLUMN_ACTION_TYPE = ? AND $COLUMN_STATUS = ?",
            arrayOf(ticketId, actionType, status),
            null,
            null,
            null,
            "1"
        )
        val hasExistingAction = existing.use { it.moveToFirst() }
        if (!hasExistingAction) {
            // Repeated UI actions should not enqueue the same still-pending operation twice.
            val values = ContentValues().apply {
                put(COLUMN_TICKET_ID, ticketId)
                put(COLUMN_ACTION_TYPE, actionType)
                put(COLUMN_STATUS, status)
            }
            db.insertOrThrow(TABLE_SYNC_QUEUE, null, values)
        }
    }
}
