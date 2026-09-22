package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RadioButton
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.firebase.auth.FirebaseAuth

class SettingsActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private var loadingPrefs = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_settings)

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
        BottomNavHelper.setup(this, currentTab = 0)

        val uid = auth.currentUser?.uid
        if (uid == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        wireToggles(uid)
        loadPreferences(uid)
    }

    private fun wireToggles(uid: String) {
        // Switches
        bindSwitch(uid, R.id.switchBiometric, "biometric")
        bindSwitch(uid, R.id.switchOtp, "otp")
        bindSwitch(uid, R.id.switchCallUpAlerts, "callUpAlerts")
        bindSwitch(uid, R.id.switchWaitTracking, "waitTracking")
        bindSwitch(uid, R.id.switchSmsBackup, "smsBackup")
        bindSwitch(uid, R.id.switchHaptics, "haptics")

        // Language — bind each RadioButton individually (RadioGroup with nested
        // LinearLayouts doesn't reliably fire setOnCheckedChangeListener).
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

            // Restore the language radio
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