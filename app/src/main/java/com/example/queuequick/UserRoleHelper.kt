package com.example.queuequick

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

object UserRoleHelper {

    /** Callback with the role string ("Patient" / "Staff") or null on failure. */
    fun fetchRole(onResult: (String?) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            onResult(null)
            return
        }
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                onResult(doc.getString("role"))
            }
            .addOnFailureListener { onResult(null) }
    }

    fun isStaff(onResult: (Boolean) -> Unit) {
        fetchRole { role ->
            onResult(role.equals("Staff", ignoreCase = true))
        }
    }
}