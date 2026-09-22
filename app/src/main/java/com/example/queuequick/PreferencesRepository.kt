package com.example.queuequick

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/**
 * Persists user preferences under users/{uid}/preferences/{userId}.
 *
 * We use a single document per user (`preferences/default`) so reads/writes are cheap.
 */
object PreferencesRepository {

    private const val DOC_PATH = "preferences"
    private const val DOC_ID = "default"

    data class Prefs(
        val biometric: Boolean = false,
        val otp: Boolean = true,
        val callUpAlerts: Boolean = true,
        val waitTracking: Boolean = true,
        val smsBackup: Boolean = true,
        val haptics: Boolean = true,
        val language: String = "en"
    )

    private fun fs() = FirebaseFirestore.getInstance()

    private fun doc(uid: String) = fs()
        .collection("users").document(uid)
        .collection(DOC_PATH).document(DOC_ID)

    /** Load preferences once. */
    fun load(uid: String, onResult: (Prefs) -> Unit) {
        doc(uid).get()
            .addOnSuccessListener { snap ->
                if (snap.exists()) {
                    val p = snap.toObject(Prefs::class.java) ?: Prefs()
                    onResult(p)
                } else {
                    onResult(Prefs())  // defaults
                }
            }
            .addOnFailureListener {
                onResult(Prefs())
            }
    }

    /** Save (merge) a single field. */
    fun updateField(uid: String, key: String, value: Any) {
        doc(uid).set(mapOf(key to value), SetOptions.merge())
    }

    /** Save (merge) several fields at once. */
    fun updateFields(uid: String, fields: Map<String, Any>) {
        doc(uid).set(fields, SetOptions.merge())
    }
}