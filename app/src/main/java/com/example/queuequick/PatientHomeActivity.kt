package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class PatientHomeActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_patient_home)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val user = auth.currentUser
        if (user == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        // Drawer + bottom nav
        DrawerHelper.setup(this, menuButtonId = R.id.btnOpenMenu)
        BottomNavHelper.setup(this, currentTab = R.id.nav_home)

        loadWelcomeMessage(user.uid)

        // Top bar avatar → logout
        findViewById<ImageView>(R.id.imgHomeAvatar).setOnClickListener {
            auth.signOut()
            val i = Intent(this, LoginActivity::class.java)
            i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(i)
            finish()
        }

        findViewById<LinearLayout>(R.id.cardEnterQueue).setOnClickListener {
            startActivity(Intent(this, EnterQueueActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.cardViewQueue).setOnClickListener {
            startActivity(Intent(this, ViewQueueActivity::class.java))
        }
    }

    private fun loadWelcomeMessage(uid: String) {
        val welcome = findViewById<TextView>(R.id.txtHomeWelcome)
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val name = doc.getString("name").orEmpty()
                if (name.isNotEmpty()) {
                    welcome.text = "Welcome back, $name"
                }
            }
            .addOnFailureListener { /* offline, keep default */ }
    }
}