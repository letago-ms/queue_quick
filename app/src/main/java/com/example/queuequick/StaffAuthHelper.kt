package com.example.queuequick

import android.app.Activity
import android.content.Intent
import android.widget.ImageView
import androidx.appcompat.app.AlertDialog
import com.google.firebase.auth.FirebaseAuth

object StaffAuthHelper {

    /** Attach logout behavior to an avatar ImageView, with a confirmation dialog. */
    fun attachAvatarLogout(activity: Activity, avatarId: Int) {
        activity.findViewById<ImageView?>(avatarId)?.setOnClickListener {
            confirmAndLogout(activity)
        }
    }

    /** Show a confirmation dialog, then sign out and go to Login. */
    fun confirmAndLogout(activity: Activity) {
        AlertDialog.Builder(activity)
            .setTitle("Sign out?")
            .setMessage("You'll need to sign in again to use QueueQuick.")
            .setNegativeButton("Stay", null)
            .setPositiveButton("Sign out") { _, _ -> logout(activity) }
            .show()
    }

    private fun logout(activity: Activity) {
        FirebaseAuth.getInstance().signOut()
        val i = Intent(activity, LoginActivity::class.java)
        i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        activity.startActivity(i)
        activity.finish()
    }
}