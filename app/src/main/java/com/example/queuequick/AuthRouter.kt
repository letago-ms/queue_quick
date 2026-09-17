package com.example.queuequick

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

object AuthRouter {
    fun goToHomeOrLogin(activity: Activity) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            activity.startActivity(Intent(activity, LoginActivity::class.java))
            activity.finish()
            return
        }
        FirebaseFirestore.getInstance().collection("users").document(user.uid).get()
            .addOnSuccessListener { doc ->
                val role = doc.getString("role") ?: "Patient"
                val target = if (role.equals("Staff", ignoreCase = true))
                    StaffHomeActivity::class.java else PatientHomeActivity::class.java
                activity.startActivity(Intent(activity, target))
                activity.finish()
            }
            .addOnFailureListener {
                Toast.makeText(activity, "Failed to load profile", Toast.LENGTH_SHORT).show()
                FirebaseAuth.getInstance().signOut()
                activity.startActivity(Intent(activity, LoginActivity::class.java))
                activity.finish()
            }
    }
}