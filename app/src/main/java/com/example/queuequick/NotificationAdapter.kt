package com.example.queuequick

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class NotificationAdapter(
    private val onReceiptClick: ((NotificationRepository.Notification) -> Unit)? = null
) : RecyclerView.Adapter<NotificationAdapter.VH>() {

    private val items = mutableListOf<NotificationRepository.Notification>()

    fun submit(list: List<NotificationRepository.Notification>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notification, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val unreadBar: View = itemView.findViewById(R.id.viewUnreadBar)
        val unreadDot: View = itemView.findViewById(R.id.viewUnreadDot)
        val icon: ImageView = itemView.findViewById(R.id.imgNotificationIcon)
        val title: TextView = itemView.findViewById(R.id.txtNotificationTitle)
        val time: TextView = itemView.findViewById(R.id.txtNotificationTime)
        val body: TextView = itemView.findViewById(R.id.txtNotificationBody)
        val receipt: TextView = itemView.findViewById(R.id.txtViewReceipt)

        fun bind(n: NotificationRepository.Notification) {
            title.text = n.title
            body.text = n.body

            // "3 min ago" / "Just now"
            val mins = ((System.currentTimeMillis() - n.createdAt) / 60000L).coerceAtLeast(0)
            time.text = when {
                mins < 1 -> "Just now"
                mins < 60 -> "$mins min ago"
                else -> "${mins / 60} hr ago"
            }

            // Read/unread state
            if (n.read) {
                unreadBar.visibility = View.GONE
                unreadDot.visibility = View.GONE
                time.setTextColor(itemView.context.getColor(R.color.qq_text_tertiary))
                title.setTextColor(itemView.context.getColor(R.color.qq_text_tertiary))
            } else {
                unreadBar.visibility = View.VISIBLE
                unreadDot.visibility = View.VISIBLE
                time.setTextColor(itemView.context.getColor(R.color.qq_danger))
                title.setTextColor(itemView.context.getColor(R.color.qq_text_primary))
            }

            // Icon variant by type
            val (iconRes, iconBg, iconTint) = when (n.type) {
                "CALLED" -> Triple(R.drawable.ic_bell, R.drawable.bg_circle_danger, R.color.qq_danger)
                "DONE" -> Triple(R.drawable.ic_check_circle, R.drawable.bg_circle_surface, R.color.qq_accent)
                "SKIPPED" -> Triple(R.drawable.ic_close_circle, R.drawable.bg_circle_danger, R.color.qq_danger)
                else -> Triple(R.drawable.ic_info, R.drawable.bg_circle_surface, R.color.qq_text_secondary)
            }
            icon.setImageResource(iconRes)
            icon.setBackgroundResource(iconBg)
            icon.setColorFilter(itemView.context.getColor(iconTint))

            // Receipt link only for DONE
            if (n.type == "DONE") {
                receipt.visibility = View.VISIBLE
                receipt.setOnClickListener { onReceiptClick?.invoke(n) }
            } else {
                receipt.visibility = View.GONE
            }

            // Tap row → mark as read
            itemView.setOnClickListener {
                if (!n.read) {
                    val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
                    if (uid != null) NotificationRepository.markAsRead(uid, n.id)
                }
            }
        }
    }
}