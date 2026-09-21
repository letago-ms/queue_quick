package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.widget.Button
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
        
        // Handle window insets for edge-to-edge
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Initialize Firebase
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val welcomeText = findViewById<TextView>(R.id.tvWelcome)
        val queueStatus = findViewById<TextView>(R.id.tvQueueStatus)
        val enterQueueButton = findViewById<Button>(R.id.btnEnterQueue)
        val viewQueueButton = findViewById<Button>(R.id.btnViewQueue)
        val scanQRButton = findViewById<Button>(R.id.btnScanQR)
        val notificationsButton = findViewById<Button>(R.id.btnNotifications)
        val logoutButton = findViewById<Button>(R.id.btnLogout)

        val currentUser = auth.currentUser

        if (currentUser != null) {
            val userId = currentUser.uid

            db.collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        val name = document.getString("name")
                        welcomeText.text = "Welcome, $name!"
                    }
                }
        }

        // enter queue
        enterQueueButton.setOnClickListener {
            val intent = Intent(this, EnterQueueActivity::class.java)
            startActivity(intent)
        }

        // view queue
        viewQueueButton.setOnClickListener {
            val intent = Intent(this, ViewQueueActivity::class.java)
            startActivity(intent)
        }

        // scan QR code
        scanQRButton.setOnClickListener {
            val intent = Intent(this, QRScannerActivity::class.java)
            startActivity(intent)
        }

        // notifications
        notificationsButton.setOnClickListener {
            val intent = Intent(this, NotificationsActivity::class.java)
            startActivity(intent)
        }

        // logout
        logoutButton.setOnClickListener {
            auth.signOut()
            val intent = Intent(this, LoginActivity::class.java)
            startActivity(intent)
            finish()
        }
    }
}
