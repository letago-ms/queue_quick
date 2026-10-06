package com.example.queuequick

import android.app.Activity
import android.content.Intent
import android.view.View
import android.widget.Toast
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout

object StaffDrawerHelper {

    fun setup(activity: Activity, menuButtonId: Int) {
        val drawer = activity.findViewById<DrawerLayout>(R.id.drawerLayout) ?: return

        activity.findViewById<View?>(menuButtonId)?.setOnClickListener {
            drawer.openDrawer(GravityCompat.START)
        }
        activity.findViewById<View?>(R.id.btnCloseDrawer)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
        }
        activity.findViewById<View?>(R.id.btnCloseDrawerStaff)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
        }

        navigate(activity, drawer, R.id.rowStaffDrawerHome, StaffHomeActivity::class.java)
        navigate(activity, drawer, R.id.rowStaffDrawerQueue, StaffQueueActivity::class.java)
        navigate(activity, drawer, R.id.rowStaffDrawerQr, QRPassActivity::class.java)
        navigate(activity, drawer, R.id.rowStaffDrawerAnalytics, StaffAnalyticsActivity::class.java)
        navigate(activity, drawer, R.id.rowStaffDrawerSettings, SettingsActivity::class.java)
        navigate(activity, drawer, R.id.rowDrawerSettings, SettingsActivity::class.java)

        activity.findViewById<View?>(R.id.rowTriageHotline)?.setOnClickListener {
            Toast.makeText(activity, "Calling Triage Hotline (ext. 109)…", Toast.LENGTH_SHORT).show()
        }
        activity.findViewById<View?>(R.id.btnStaffDrawerLogout)?.setOnClickListener {
            StaffAuthHelper.confirmAndLogout(activity)
        }
        activity.findViewById<View?>(R.id.btnDrawerLogout)?.setOnClickListener {
            StaffAuthHelper.confirmAndLogout(activity)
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