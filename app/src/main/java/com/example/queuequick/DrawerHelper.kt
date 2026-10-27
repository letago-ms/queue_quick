package com.example.queuequick

import android.app.Activity
import android.content.Intent
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration

object DrawerHelper {

    fun setup(activity: Activity, menuButtonId: Int) {
        val drawer = activity.findViewById<DrawerLayout>(R.id.drawerLayout)
            ?: return

        activity.findViewById<View?>(menuButtonId)?.setOnClickListener {
            drawer.openDrawer(GravityCompat.START)
        }
        activity.findViewById<View?>(R.id.btnCloseDrawer)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
        }

        navigate(activity, drawer, R.id.rowDrawerHome, PatientHomeActivity::class.java)
        navigate(activity, drawer, R.id.rowDrawerActiveTicket, ViewQueueActivity::class.java)
        navigate(activity, drawer, R.id.rowDrawerBookings, ViewQueueActivity::class.java)
        navigate(activity, drawer, R.id.rowDrawerNotifications, NotificationsActivity::class.java)
        navigate(activity, drawer, R.id.rowDrawerSettings, SettingsActivity::class.java)

        activity.findViewById<View?>(R.id.btnOpenScanner)?.setOnClickListener {
            drawer.closeDrawer(GravityCompat.START)
            activity.startActivity(Intent(activity, QRScannerActivity::class.java))
        }

        activity.findViewById<View?>(R.id.btnCallNurse)?.setOnClickListener {
            Toast.makeText(activity, "Calling nurse…", Toast.LENGTH_SHORT).show()
        }
        activity.findViewById<View?>(R.id.rowTriageHotline)?.setOnClickListener {
            Toast.makeText(activity, "Calling Triage Hotline (ext. 109)…", Toast.LENGTH_SHORT).show()
        }

        activity.findViewById<SwitchMaterial?>(R.id.switchDrawerAlerts)?.setOnCheckedChangeListener { _, _ -> }

        activity.findViewById<View?>(R.id.btnDrawerLogout)?.setOnClickListener {
            PatientAuthHelper.confirmAndLogout(activity)
        }
    }

    /**
     * Live-updates the drawer's ticket code + sub-line with the user's active ticket.
     * Returns a ListenerRegistration you should remove in the activity's onStop.
     */
    fun bindTicketToDrawer(
        activity: Activity,
        ticketCodeId: Int = R.id.txtDrawerTicketCode,
        ticketSubId: Int = R.id.txtDrawerTicketSub
    ): ListenerRegistration? {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null
        return QueueRepository.observeMyEntry(uid) { entry ->
            if (activity.isFinishing) return@observeMyEntry
            val codeView = activity.findViewById<TextView?>(ticketCodeId)
            val subView = activity.findViewById<TextView?>(ticketSubId)
            if (entry != null) {
                codeView?.text = "Q-${entry.ticketNumber}"
                subView?.text = when (entry.status) {
                    "WAITING" -> "waiting"
                    "CALLED" -> "you're up!"
                    "SERVING" -> "being served"
                    "DONE" -> "complete"
                    else -> entry.status.lowercase()
                }
            } else {
                codeView?.text = "—"
                subView?.text = "not in queue"
            }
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