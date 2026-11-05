package com.example.queuequick

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.io.ByteArrayOutputStream

class SettingsActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var loadingPrefs = false
    private var selectedPhotoUri: Uri? = null
    private var selectedPhotoBase64: String? = null

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedPhotoUri = uri
            selectedPhotoBase64 = encodeUriToBase64(uri)
            displayProfilePhoto(uri, selectedPhotoBase64)
        }
    }
  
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

        findViewById<Button>(R.id.btnSaveProfile).setOnClickListener {
            saveUserProfile(uid)
        }

        findViewById<View?>(R.id.btnUpdatePhoto)?.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        findViewById<ImageView?>(R.id.imgProfilePhoto)?.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        findViewById<View?>(R.id.rowChangePassword)?.setOnClickListener {
            val email = auth.currentUser?.email
            if (!email.isNullOrEmpty()) {
                auth.sendPasswordResetEmail(email)
                    .addOnSuccessListener {
                        Toast.makeText(
                            this,
                            getString(R.string.settings_password_reset_sent, email),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(
                            this,
                            getString(R.string.settings_password_reset_failed, e.localizedMessage.orEmpty()),
                            Toast.LENGTH_LONG
                        ).show()
                    }
            } else {
                Toast.makeText(this, R.string.settings_email_missing, Toast.LENGTH_SHORT).show()
            }
        }

        // Log out button
        findViewById<View?>(R.id.btnLogout)?.setOnClickListener {
            PatientAuthHelper.confirmAndLogout(this)
        }
    }

    private fun loadUserProfile(uid: String) {
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                if (isFinishing || isDestroyed || !doc.exists()) return@addOnSuccessListener

                val name = doc.getString("name").orEmpty()
                val surname = doc.getString("surname").orEmpty()
                val email = doc.getString("email").orEmpty()
                val phone = doc.getString("phone").orEmpty()
                val photoUrl = doc.getString("photoUrl").orEmpty()

                val fullName = listOf(name, surname).filter { it.isNotEmpty() }
                    .joinToString(" ").ifEmpty { getString(R.string.settings_default_patient_name) }

                findViewById<TextView>(R.id.txtProfileName).text = fullName
                findViewById<EditText>(R.id.edtLegalName).setText(fullName)
                val emailDisplay = email.ifEmpty { auth.currentUser?.email.orEmpty() }
                findViewById<EditText>(R.id.edtProfileEmail).apply {
                    setText(emailDisplay)
                    isEnabled = false
                    isFocusable = false
                }

                val smsField = findViewById<EditText>(R.id.edtSmsContact)
                if (phone.isNotEmpty()) {
                    smsField.setText(phone)
                } else if (smsField.text.isNullOrBlank()) {
                    smsField.setText("+27 82 459 8812")
                }

                val shortId = uid.takeLast(6).uppercase()
                findViewById<TextView>(R.id.txtHospitalFile).text =
                    getString(R.string.settings_hospital_file_format, shortId)

                if (photoUrl.isNotEmpty()) {
                    selectedPhotoBase64 = photoUrl
                    displayProfilePhoto(null, photoUrl)
                }
            }
            .addOnFailureListener {
                // offline — leave defaults from XML
            }
    }

    private fun saveUserProfile(uid: String) {
        val legalName = findViewById<EditText>(R.id.edtLegalName).text.toString().trim()
        val emailText = findViewById<EditText>(R.id.edtProfileEmail).text.toString().trim()
        val smsText = findViewById<EditText>(R.id.edtSmsContact).text.toString().trim()

        if (legalName.isEmpty()) {
            Toast.makeText(this, R.string.settings_name_required, Toast.LENGTH_SHORT).show()
            return
        }

        val parts = legalName.split("\\s+".toRegex()).filter { it.isNotBlank() }
        val firstName = parts.firstOrNull().orEmpty()
        val lastName = if (parts.size > 1) parts.drop(1).joinToString(" ") else ""

        val saveBtn = findViewById<Button>(R.id.btnSaveProfile)
        saveBtn.isEnabled = false

        val userMap = mutableMapOf<String, Any>(
            "name" to firstName,
            "surname" to lastName,
            "phone" to smsText
        )
        if (emailText.isNotEmpty()) {
            userMap["email"] = emailText
        }

        selectedPhotoBase64?.let {
            userMap["photoUrl"] = it
        }

        db.collection("users").document(uid)
            .set(userMap, SetOptions.merge())
            .addOnSuccessListener {
                if (!isFinishing && !isDestroyed) {
                    saveBtn.isEnabled = true
                    Toast.makeText(this, R.string.settings_profile_updated, Toast.LENGTH_SHORT).show()
                    findViewById<TextView>(R.id.txtProfileName).text = legalName
                }
            }
            .addOnFailureListener { e ->
                if (!isFinishing && !isDestroyed) {
                    saveBtn.isEnabled = true
                    Toast.makeText(
                        this,
                        getString(R.string.settings_profile_update_failed, e.localizedMessage.orEmpty()),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
    }

    private fun displayProfilePhoto(uri: Uri?, base64Str: String?) {
        val imgView = findViewById<ImageView>(R.id.imgProfilePhoto) ?: return
        if (uri != null) {
            imgView.setImageURI(uri)
            imgView.clearColorFilter()
            imgView.setPadding(0, 0, 0, 0)
            imgView.scaleType = ImageView.ScaleType.CENTER_CROP
            imgView.clipToOutline = true
        } else if (!base64Str.isNullOrEmpty()) {
            try {
                val bytes = Base64.decode(base64Str, Base64.DEFAULT)
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bitmap != null) {
                    imgView.setImageBitmap(bitmap)
                    imgView.clearColorFilter()
                    imgView.setPadding(0, 0, 0, 0)
                    imgView.scaleType = ImageView.ScaleType.CENTER_CROP
                    imgView.clipToOutline = true
                }
            } catch (e: Exception) {
                Log.e("SettingsActivity", "Error decoding photo base64", e)
            }
        }
    }

    private fun encodeUriToBase64(uri: Uri): String? {
        return try {
            val inputStream = contentResolver.openInputStream(uri) ?: return null
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            if (originalBitmap == null) return null

            val maxDimension = 600
            val width = originalBitmap.width
            val height = originalBitmap.height
            val scaledBitmap = if (width > maxDimension || height > maxDimension) {
                val scale = maxDimension.toFloat() / Math.max(width, height)
                Bitmap.createScaledBitmap(
                    originalBitmap,
                    (width * scale).toInt(),
                    (height * scale).toInt(),
                    true
                )
            } else {
                originalBitmap
            }

            val outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
            val byteArray = outputStream.toByteArray()
            Base64.encodeToString(byteArray, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e("SettingsActivity", "Error encoding image", e)
            null
        }
    }

    private fun loadFacilityInfo() {
        db.collection("queues").document(QueueRepository.DEMO_QUEUE_ID).get()
            .addOnSuccessListener { doc ->
                if (isFinishing || isDestroyed || !doc.exists()) return@addOnSuccessListener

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
        bindRadio(uid, R.id.radioSepedi, "nso")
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
            listOf(
                R.id.radioEnglish,
                R.id.radioZulu,
                R.id.radioAfrikaans,
                R.id.radioSesotho,
                R.id.radioSepedi
            ).forEach { radioId ->
                findViewById<RadioButton>(radioId)?.isChecked = radioId == viewId
            }
            PreferencesRepository.updateField(uid, "language", code)
            LanguageHelper.setAppLanguage(code)
        }
    }

    private fun loadPreferences(uid: String) {
        loadingPrefs = true
        PreferencesRepository.load(uid) { prefs ->
            if (isFinishing || isDestroyed) return@load

            val langCode = prefs.language.ifEmpty { "en" }
            if (langCode != LanguageHelper.getAppLanguage()) {
                LanguageHelper.setAppLanguage(langCode)
            }

            findViewById<SwitchMaterial>(R.id.switchBiometric)?.isChecked = prefs.biometric
            findViewById<SwitchMaterial>(R.id.switchOtp)?.isChecked = prefs.otp
            findViewById<SwitchMaterial>(R.id.switchCallUpAlerts)?.isChecked = prefs.callUpAlerts
            findViewById<SwitchMaterial>(R.id.switchWaitTracking)?.isChecked = prefs.waitTracking
            findViewById<SwitchMaterial>(R.id.switchSmsBackup)?.isChecked = prefs.smsBackup
            findViewById<SwitchMaterial>(R.id.switchHaptics)?.isChecked = prefs.haptics

            listOf(
                R.id.radioEnglish,
                R.id.radioZulu,
                R.id.radioAfrikaans,
                R.id.radioSesotho,
                R.id.radioSepedi
            ).forEach { findViewById<RadioButton>(it)?.isChecked = false }

            val radioId = when (langCode) {
                "zu" -> R.id.radioZulu
                "af" -> R.id.radioAfrikaans
                "st" -> R.id.radioSesotho
                "nso" -> R.id.radioSepedi
                else -> R.id.radioEnglish
            }
            findViewById<RadioButton>(radioId)?.isChecked = true

            loadingPrefs = false
        }
    }
}