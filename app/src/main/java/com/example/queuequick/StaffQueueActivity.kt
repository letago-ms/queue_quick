package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class StaffQueueActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var adapter: QueueEntryAdapter
    private var entriesListener: ListenerRegistration? = null
    private var calling = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_staff_queue)

        auth = FirebaseAuth.getInstance()

        val main = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(left = bars.left, top = bars.top, right = bars.right)
            insets
        }
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(bottom = bars.bottom)
            insets
        }

        StaffDrawerHelper.setup(this, menuButtonId = R.id.btnOpenMenu)
        StaffBottomNavHelper.setup(this, currentTab = R.id.nav_staff_queue)

        adapter = QueueEntryAdapter(
            onPrimaryAction = { entry -> onPrimaryAction(entry) },
            onRemove = { entry -> onRemove(entry) }
        )
        findViewById<RecyclerView>(R.id.recyclerQueue).apply {
            layoutManager = LinearLayoutManager(this@StaffQueueActivity)
            adapter = this@StaffQueueActivity.adapter
        }

        findViewById<Button>(R.id.btnCallNext).setOnClickListener { callNext() }

        StaffAuthHelper.attachAvatarLogout(this, R.id.imgStaffAvatar)

        entriesListener = QueueRepository.observeAllEntries { list ->
            if (isFinishing || isDestroyed) return@observeAllEntries
            adapter.submit(list)

            // Empty state toggle
            val emptyState = findViewById<TextView>(R.id.txtQueueEmpty)
            val recycler = findViewById<RecyclerView>(R.id.recyclerQueue)
            if (list.isEmpty()) {
                emptyState.visibility = View.VISIBLE
                recycler.visibility = View.GONE
            } else {
                emptyState.visibility = View.GONE
                recycler.visibility = View.VISIBLE
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Retry staff actions saved during a previous offline session.
        OfflineSyncManager.syncPendingActions(this)
    }

    private fun onPrimaryAction(entry: QueueRepository.Entry) {
        when (entry.status) {
            "WAITING" -> callSpecific(entry)
            "CALLED", "SERVING" -> markDone(entry)
            else -> Toast.makeText(this, "No action available", Toast.LENGTH_SHORT).show()
        }
    }

    private fun onRemove(entry: QueueRepository.Entry) {
        AlertDialog.Builder(this)
            .setTitle("Remove patient?")
            .setMessage("Skip Q-${entry.ticketNumber} — ${entry.patientName}?")
            .setNegativeButton("Keep", null)
            .setPositiveButton("Skip") { _, _ ->
                if (!NetworkUtils.isNetworkAvailable(this)) {
                    // Store the action locally; syncPendingActions replays it after connectivity returns.
                    OfflineQueueDbHelper.getInstance(this).addPendingAction("SKIP_ENTRY", "${entry.id}|${QueueRepository.DEMO_QUEUE_ID}")
                    Toast.makeText(this, "Offline: Skip queued for sync", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                QueueRepository.skipEntry(entry.id) { ok ->
                    Toast.makeText(
                        this,
                        if (ok) "Skipped Q-${entry.ticketNumber}" else "Failed to skip",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .show()
    }

    private fun callNext() {
        if (calling) return
        if (!NetworkUtils.isNetworkAvailable(this)) {
            // The server chooses the next waiting ticket when this action is replayed online.
            OfflineQueueDbHelper.getInstance(this).addPendingAction("CALL_NEXT", QueueRepository.DEMO_QUEUE_ID)
            Toast.makeText(this, "Offline: Call next queued for sync", Toast.LENGTH_SHORT).show()
            return
        }
        calling = true
        val btn = findViewById<Button>(R.id.btnCallNext)
        btn.isEnabled = false

        QueueRepository.callNext { called ->
            calling = false
            btn.isEnabled = true
            if (called != null) {
                Toast.makeText(this, "Called Q-${called.ticketNumber}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "No one waiting", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun callSpecific(entry: QueueRepository.Entry) {
        if (!NetworkUtils.isNetworkAvailable(this)) {
            // Preserve the staff action for replay instead of presenting a network failure.
            OfflineQueueDbHelper.getInstance(this).addPendingAction("MARK_DONE", "${entry.id}|${QueueRepository.DEMO_QUEUE_ID}")
            Toast.makeText(this, "Offline: Call/Action queued for sync", Toast.LENGTH_SHORT).show()
            return
        }
        FirebaseFirestore.getInstance()
            .collection("queues").document(QueueRepository.DEMO_QUEUE_ID)
            .collection("entries").document(entry.id)
            .update(
                mapOf(
                    "status" to "CALLED",
                    "calledAt" to System.currentTimeMillis()
                )
            ).addOnSuccessListener {
                NotificationRepository.sendToUser(
                    patientUid = entry.patientUid,
                    title = "You're up!",
                    body = "Ticket Q-${entry.ticketNumber} — please proceed to the desk.",
                    type = "CALLED",
                    entryId = entry.id,
                    ticketNumber = entry.ticketNumber
                )
                Toast.makeText(this, "Called Q-${entry.ticketNumber}", Toast.LENGTH_SHORT).show()
            }.addOnFailureListener {
                Toast.makeText(this, "Failed to call", Toast.LENGTH_SHORT).show()
            }
    }

    private fun markDone(entry: QueueRepository.Entry) {
        if (!NetworkUtils.isNetworkAvailable(this)) {
            OfflineQueueDbHelper.getInstance(this).addPendingAction("MARK_DONE", "${entry.id}|${QueueRepository.DEMO_QUEUE_ID}")
            Toast.makeText(this, "Offline: Mark done queued for sync", Toast.LENGTH_SHORT).show()
            return
        }
        QueueRepository.markEntryDone(entry.id) { ok ->
            Toast.makeText(
                this,
                if (ok) "Q-${entry.ticketNumber} marked done" else "Failed",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onStop() {
        super.onStop()
        entriesListener?.remove()
        entriesListener = null
    }
}