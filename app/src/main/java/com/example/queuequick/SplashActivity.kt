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
        FirebaseFirestore.getInstance().collection("users").document(user.uid).get()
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