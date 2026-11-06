package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class ViewQueueActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var drawerListener: ListenerRegistration? = null
    private var entryListener: ListenerRegistration? = null
    private var positionListener: ListenerRegistration? = null

    private var myEntry: QueueRepository.Entry? = null
    private var localTicket: OfflineQueueDbHelper.LocalTicket? = null
    private var avgServiceMinutes: Long = 10
    private var lastAheadCount: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_live_ticket)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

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

        DrawerHelper.setup(this, menuButtonId = R.id.btnOpenMenu)
        drawerListener = DrawerHelper.bindTicketToDrawer(this)
        BottomNavHelper.setup(this, currentTab = R.id.nav_bookings)

        // Cancel
        findViewById<LinearLayout>(R.id.btnCancelTicket).setOnClickListener { confirmCancel() }

        // Avatar logout (with confirmation)
        PatientAuthHelper.attachAvatarLogout(this, R.id.imgAvatar)

        val uid = auth.currentUser?.uid
        if (uid == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        localTicket = OfflineQueueDbHelper.getInstance(this)
            .getLatestLocalTicket(uid, QueueRepository.DEMO_QUEUE_ID)
        // Schedule a retry whenever the patient opens their ticket view.
        OfflineQueueSyncScheduler.enqueue(this)

        // Load avg service + dept info
        db.collection("queues").document(QueueRepository.DEMO_QUEUE_ID).get()
            .addOnSuccessListener { doc ->
                avgServiceMinutes = doc.getLong("avgServiceMinutes") ?: 10
                findViewById<TextView>(R.id.txtDepartment).text =
                    doc.getString("departmentName").orEmpty().ifBlank {
                        getString(R.string.ticket_dept_title)
                    }
                findViewById<TextView>(R.id.txtDepartmentLocation).text =
                    doc.getString("location").orEmpty().ifBlank {
                        getString(R.string.ticket_dept_body)
                    }
                bindPosition(lastAheadCount)
            }

        // Observe my entry live
        entryListener = QueueRepository.observeMyEntry(uid) { entry ->
            if (isFinishing || isDestroyed) return@observeMyEntry
            localTicket = OfflineQueueDbHelper.getInstance(this)
                .getLatestLocalTicket(uid, QueueRepository.DEMO_QUEUE_ID)
            if (localTicket?.status == "PENDING_CANCEL" ||
                (localTicket?.status == "PENDING_SYNC" && entry == null)
            ) {
                // Prefer the local pending state until its matching server update is observed.
                showPendingTicket(checkNotNull(localTicket))
                return@observeMyEntry
            }
            myEntry = entry
            if (entry == null) {
                val savedTicket = localTicket
                if (savedTicket?.ticketNumber != null &&
                    (savedTicket.status == "ACTIVE" || savedTicket.status == "JOIN_SYNCED")
                ) {
                    bindEntry(
                        QueueRepository.Entry(
                            id = savedTicket.ticketId,
                            patientUid = savedTicket.patientUid,
                            patientName = savedTicket.patientName,
                            ticketNumber = savedTicket.ticketNumber,
                            joinedAt = savedTicket.timestamp,
                            priority = savedTicket.priority
                        )
                    )
                    return@observeMyEntry
                }
                Toast.makeText(this, R.string.queue_not_joined, Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, EnterQueueActivity::class.java))
                finish()
                return@observeMyEntry
            }

            bindEntry(entry)


        }
    } // ⬅️ End of onCreate

    private fun bindEntry(entry: QueueRepository.Entry) {
        findViewById<TextView>(R.id.txtOfflineSyncMessage).visibility = View.GONE
        findViewById<TextView>(R.id.txtTicketNumber).text = "Q-${entry.ticketNumber}"
        findViewById<TextView>(R.id.txtPatientName).text = entry.patientName
        findViewById<LinearLayout>(R.id.btnCancelTicket).isEnabled = true

        val statusView = findViewById<TextView>(R.id.txtTicketStatus)
        when (entry.status) {
            "WAITING" -> {
                statusView.setText(R.string.ticket_status_live)
                statusView.setTextColor(getColor(R.color.qq_accent))
            }
            "CALLED", "SERVING" -> {
                statusView.setText(R.string.queue_status_youre_up)
                statusView.setTextColor(getColor(R.color.qq_accent))
            }
            "DONE" -> statusView.setText(R.string.queue_status_completed)
            "CANCELLED" -> {
                Toast.makeText(this, R.string.queue_ticket_cancelled, Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, PatientHomeActivity::class.java))
                finish()
            }
        }
    }

    private fun showPendingTicket(ticket: OfflineQueueDbHelper.LocalTicket) {
        val isCancellationPending = ticket.status == "PENDING_CANCEL"
        findViewById<TextView>(R.id.txtTicketStatus).setText(
            if (isCancellationPending) R.string.queue_status_pending_cancel
            else R.string.queue_status_pending_sync
        )
        findViewById<TextView>(R.id.txtTicketNumber).text =
            ticket.ticketNumber?.let { "Q-$it" } ?: getString(R.string.queue_ticket_number_pending)
        findViewById<TextView>(R.id.txtPatientName).text = ticket.patientName
        findViewById<TextView>(R.id.txtOfflineSyncMessage).apply {
            setText(
                if (isCancellationPending) R.string.queue_pending_cancellation
                else R.string.queue_pending_ticket
            )
            visibility = View.VISIBLE
        }
        findViewById<TextView>(R.id.txtPosition).text = getString(R.string.queue_ticket_number_pending)
        findViewById<TextView>(R.id.txtEstimatedWait).text =
            getString(if (isCancellationPending) R.string.queue_pending_cancellation else R.string.queue_pending_ticket)
        findViewById<LinearLayout>(R.id.btnCancelTicket).isEnabled = !isCancellationPending
    }

    private fun bindPosition(ahead: Int) {
        lastAheadCount = ahead
        findViewById<TextView>(R.id.txtPosition).text =
            getString(R.string.queue_position_format, ahead + 1)

        val waitMinutes = ahead * avgServiceMinutes
        findViewById<TextView>(R.id.txtEstimatedWait).text =
            if (waitMinutes <= 0) getString(R.string.queue_youre_next)
            else getString(R.string.queue_estimated_wait, formatQueueWait(waitMinutes))
    }

    private fun formatQueueWait(minutes: Long): String {
        val hours = minutes / 60
        val remainingMinutes = minutes % 60
        return when {
            hours == 0L -> resources.getQuantityString(R.plurals.queue_minutes_short, minutes.toInt(), minutes)
            remainingMinutes == 0L -> resources.getQuantityString(R.plurals.queue_hours_short, hours.toInt(), hours)
            else -> getString(
                R.string.queue_hours_minutes_short,
                resources.getQuantityString(R.plurals.queue_hours_short, hours.toInt(), hours),
                resources.getQuantityString(R.plurals.queue_minutes_short, remainingMinutes.toInt(), remainingMinutes)
            )
        }
    }

    private fun confirmCancel() {
        AlertDialog.Builder(this)
            .setTitle(R.string.queue_cancel_title)
            .setMessage(R.string.queue_cancel_message)
            .setNegativeButton(R.string.queue_keep_waiting, null)
            .setPositiveButton(R.string.action_cancel_ticket) { _, _ -> doCancel() }
            .show()
    }

    private fun doCancel() {
        val entry = myEntry
        val ticketId = entry?.id ?: localTicket?.ticketId
        if (ticketId == null) {
            Toast.makeText(this, R.string.queue_no_ticket_to_cancel, Toast.LENGTH_SHORT).show()
            return
        }
        QueueRepository.cancelQueue(
            context = this,
            ticketId = ticketId,
            queueId = entry?.let { QueueRepository.DEMO_QUEUE_ID } ?: localTicket?.queueId
                ?: QueueRepository.DEMO_QUEUE_ID,
            onComplete = { outcome ->
                if (!isFinishing && !isDestroyed) {
                    if (outcome == QueueRepository.CancelOutcome.PENDING_OFFLINE) {
                        localTicket = OfflineQueueDbHelper.getInstance(this)
                            .getLocalTicket(ticketId)
                        Toast.makeText(this, R.string.queue_cancel_pending, Toast.LENGTH_LONG).show()
                        localTicket?.let(::showPendingTicket)
                    } else if (outcome == QueueRepository.CancelOutcome.CANCELLED) {
                        Toast.makeText(this, R.string.queue_ticket_cancelled, Toast.LENGTH_SHORT).show()
                        startActivity(Intent(this, PatientHomeActivity::class.java))
                        finish()
                    } else {
                        Toast.makeText(this, R.string.queue_cancel_failed, Toast.LENGTH_LONG).show()
                    }
                }
            },
            onError = {
                Toast.makeText(this, R.string.queue_cancel_failed, Toast.LENGTH_LONG).show()
            }
        )
    }

    override fun onStop() {
        super.onStop()
        entryListener?.remove()
        positionListener?.remove()
        drawerListener?.remove()
        entryListener = null
        positionListener = null
        drawerListener = null
    }
}