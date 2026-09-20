package com.example.queuequick

import android.app.Activity
import android.content.Intent
import android.view.View
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.firebase.auth.FirebaseAuth

object StaffDrawerHelper {

    fun setup(activity: Activity, menuButtonId: Int) {
        val drawer = activity.findViewById<DrawerLayout>(R.id.drawerLayout) ?: return

        activity.findViewById<View?>(menuButtonId)?.setOnClickListener {
            drawer.openDrawer(GravityCompat.START)
        }
        activity.findViewById<View?>(R.id.btnCloseDrawerStaff)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
        }

        navigate(activity, drawer, R.id.rowStaffDrawerHome, StaffHomeActivity::class.java)
        navigate(activity, drawer, R.id.rowStaffDrawerQueue, StaffQueueActivity::class.java)
        navigate(activity, drawer, R.id.rowStaffDrawerQr, QRPassActivity::class.java)
        navigate(activity, drawer, R.id.rowStaffDrawerAnalytics, StaffAnalyticsActivity::class.java)
        navigate(activity, drawer, R.id.rowStaffDrawerNotifications, StaffNotificationsActivity::class.java)
        navigate(activity, drawer, R.id.rowStaffDrawerSettings, StaffSettingsActivity::class.java)

        activity.findViewById<View?>(R.id.btnStaffDrawerLogout)?.setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            val i = Intent(activity, LoginActivity::class.java)
            i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            activity.startActivity(i)
            activity.finish()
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