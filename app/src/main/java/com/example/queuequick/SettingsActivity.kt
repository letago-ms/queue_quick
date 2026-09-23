package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class SettingsActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var loadingPrefs = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_settings)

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
        BottomNavHelper.setup(this, currentTab = 0)

        val uid = auth.currentUser?.uid
        if (uid == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        // Load real user data
        loadUserProfile(uid)

        // Load facility info from the demo queue
        loadFacilityInfo()

        // Preferences
        wireToggles(uid)
        loadPreferences(uid)

        // Save profile → placeholder
        findViewById<Button>(R.id.btnSaveProfile).setOnClickListener {
            Toast.makeText(this, "Saving profile — coming soon", Toast.LENGTH_SHORT).show()
        }

        // Update photo → placeholder
        findViewById<View?>(R.id.btnUpdatePhoto)?.setOnClickListener {
            Toast.makeText(this, "Photo upload — coming soon", Toast.LENGTH_SHORT).show()
        }

        // Change password → placeholder
        findViewById<View?>(R.id.rowChangePassword)?.setOnClickListener {
            Toast.makeText(this, "Change password — coming soon", Toast.LENGTH_SHORT).show()
        }

        // Log out button
        findViewById<View?>(R.id.btnLogout)?.setOnClickListener {
            PatientAuthHelper.confirmAndLogout(this)
        }
    }

    //
    // Profile
    //

    private fun loadUserProfile(uid: String) {
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                if (isFinishing || isDestroyed) return@addOnSuccessListener
                if (!doc.exists()) return@addOnSuccessListener

                val name = doc.getString("name").orEmpty()
                val surname = doc.getString("surname").orEmpty()
                val email = doc.getString("email").orEmpty()
                val fullName = listOf(name, surname).filter { it.isNotEmpty() }
                    .joinToString(" ").ifEmpty { "Patient" }

                findViewById<TextView>(R.id.txtProfileName).text = fullName
                findViewById<EditText>(R.id.edtLegalName).setText(fullName)
                findViewById<EditText>(R.id.edtProfileEmail).setText(email)

                // SMS contact placeholder — uses email prefix or generic, until we
                // add a `phone` field to the schema
                val smsField = findViewById<EditText>(R.id.edtSmsContact)
                if (smsField.text.isNullOrBlank()) {
                    smsField.setText("+27")
                }

                // Hospital file number — placeholder derived from uid
                val shortId = uid.takeLast(6).uppercase()
                findViewById<TextView>(R.id.txtHospitalFile).text =
                    "Hospital File: #SJ-$shortId"
            }
            .addOnFailureListener {
                // offline — leave defaults from XML
            }
    }

    private fun loadFacilityInfo() {
        db.collection("queues").document(QueueRepository.DEMO_QUEUE_ID).get()
            .addOnSuccessListener { doc ->
                if (isFinishing || isDestroyed) return@addOnSuccessListener
                if (!doc.exists()) return@addOnSuccessListener

                val facility = doc.getString("facilityName").orEmpty()
                val location = doc.getString("location").orEmpty()
                val dept = doc.getString("departmentName").orEmpty()

                if (facility.isNotEmpty()) {
                    findViewById<TextView>(R.id.txtLinkedFacility).text = facility
                    findViewById<TextView>(R.id.txtFacilityChip).text = facility
                }
                val detail = listOf(dept, location).filter { it.isNotEmpty() }
                    .joinToString(" • ")
                if (detail.isNotEmpty()) {
                    findViewById<TextView>(R.id.txtLinkedFacilityAddress).text = detail
                }
            }
            .addOnFailureListener {
                // keep hardcoded defaults
            }
    }

    //
    // Preferences
    //

    private fun wireToggles(uid: String) {
        bindSwitch(uid, R.id.switchBiometric, "biometric")
        bindSwitch(uid, R.id.switchOtp, "otp")
        bindSwitch(uid, R.id.switchCallUpAlerts, "callUpAlerts")
        bindSwitch(uid, R.id.switchWaitTracking, "waitTracking")
        bindSwitch(uid, R.id.switchSmsBackup, "smsBackup")
        bindSwitch(uid, R.id.switchHaptics, "haptics")

        bindRadio(uid, R.id.radioEnglish, "en")
        bindRadio(uid, R.id.radioZulu, "zu")
        bindRadio(uid, R.id.radioAfrikaans, "af")
        bindRadio(uid, R.id.radioSesotho, "st")
    }

    private fun bindSwitch(uid: String, viewId: Int, key: String) {
        findViewById<SwitchMaterial>(viewId)?.setOnCheckedChangeListener { _, isChecked ->
            if (loadingPrefs) return@setOnCheckedChangeListener
            PreferencesRepository.updateField(uid, key, isChecked)
        }
    }

    private fun bindRadio(uid: String, viewId: Int, code: String) {
        findViewById<RadioButton>(viewId)?.setOnClickListener {
            if (loadingPrefs) return@setOnClickListener
            PreferencesRepository.updateField(uid, "language", code)
        }
    }

    private fun loadPreferences(uid: String) {
        loadingPrefs = true
        PreferencesRepository.load(uid) { prefs ->
            if (isFinishing || isDestroyed) return@load

            findViewById<SwitchMaterial>(R.id.switchBiometric)?.isChecked = prefs.biometric
            findViewById<SwitchMaterial>(R.id.switchOtp)?.isChecked = prefs.otp
            findViewById<SwitchMaterial>(R.id.switchCallUpAlerts)?.isChecked = prefs.callUpAlerts
            findViewById<SwitchMaterial>(R.id.switchWaitTracking)?.isChecked = prefs.waitTracking
            findViewById<SwitchMaterial>(R.id.switchSmsBackup)?.isChecked = prefs.smsBackup
            findViewById<SwitchMaterial>(R.id.switchHaptics)?.isChecked = prefs.haptics

            val radioId = when (prefs.language) {
                "zu" -> R.id.radioZulu
                "af" -> R.id.radioAfrikaans
                "st" -> R.id.radioSesotho
                else -> R.id.radioEnglish
            }
            findViewById<RadioButton>(radioId)?.isChecked = true

            loadingPrefs = false
        }
    }
}