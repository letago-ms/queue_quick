package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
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

    private var entryListener: ListenerRegistration? = null
    private var positionListener: ListenerRegistration? = null

    private var myEntry: QueueRepository.Entry? = null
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
        BottomNavHelper.setup(this, currentTab = R.id.nav_bookings)

        // Cancel
        findViewById<LinearLayout>(R.id.btnCancelTicket).setOnClickListener { confirmCancel() }

        // Avatar logout
        findViewById<ImageView>(R.id.imgAvatar).setOnClickListener {
            entryListener?.remove()
            positionListener?.remove()
            entryListener = null
            positionListener = null
            auth.signOut()
            val i = Intent(this, LoginActivity::class.java)
            i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(i)
            finish()
        }

        val uid = auth.currentUser?.uid
        if (uid == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        // Load avg service + dept info
        db.collection("queues").document(QueueRepository.DEMO_QUEUE_ID).get()
            .addOnSuccessListener { doc ->
                avgServiceMinutes = doc.getLong("avgServiceMinutes") ?: 10
                findViewById<TextView>(R.id.txtDepartment).text =
                    doc.getString("departmentName") ?: ""
                findViewById<TextView>(R.id.txtDepartmentLocation).text =
                    doc.getString("location") ?: ""
                // Re-render wait with the new avg
                bindPosition(lastAheadCount)
            }

        // Observe my entry live
        entryListener = QueueRepository.observeMyEntry(uid) { entry ->
            myEntry = entry
            if (entry == null) {
                Toast.makeText(this, "You're not in the queue yet", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, EnterQueueActivity::class.java))
                finish()
                return@observeMyEntry
            }
            bindEntry(entry)

            // Restart position listener tied to the current ticket number
            positionListener?.remove()
            positionListener = QueueRepository.observeWaitingAhead(entry.ticketNumber) { ahead ->
                if (isFinishing || isDestroyed) return@observeWaitingAhead
                bindPosition(ahead ?: 0)
            }
        }
    }

    private fun bindEntry(entry: QueueRepository.Entry) {
        findViewById<TextView>(R.id.txtTicketNumber).text = "Q-${entry.ticketNumber}"
        findViewById<TextView>(R.id.txtPatientName).text = entry.patientName

        val statusView = findViewById<TextView>(R.id.txtTicketStatus)
        when (entry.status) {
            "WAITING" -> {
                statusView.text = "LIVE"
                statusView.setTextColor(getColor(R.color.qq_accent))
            }
            "CALLED", "SERVING" -> {
                statusView.text = "YOU'RE UP!"
                statusView.setTextColor(getColor(R.color.qq_accent))
            }
            "DONE" -> {
                statusView.text = "COMPLETED"
            }
            "CANCELLED" -> {
                Toast.makeText(this, "This ticket was cancelled", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, PatientHomeActivity::class.java))
                finish()
            }
        }
    }

    private fun bindPosition(ahead: Int) {
        lastAheadCount = ahead
        val position = ahead + 1
        findViewById<TextView>(R.id.txtPosition).text = "Position $position"

        val waitMinutes = ahead * avgServiceMinutes
        findViewById<TextView>(R.id.txtEstimatedWait).text =
            if (waitMinutes <= 0) "You're next!"
            else "Est. wait: $waitMinutes mins"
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
        QueueRepository.cancelMyEntry(entry.id) { ok ->
            if (ok) {
                Toast.makeText(this, "Ticket cancelled", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, PatientHomeActivity::class.java))
                finish()
            } else {
                Toast.makeText(this, "Couldn't cancel — try again", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        entryListener?.remove()
        positionListener?.remove()
        entryListener = null
        positionListener = null
    }
}