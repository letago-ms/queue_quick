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

class StaffHomeActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_staff_home)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // Insets: top/left/right on main, bottom on the nav bar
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

        // Greet by name
        loadGreeting(user.uid)

        // Action cards
        findViewById<LinearLayout>(R.id.cardManageQueue).setOnClickListener {
            startActivity(Intent(this, StaffQueueActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.cardQrPass).setOnClickListener {
            startActivity(Intent(this, QRPassActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.cardAnalytics).setOnClickListener {
            startActivity(Intent(this, StaffAnalyticsActivity::class.java))
        }

        // Avatar → logout
        findViewById<ImageView>(R.id.imgStaffAvatar).setOnClickListener {
            auth.signOut()
            val i = Intent(this, LoginActivity::class.java)
            i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(i)
            finish()
        }
    }

    private fun loadGreeting(uid: String) {
        val greeting = findViewById<TextView>(R.id.txtStaffGreeting)
        val subtitle = findViewById<TextView>(R.id.txtStaffSubtitle)
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val name = doc.getString("name").orEmpty()
                val surname = doc.getString("surname").orEmpty()
                if (name.isNotEmpty()) {
                    val display = if (surname.isNotEmpty()) "$name $surname" else name
                    greeting.text = "Good morning, $display"
                }
                // else: leave default from XML
            }
            .addOnFailureListener { /* offline — keep default */ }
    }
}