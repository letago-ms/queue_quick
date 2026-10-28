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
    private var localPendingTicket: OfflineQueueDbHelper.LocalTicket? = null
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

        localPendingTicket = OfflineQueueDbHelper.getInstance(this)
            .getLatestLocalTicket(uid, QueueRepository.DEMO_QUEUE_ID)
        localPendingTicket?.let { ticket ->
            myEntry = QueueRepository.Entry(
                id = ticket.ticketId,
                patientUid = ticket.patientUid,
                patientName = ticket.patientName,
                ticketNumber = ticket.ticketNumber ?: 0L,
                status = if (ticket.status == "ACTIVE") "WAITING" else ticket.status,
                joinedAt = ticket.timestamp,
                priority = ticket.priority
            )
            bindEntry(myEntry!!)
        }

        // Load avg service + dept info
        db.collection("queues").document(QueueRepository.DEMO_QUEUE_ID).get()
            .addOnSuccessListener { doc ->
                avgServiceMinutes = doc.getLong("avgServiceMinutes") ?: 10
                findViewById<TextView>(R.id.txtDepartment).text =
                    doc.getString("departmentName") ?: ""
                findViewById<TextView>(R.id.txtDepartmentLocation).text =
                    doc.getString("location") ?: ""
                bindPosition(lastAheadCount)
            }

        // Observe my entry live
        entryListener = QueueRepository.observeMyEntry(uid) { entry ->
            if (isFinishing || isDestroyed) return@observeMyEntry
            if (localPendingTicket?.status in listOf(
                    "PENDING_SYNC",
                    "PENDING_CANCEL",
                    "JOIN_SYNCED",
                    "CANCEL_SYNCED"
                )
            ) {
                return@observeMyEntry
            }
            if (entry == null) {
                if (localPendingTicket?.status == "CANCEL_SYNCED") return@observeMyEntry
                if (localPendingTicket?.status in listOf("PENDING_SYNC", "PENDING_CANCEL")) {
                    return@observeMyEntry
                }
                Toast.makeText(this, "You're not in the queue yet", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, EnterQueueActivity::class.java))
                finish()
                return@observeMyEntry
            }
            myEntry = entry
            bindEntry(entry)

            positionListener?.remove()
            positionListener = QueueRepository.observeWaitingAhead(entry.ticketNumber) { ahead ->
                if (isFinishing || isDestroyed) return@observeWaitingAhead
                bindPosition(ahead ?: 0)
            }
        }
    }

    private fun bindEntry(entry: QueueRepository.Entry) {
        findViewById<TextView>(R.id.txtTicketNumber).text =
            if (entry.status == "PENDING_SYNC") "Pending" else "Q-${entry.ticketNumber}"
        findViewById<TextView>(R.id.txtPatientName).text = entry.patientName

        val syncMessage = findViewById<TextView>(R.id.txtOfflineSyncMessage)
        val cancelButton = findViewById<LinearLayout>(R.id.btnCancelTicket)
        syncMessage.visibility = View.GONE
        cancelButton.isEnabled = entry.status !in listOf("PENDING_CANCEL", "CANCEL_SYNCED")
        val statusView = findViewById<TextView>(R.id.txtTicketStatus)
        when (entry.status) {
            "PENDING_SYNC" -> {
                statusView.text = "JOIN PENDING"
                statusView.setTextColor(getColor(R.color.qq_danger))
                syncMessage.text = "OFFLINE: Join saved on this device. It will sync and join the queue when you're back online."
                syncMessage.visibility = View.VISIBLE
            }
            "JOIN_SYNCED" -> {
                statusView.text = "JOIN SYNCED"
                statusView.setTextColor(getColor(R.color.qq_accent))
                syncMessage.text = "Successfully synced. You are now in the queue."
                syncMessage.visibility = View.VISIBLE
            }
            "PENDING_CANCEL" -> {
                statusView.text = "CANCELLATION PENDING"
                statusView.setTextColor(getColor(R.color.qq_danger))
                syncMessage.text = "OFFLINE: Cancellation saved on this device. It will sync when you're back online."
                syncMessage.visibility = View.VISIBLE
            }
            "CANCEL_SYNCED" -> {
                statusView.text = "CANCEL SYNCED"
                statusView.setTextColor(getColor(R.color.qq_accent))
                syncMessage.text = "Successfully synced. Your cancellation is complete."
                syncMessage.visibility = View.VISIBLE
            }
            "WAITING" -> {
                statusView.text = "LIVE"
                statusView.setTextColor(getColor(R.color.qq_accent))
            }
            "CALLED", "SERVING" -> {
                statusView.text = "YOU'RE UP!"
                statusView.setTextColor(getColor(R.color.qq_accent))
            }
            "DONE" -> statusView.text = "COMPLETED"
            "CANCELLED" -> {
                Toast.makeText(this, "This ticket was cancelled", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, PatientHomeActivity::class.java))
                finish()
            }
        }
    }

    private fun bindPosition(ahead: Int) {
        lastAheadCount = ahead
        findViewById<TextView>(R.id.txtPosition).text = "Position ${ahead + 1}"

        val waitMinutes = ahead * avgServiceMinutes
        findViewById<TextView>(R.id.txtEstimatedWait).text =
            if (waitMinutes <= 0) "You're next!"
            else "Est. wait: ${FormattingHelper.formatMinutes(waitMinutes)}"
    }

    private fun confirmCancel() {
        AlertDialog.Builder(this)
            .setTitle("Cancel ticket?")
            .setMessage("You'll lose your spot in the queue.")
            .setNegativeButton("Keep waiting", null)
            .setPositiveButton("Cancel ticket") { _, _ -> doCancel() }
            .show()
    }

    private fun doCancel() {
        val entry = myEntry
        if (entry == null) {
            Toast.makeText(this, "No ticket to cancel", Toast.LENGTH_SHORT).show()
            return
        }
        val queueId = localPendingTicket?.queueId ?: QueueRepository.DEMO_QUEUE_ID
        if (OfflineQueueDbHelper.getInstance(this).getLocalTicket(entry.id) == null) {
            OfflineQueueDbHelper.getInstance(this).updateLocalTicket(
                OfflineQueueDbHelper.LocalTicket(
                    ticketId = entry.id,
                    queueId = queueId,
                    status = "ACTIVE",
                    timestamp = entry.joinedAt,
                    patientUid = entry.patientUid,
                    patientName = entry.patientName,
                    priority = entry.priority,
                    ticketNumber = entry.ticketNumber
                )
            )
        }
        QueueRepository.cancelQueue(
            context = this,
            ticketId = entry.id,
            queueId = queueId,
            onComplete = { outcome ->
                if (isFinishing || isDestroyed) return@cancelQueue
                when (outcome) {
                    QueueRepository.CancelOutcome.PENDING_OFFLINE -> {
                        localPendingTicket = OfflineQueueDbHelper.getInstance(this)
                            .getLocalTicket(entry.id)
                        myEntry = entry.copy(status = "PENDING_CANCEL")
                        bindEntry(myEntry!!)
                        Toast.makeText(
                            this,
                            "Offline: cancellation saved on this device. It will sync when you're back online.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    QueueRepository.CancelOutcome.EXPIRED -> {
                        Toast.makeText(this, "This ticket has already been served.", Toast.LENGTH_LONG).show()
                        startActivity(Intent(this, PatientHomeActivity::class.java))
                        finish()
                    }
                    QueueRepository.CancelOutcome.CANCELLED -> {
                        Toast.makeText(this, "Ticket cancelled.", Toast.LENGTH_SHORT).show()
                        startActivity(Intent(this, PatientHomeActivity::class.java))
                        finish()
                    }
                }
            },
            onError = {
                if (isFinishing || isDestroyed) return@cancelQueue
                if (!NetworkUtils.isNetworkAvailable(this)) {
                    localPendingTicket = OfflineQueueDbHelper.getInstance(this)
                        .getLocalTicket(entry.id)
                    if (localPendingTicket?.status == "PENDING_CANCEL") {
                        myEntry = entry.copy(status = "PENDING_CANCEL")
                        bindEntry(myEntry!!)
                    } else {
                        Toast.makeText(
                            this,
                            "OFFLINE: Cancellation was not saved. Please try again.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    Toast.makeText(this, "Couldn't cancel — try again", Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    override fun onResume() {
        super.onResume()
        OfflineSyncManager.syncOfflineActions(this) { ticket ->
            if (isFinishing || isDestroyed) return@syncOfflineActions
            localPendingTicket = ticket
            myEntry = QueueRepository.Entry(
                id = ticket.ticketId,
                patientUid = ticket.patientUid,
                patientName = ticket.patientName,
                ticketNumber = ticket.ticketNumber ?: 0L,
                status = ticket.status,
                joinedAt = ticket.timestamp,
                priority = ticket.priority
            )
            bindEntry(myEntry!!)
            val message = if (ticket.status == "JOIN_SYNCED") {
                "Join successfully synced. You are now in the queue."
            } else {
                "Cancellation successfully synced."
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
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