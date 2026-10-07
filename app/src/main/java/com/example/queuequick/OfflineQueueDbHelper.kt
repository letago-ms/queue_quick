package com.example.queuequick

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class OfflineQueueDbHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "queue_quick_offline.db"
        private const val DATABASE_VERSION = 1

        const val TABLE_PENDING_ACTIONS = "pending_actions"
        const val COLUMN_ID = "id"
        const val COLUMN_ACTION_TYPE = "action_type"
        const val COLUMN_PAYLOAD = "payload"
        const val COLUMN_TIMESTAMP = "timestamp"

        @Volatile
        private var INSTANCE: OfflineQueueDbHelper? = null

        fun getInstance(context: Context): OfflineQueueDbHelper {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: OfflineQueueDbHelper(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE $TABLE_PENDING_ACTIONS (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_ACTION_TYPE TEXT NOT NULL,
                $COLUMN_PAYLOAD TEXT NOT NULL,
                $COLUMN_TIMESTAMP INTEGER NOT NULL
            )
        """
        db.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PENDING_ACTIONS")
        onCreate(db)
    }

    fun addPendingAction(actionType: String, payload: String) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_ACTION_TYPE, actionType)
            put(COLUMN_PAYLOAD, payload)
            put(COLUMN_TIMESTAMP, System.currentTimeMillis())
        }
        db.insert(TABLE_PENDING_ACTIONS, null, values)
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
        db.delete(TABLE_PENDING_ACTIONS, "$COLUMN_ID = ?", arrayOf(id.toString()))
    }
}
