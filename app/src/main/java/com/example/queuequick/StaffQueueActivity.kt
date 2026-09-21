package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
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

        // Insets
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

        // RecyclerView
        adapter = QueueEntryAdapter(
            onPrimaryAction = { entry -> onPrimaryAction(entry) },
            onHold = { entry -> onHold(entry) },
            onRemove = { entry -> onRemove(entry) }
        )
        findViewById<RecyclerView>(R.id.recyclerQueue).apply {
            layoutManager = LinearLayoutManager(this@StaffQueueActivity)
            adapter = this@StaffQueueActivity.adapter
        }

        // Call Next button
        findViewById<Button>(R.id.btnCallNext).setOnClickListener { callNext() }

        // Avatar → logout
        findViewById<ImageView>(R.id.imgStaffAvatar).setOnClickListener {
            auth.signOut()
            val i = Intent(this, LoginActivity::class.java)
            i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(i)
            finish()
        }

        // Observe entries live
        entriesListener = QueueRepository.observeAllEntries { list ->
            if (isFinishing || isDestroyed) return@observeAllEntries
            adapter.submit(list)
        }
    }

    // WAITING  → call this patient (CALLED)
    // CALLED   → mark done
    // DONE     → no-op
    private fun onPrimaryAction(entry: QueueRepository.Entry) {
        when (entry.status) {
            "WAITING" -> callSpecific(entry)
            "CALLED", "SERVING" -> markDone(entry)
            else -> Toast.makeText(this, "No action available", Toast.LENGTH_SHORT).show()
        }
    }

    private fun onHold(entry: QueueRepository.Entry) {
        Toast.makeText(this, "Hold isn't implemented yet", Toast.LENGTH_SHORT).show()
    }

    private fun onRemove(entry: QueueRepository.Entry) {
        AlertDialog.Builder(this)
            .setTitle("Remove patient?")
            .setMessage("Skip Q-${entry.ticketNumber} — ${entry.patientName}?")
            .setNegativeButton("Keep", null)
            .setPositiveButton("Skip") { _, _ ->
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
        // Direct call of a specific WAITING entry
        val doc = com.google.firebase.firestore.FirebaseFirestore.getInstance()
            .collection("queues").document(QueueRepository.DEMO_QUEUE_ID)
            .collection("entries").document(entry.id)
        doc.update(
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