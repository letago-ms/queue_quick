package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class SplashActivity : AppCompatActivity() {

    private val SPLASH_DELAY_MS = 1200L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        Handler(Looper.getMainLooper()).postDelayed({
            routeNext()
        }, SPLASH_DELAY_MS)
    }

    private fun routeNext() {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            goTo(LoginActivity::class.java)
            return
        }

        // Check if biometric is enabled before auto-routing
        FirebaseFirestore.getInstance().collection("users").document(user.uid)
            .collection("preferences").document("default").get()
            .addOnSuccessListener { doc ->
                val biometricEnabled = doc.getBoolean("biometric") ?: false

                if (biometricEnabled && BiometricHelper.canAuthenticate(this)) {
                    // Show fingerprint/face prompt
                    BiometricHelper.showPrompt(
                        activity = this,
                        onSuccess = {
                            // Auth passed, continue routing
                            routeBasedOnRole(user.uid)
                        },
                        onError = { error ->
                            // Fires if they tap "Use password" or cancel
                            android.util.Log.d("Biometric", "Auth failed/cancelled: $error")
                            FirebaseAuth.getInstance().signOut()
                            goTo(LoginActivity::class.java)
                        }
                    )
                } else {
                    // No biometric, just route normally
                    routeBasedOnRole(user.uid)
                }
            }
            .addOnFailureListener {
                routeBasedOnRole(user.uid) // Offline? Just route normally.
            }
    }

    private fun routeBasedOnRole(uid: String) {
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val role = doc.getString("role") ?: "Patient"
                val target = if (role.equals("Staff", ignoreCase = true))
                    StaffHomeActivity::class.java
                else
                    PatientHomeActivity::class.java
                goTo(target)
            }
            .addOnFailureListener {
                FirebaseAuth.getInstance().signOut()
                goTo(LoginActivity::class.java)
            }
    }

    private fun goTo(target: Class<out AppCompatActivity>) {
        startActivity(Intent(this, target))
        finish()
    }
}