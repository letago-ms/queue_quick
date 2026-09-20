package com.example.queuequick

import android.app.Activity
import android.content.Intent
import com.google.android.material.bottomnavigation.BottomNavigationView

object StaffBottomNavHelper {

    fun setup(activity: Activity, currentTab: Int = 0) {
        val nav = activity.findViewById<BottomNavigationView>(R.id.bottomNav) ?: return

        nav.menu.clear()
        nav.inflateMenu(R.menu.menu_bottom_nav_staff)

        if (currentTab != 0) {
            nav.menu.findItem(currentTab)?.isChecked = true
        }

        nav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_staff_home -> {
                    if (activity !is StaffHomeActivity) {
                        activity.startActivity(Intent(activity, StaffHomeActivity::class.java))
                        activity.finish()
                    }
                    true
                }
                R.id.nav_staff_queue -> {
                    if (activity !is StaffQueueActivity) {
                        activity.startActivity(Intent(activity, StaffQueueActivity::class.java))
                    }
                    true
                }
                R.id.nav_staff_qr -> {
                    if (activity !is QRPassActivity) {
                        activity.startActivity(Intent(activity, QRPassActivity::class.java))
                    }
                    true
                }
                R.id.nav_staff_alerts -> {
                    if (activity !is StaffNotificationsActivity) {
                        activity.startActivity(Intent(activity, StaffNotificationsActivity::class.java))
                    }
                    true
                }
                else -> false
            }
        }
    }
}