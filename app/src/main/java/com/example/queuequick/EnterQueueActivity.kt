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
                Toast.makeText(this, R.string.queue_unavailable, Toast.LENGTH_LONG).show()
                return@observeQueue
            }
            bindQueueInfo(info)
        }

        waitingCountListener = QueueRepository.observeWaitingCount { count ->
            if (count == null) return@observeWaitingCount
            findViewById<TextView>(R.id.txtPeopleAhead).text =
                resources.getQuantityString(R.plurals.queue_people_ahead, count, count)

            val avgMinutes = currentQueue?.avgServiceMinutes ?: 10L
            val waitMinutes = count * avgMinutes
            findViewById<TextView>(R.id.txtEstWait).text = waitMinutes.toString()
        }

        // Join button
        findViewById<Button>(R.id.btnJoinQueue).setOnClickListener {
            if (joining) return@setOnClickListener
            val user = auth.currentUser
            if (user == null) {
                Toast.makeText(this, R.string.queue_sign_in_required, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            joinQueue(user.uid)
        }
    }

    private fun bindQueueInfo(info: QueueRepository.QueueInfo) {
        findViewById<TextView>(R.id.txtFacilityName).text =
            info.facilityName.ifBlank { getString(R.string.queue_default_facility) }
        findViewById<TextView>(R.id.txtFacilityAddress).text =
            info.address.ifBlank { getString(R.string.queue_default_address) }
        findViewById<TextView>(R.id.txtFacilityHours).text =
            info.hours.ifBlank { getString(R.string.queue_open_hours) }
        findViewById<TextView>(R.id.txtQueueStatus).text =
            if (info.status == "OPEN") getString(R.string.queue_accepting_entries)
            else getString(R.string.queue_status_closed)
        findViewById<TextView>(R.id.txtAvgService).text =
            getString(R.string.queue_average_service_format, info.avgServiceMinutes)

        // Removed: people-ahead + est-wait — those come from waitingCountListener now

        findViewById<Button>(R.id.btnJoinQueue).isEnabled = (info.status == "OPEN")
    }

    private fun joinQueue(patientUid: String) {
        // Check the local record first so a pending offline join cannot be submitted twice.
        val savedTicket = OfflineQueueDbHelper.getInstance(this)
            .getLatestLocalTicket(patientUid, QueueRepository.DEMO_QUEUE_ID)
        if (savedTicket?.status in listOf("PENDING_SYNC", "PENDING_CANCEL", "ACTIVE", "JOIN_SYNCED")) {
            val message = if (savedTicket?.status == "PENDING_CANCEL") {
                R.string.queue_cancel_pending
            } else if (savedTicket?.status == "PENDING_SYNC") {
                R.string.queue_join_pending
            } else {
                R.string.queue_already_joined
            }
            val text = if (savedTicket?.status == "ACTIVE" || savedTicket?.status == "JOIN_SYNCED") {
                getString(message, savedTicket.ticketNumber ?: 0L)
            } else {
                getString(message)
            }
            Toast.makeText(this, text, Toast.LENGTH_LONG).show()
            startActivity(Intent(this, ViewQueueActivity::class.java))
            finish()
            return
        }
        joining = true
        val btn = findViewById<Button>(R.id.btnJoinQueue)
        btn.isEnabled = false
        btn.text = getString(R.string.queue_checking)

        QueueRepository.findActiveEntry(patientUid) { existing ->
            if (existing != null) {
                joining = false
                Toast.makeText(
                    this,
                    getString(R.string.queue_already_joined, existing.ticketNumber),
                    Toast.LENGTH_LONG
                ).show()
                startActivity(Intent(this, ViewQueueActivity::class.java))
                finish()
                return@findActiveEntry
            }

            btn.text = getString(R.string.queue_joining)

            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("users").document(patientUid).get()
                .addOnSuccessListener { doc ->
                    val name = doc.getString("name").orEmpty()
                    val surname = doc.getString("surname").orEmpty()
                    val display = listOf(name, surname).filter { it.isNotEmpty() }
                        .joinToString(" ").ifEmpty { getString(R.string.settings_default_patient_name) }
                    doJoin(patientUid, display)
                }
                .addOnFailureListener {
                    doJoin(patientUid, getString(R.string.settings_default_patient_name))
                }
        }
    }

    private fun doJoin(patientUid: String, displayName: String) {
        QueueRepository.joinQueueWithOfflineSupport(
            context = this,
            patientUid = patientUid,
            patientName = displayName,
            onComplete = { outcome, entry ->
                if (outcome == QueueRepository.JoinOutcome.PENDING_OFFLINE) {
                    Toast.makeText(this, R.string.queue_join_pending, Toast.LENGTH_LONG).show()
                } else {
                    val joinedEntry = checkNotNull(entry)
                    Toast.makeText(
                        this,
                        getString(R.string.queue_join_success, joinedEntry.ticketNumber),
                        Toast.LENGTH_LONG
                    ).show()

                    val serviceIntent = Intent(this, QueueTrackerService::class.java)
                    try {
                        startService(serviceIntent)
                    } catch (e: Exception) {
                        android.util.Log.e("QueueQuick", "Background tracking failed to start", e)
                        Toast.makeText(this, "Background tracking failed to start", Toast.LENGTH_LONG).show()
                    }
                }
                startActivity(Intent(this, ViewQueueActivity::class.java))
                finish()
            },
            onError = { e ->
                joining = false
                val btn = findViewById<Button>(R.id.btnJoinQueue)
                btn.isEnabled = true
                btn.text = getString(R.string.action_join_queue)
                Toast.makeText(
                    this,
                    getString(R.string.queue_join_failed, e.localizedMessage.orEmpty()),
                    Toast.LENGTH_LONG
                ).show()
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