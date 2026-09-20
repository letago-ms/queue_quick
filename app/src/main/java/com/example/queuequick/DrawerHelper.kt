package com.example.queuequick

import android.app.Activity
import android.content.Intent
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Wires up a DrawerLayout + nav_drawer_content.xml panel.
 *
 * Usage in any activity whose layout includes:
 *   <androidx.drawerlayout.widget.DrawerLayout android:id="@+id/drawerLayout">
 *       <...your content...>
 *       <include layout="@layout/nav_drawer_content" .../>
 *   </androidx.drawerlayout.widget.DrawerLayout>
 *
 * Then in onCreate (after setContentView):
 *   DrawerHelper.setup(this, menuButtonId = R.id.btnOpenMenu)
 */
object DrawerHelper {

    fun setup(activity: Activity, menuButtonId: Int) {
        val drawer = activity.findViewById<DrawerLayout>(R.id.drawerLayout)
            ?: return  // no drawer in this layout — silently skip

        // Open/close buttons
        activity.findViewById<View?>(menuButtonId)?.setOnClickListener {
            drawer.openDrawer(GravityCompat.START)
        }
        activity.findViewById<View?>(R.id.btnCloseDrawer)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
        }

        // Load the signed-in user's name into the drawer header (if you add one later)
        loadDrawerHeader(activity)

        // --- Menu rows ---
        // --- Menu rows ---
        navigate(activity, drawer, R.id.rowDrawerHome, PatientHomeActivity::class.java)
        navigate(activity, drawer, R.id.rowDrawerActiveTicket, ViewQueueActivity::class.java)
        navigate(activity, drawer, R.id.rowDrawerBookings, ViewQueueActivity::class.java)
        navigate(activity, drawer, R.id.rowDrawerNotifications, NotificationsActivity::class.java)
        navigate(activity, drawer, R.id.rowDrawerSettings, SettingsActivity::class.java)

        activity.findViewById<View?>(R.id.btnCallNurse)?.setOnClickListener {
            Toast.makeText(activity, "Calling nurse…", Toast.LENGTH_SHORT).show()
        }

        activity.findViewById<SwitchMaterial?>(R.id.switchDrawerAlerts)?.setOnCheckedChangeListener { _, _ ->
            // TODO: persist preference
        }

        // --- Logout ---
        activity.findViewById<View?>(R.id.btnDrawerLogout)?.setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            val intent = Intent(activity, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            activity.startActivity(intent)
            activity.finish()
        }
    }

    /** Populates the drawer's ticket code / name fields from Firestore. Optional. */
    private fun loadDrawerHeader(activity: Activity) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                // If you add a header TextView with id tvDrawerName later, update it here.
                // For now, nothing to update — the drawer header currently shows "St. Jude OPD".
            }
    }

    private fun navigate(
        activity: Activity,
        drawer: DrawerLayout,
        rowId: Int,
        target: Class<out Activity>
    ) {
        activity.findViewById<View?>(rowId)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
            if (activity::class.java != target) {
                activity.startActivity(Intent(activity, target))
            }
        }
    }
}