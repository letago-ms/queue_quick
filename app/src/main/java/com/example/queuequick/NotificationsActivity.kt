package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration

class NotificationsActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var adapter: NotificationAdapter
    private var listener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_notifications)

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

        DrawerHelper.setup(this, menuButtonId = R.id.btnOpenMenu)
        BottomNavHelper.setup(this, currentTab = R.id.nav_records)

        // Build adapter
        adapter = NotificationAdapter(
            onReceiptClick = { notif ->
                Toast.makeText(
                    this,
                    getString(R.string.notification_receipt_unavailable, notif.ticketNumber),
                    Toast.LENGTH_SHORT
                ).show()
            }
        )

        // Attach adapter to RecyclerView
        findViewById<RecyclerView>(R.id.recyclerNotifications).apply {
            layoutManager = LinearLayoutManager(this@NotificationsActivity)
            adapter = this@NotificationsActivity.adapter
        }

        // Mark all read
        findViewById<ImageView>(R.id.btnMarkAllRead).setOnClickListener {
            val uid = auth.currentUser?.uid ?: return@setOnClickListener
            NotificationRepository.markAllAsRead(uid)
        }

        val uid = auth.currentUser?.uid
        if (uid == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        listener = NotificationRepository.observeMyNotifications(uid) { list ->
            if (isFinishing || isDestroyed) return@observeMyNotifications
            adapter.submit(list)

            val emptyState = findViewById<TextView>(R.id.txtNotificationsEmpty)
            val recycler = findViewById<RecyclerView>(R.id.recyclerNotifications)
            if (list.isEmpty()) {
                emptyState.visibility = View.VISIBLE
                recycler.visibility = View.GONE
            } else {
                emptyState.visibility = View.GONE
                recycler.visibility = View.VISIBLE
            }
        }
    }

    override fun onStop() {
        super.onStop()
        listener?.remove()
        listener = null
    }
}