package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration

class EnterQueueActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private var queueListener: ListenerRegistration? = null
    private var currentQueue: QueueRepository.QueueInfo? = null
    private var joining = false

    private var waitingCountListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_enter_queue)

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

        DrawerHelper.setup(this, menuButtonId = R.id.btnOpenMenu)
        BottomNavHelper.setup(this, currentTab = R.id.nav_bookings)

        // Avatar → logout
        findViewById<ImageView>(R.id.imgPatientAvatar).setOnClickListener {
            auth.signOut()
            val i = Intent(this, LoginActivity::class.java)
            i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(i)
            finish()
        }

        // Observe queue for live info
        queueListener = QueueRepository.observeQueue { info ->
            currentQueue = info
            if (info == null) {
                Toast.makeText(this, "Queue unavailable", Toast.LENGTH_LONG).show()
                return@observeQueue
            }
            bindQueueInfo(info)
        }

        waitingCountListener = QueueRepository.observeWaitingCount { count ->
            if (count == null) return@observeWaitingCount
            findViewById<TextView>(R.id.txtPeopleAhead).text = "$count people ahead"

            val avgMinutes = currentQueue?.avgServiceMinutes ?: 10L
            val waitMinutes = count * avgMinutes
            findViewById<TextView>(R.id.txtEstWait).text = waitMinutes.toString()
        }

        // Join button
        findViewById<Button>(R.id.btnJoinQueue).setOnClickListener {
            if (joining) return@setOnClickListener
            val user = auth.currentUser
            if (user == null) {
                Toast.makeText(this, "Please sign in first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            joinQueue(user.uid)
        }
    }

    private fun bindQueueInfo(info: QueueRepository.QueueInfo) {
        findViewById<TextView>(R.id.txtFacilityName).text = info.facilityName
        findViewById<TextView>(R.id.txtFacilityAddress).text = info.address
        findViewById<TextView>(R.id.txtFacilityHours).text = info.hours
        findViewById<TextView>(R.id.txtQueueStatus).text =
            if (info.status == "OPEN") "ACCEPTING ENTRIES" else info.status
        findViewById<TextView>(R.id.txtAvgService).text = "${info.avgServiceMinutes} min"

        // Removed: people-ahead + est-wait — those come from waitingCountListener now

        findViewById<Button>(R.id.btnJoinQueue).isEnabled = (info.status == "OPEN")
    }

    private fun joinQueue(patientUid: String) {
        joining = true
        val btn = findViewById<Button>(R.id.btnJoinQueue)
        btn.isEnabled = false
        btn.text = "Checking…"

        val localTicket = OfflineQueueDbHelper.getInstance(this)
            .getLatestLocalTicket(patientUid, QueueRepository.DEMO_QUEUE_ID)
        if (localTicket != null &&
            (localTicket.status == "PENDING_SYNC" ||
                localTicket.status == "PENDING_CANCEL" ||
                !NetworkUtils.isNetworkAvailable(this))
        ) {
            joining = false
            val message = if (localTicket.status == "ACTIVE") {
                "You're already in the queue (Q-${localTicket.ticketNumber})."
            } else {
                "Your join request is waiting to sync."
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            startActivity(Intent(this, ViewQueueActivity::class.java))
            finish()
            return
        }

        QueueRepository.findActiveEntry(patientUid) { existing ->
            if (existing != null) {
                joining = false
                Toast.makeText(
                    this,
                    "You're already in the queue (Q-${existing.ticketNumber})",
                    Toast.LENGTH_LONG
                ).show()
                startActivity(Intent(this, ViewQueueActivity::class.java))
                finish()
                return@findActiveEntry
            }

            btn.text = "Joining…"

            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("users").document(patientUid).get()
                .addOnSuccessListener { doc ->
                    val name = doc.getString("name").orEmpty()
                    val surname = doc.getString("surname").orEmpty()
                    val display = listOf(name, surname).filter { it.isNotEmpty() }
                        .joinToString(" ").ifEmpty { "Patient" }
                    doJoin(patientUid, display)
                }
                .addOnFailureListener {
                    doJoin(patientUid, "Patient")
                }
        }
    }

    override fun onResume() {
        super.onResume()
        OfflineSyncManager.syncPendingActions(this)
    }

    private fun doJoin(patientUid: String, displayName: String) {
        QueueRepository.joinQueueWithOfflineSupport(
            context = this,
            patientUid = patientUid,
            patientName = displayName,
            onComplete = { outcome, entry ->
                joining = false
                val message = if (outcome == QueueRepository.JoinOutcome.SYNCED) {
                    "You're in! Ticket Q-${entry?.ticketNumber}"
                } else {
                    "Join request saved offline. It will sync when you're reconnected."
                }
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                startActivity(Intent(this, ViewQueueActivity::class.java))
                finish()
            },
            onError = { e ->
                joining = false
                val btn = findViewById<Button>(R.id.btnJoinQueue)
                btn.isEnabled = true
                btn.text = "Join Queue"
                Toast.makeText(this, "Could not join: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        )
    }

    override fun onStop() {
        super.onStop()
        queueListener?.remove()
        waitingCountListener?.remove()
        queueListener = null
        waitingCountListener = null
    }
}