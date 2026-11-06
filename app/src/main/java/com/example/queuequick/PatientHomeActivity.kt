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
import com.google.firebase.firestore.ListenerRegistration

class PatientHomeActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var drawerListener: ListenerRegistration? = null

    private val requestNotificationPermission = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            android.widget.Toast.makeText(this, "Enable notifications to know when it's your turn!", android.widget.Toast.LENGTH_LONG).show()
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_patient_home)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()
        // Opening the patient home screen is another opportunity to retry saved ticket actions.
        OfflineQueueSyncScheduler.enqueue(this)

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

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Drawer + bottom nav
        DrawerHelper.setup(this, menuButtonId = R.id.btnOpenMenu)
        BottomNavHelper.setup(this, currentTab = R.id.nav_home)
        drawerListener = DrawerHelper.bindTicketToDrawer(this)

        loadWelcomeMessage(user.uid)

        // Top bar avatar → logout (with confirmation)
        PatientAuthHelper.attachAvatarLogout(this, R.id.imgHomeAvatar)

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
                    welcome.text = getString(R.string.home_welcome_back, name)
                }
            }
            .addOnFailureListener { /* offline, keep default */ }
    }

    override fun onStop() {
        super.onStop()
        drawerListener?.remove()
        drawerListener = null
    }
}