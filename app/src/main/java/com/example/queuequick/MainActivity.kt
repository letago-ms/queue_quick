package com.example.queuequick

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // No content view needed — MainActivity is a router.
        // The splash activity is the launcher; MainActivity is used as a fallback
        // or can be removed from the manifest if unused.

        routeNext()
    }

    private fun routeNext() {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        FirebaseFirestore.getInstance().collection("users").document(user.uid).get()
            .addOnSuccessListener { doc ->
                val role = doc.getString("role") ?: "Patient"
                val target = if (role.equals("Staff", ignoreCase = true))
                    StaffHomeActivity::class.java
                else
                    PatientHomeActivity::class.java
                startActivity(Intent(this, target))
                finish()
            }
            .addOnFailureListener {
                // Couldn't load profile — safest is to log out and go to Login
                FirebaseAuth.getInstance().signOut()
                startActivity(Intent(this, LoginActivity::class.java))
                finish()
            }
    }
}