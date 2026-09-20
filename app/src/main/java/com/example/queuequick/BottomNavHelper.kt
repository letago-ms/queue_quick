package com.example.queuequick

import android.app.Activity
import android.content.Intent
import com.google.android.material.bottomnavigation.BottomNavigationView

object BottomNavHelper {

    fun setup(activity: Activity, currentTab: Int = 0) {
        val nav = activity.findViewById<BottomNavigationView>(R.id.bottomNav) ?: return

        // Inflate the patient menu (shared include has no hardcoded menu now)
        nav.menu.clear()
        nav.inflateMenu(R.menu.menu_bottom_nav)

        if (currentTab != 0) {
            nav.menu.findItem(currentTab)?.isChecked = true
        }

        nav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    if (activity !is PatientHomeActivity) {
                        activity.startActivity(Intent(activity, PatientHomeActivity::class.java))
                        activity.finish()
                    }
                    true
                }
                R.id.nav_bookings -> {
                    if (activity !is ViewQueueActivity) {
                        activity.startActivity(Intent(activity, ViewQueueActivity::class.java))
                    }
                    true
                }
                R.id.nav_live -> {
                    if (activity !is QRScannerActivity) {
                        activity.startActivity(Intent(activity, QRScannerActivity::class.java))
                    }
                    true
                }
                R.id.nav_records -> {
                    if (activity !is NotificationsActivity) {
                        activity.startActivity(Intent(activity, NotificationsActivity::class.java))
                    }
                    true
                }
                else -> false
            }
        }
    }
}