package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class StaffHomeActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var entriesListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_staff_home)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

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

        val user = auth.currentUser
        if (user == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        StaffDrawerHelper.setup(this, menuButtonId = R.id.btnOpenMenu)
        StaffBottomNavHelper.setup(this, currentTab = R.id.nav_staff_home)

        loadGreeting(user.uid)

        findViewById<LinearLayout>(R.id.cardManageQueue).setOnClickListener {
            startActivity(Intent(this, StaffQueueActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.cardQrPass).setOnClickListener {
            startActivity(Intent(this, QRPassActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.cardAnalytics).setOnClickListener {
            startActivity(Intent(this, StaffAnalyticsActivity::class.java))
        }

        StaffAuthHelper.attachAvatarLogout(this, R.id.imgStaffAvatar)

        // Live stats
        entriesListener = db.collection("queues")
            .document(QueueRepository.DEMO_QUEUE_ID)
            .collection("entries")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                if (isFinishing || isDestroyed) return@addSnapshotListener

                val waiting = snap.documents.count {
                    it.getString("status") == "WAITING"
                }
                val done = snap.documents.count {
                    it.getString("status") == "DONE"
                }

                findViewById<TextView>(R.id.txtStatInQueue).text = waiting.toString()
                findViewById<TextView>(R.id.txtStatSeenToday).text = done.toString()

                // Avg wait = waiting * avgServiceMinutes
                db.collection("queues").document(QueueRepository.DEMO_QUEUE_ID).get()
                    .addOnSuccessListener { doc ->
                        val avgService = doc.getLong("avgServiceMinutes") ?: 10L
                        val avgWait = waiting * avgService
                        findViewById<TextView>(R.id.txtStatAvgWait).text = "${avgWait}m"

                        val nextTicket = doc.getLong("nextTicketNumber") ?: 1L
                        findViewById<TextView>(R.id.txtStatPeakHour).text = "Q-$nextTicket"
                    }
            }
    }

    private fun loadGreeting(uid: String) {
        val greeting = findViewById<TextView>(R.id.txtStaffGreeting)
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val name = doc.getString("name").orEmpty()
                val surname = doc.getString("surname").orEmpty()
                if (name.isNotEmpty()) {
                    val display = if (surname.isNotEmpty()) "$name $surname" else name
                    greeting.text = "Good morning, $display"
                }
            }
    }

    override fun onStop() {
        super.onStop()
        entriesListener?.remove()
        entriesListener = null
    }
}