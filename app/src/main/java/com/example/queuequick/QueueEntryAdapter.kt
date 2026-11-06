package com.example.queuequick

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.TimeUnit

class QueueEntryAdapter(
    private val onPrimaryAction: (QueueRepository.Entry) -> Unit,
    private val onRemove: (QueueRepository.Entry) -> Unit
) : RecyclerView.Adapter<QueueEntryAdapter.VH>() {

    private val items = mutableListOf<QueueRepository.Entry>()

    fun submit(list: List<QueueRepository.Entry>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_queue_entry, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size
//textviews
    inner class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val activeBar: View = itemView.findViewById(R.id.viewActiveBar)
        val txtTicket: TextView = itemView.findViewById(R.id.txtTicketCode)
        val txtName: TextView = itemView.findViewById(R.id.txtPatientName)
        val txtPriority: TextView = itemView.findViewById(R.id.txtPatientPriority)
        val txtStatusChip: TextView = itemView.findViewById(R.id.txtStatusChip)
        val txtElapsed: TextView = itemView.findViewById(R.id.txtElapsed)
        val btnPrimary: Button = itemView.findViewById(R.id.btnPrimaryAction)
        val btnRemove: ImageView = itemView.findViewById(R.id.btnRemove)

        fun bind(entry: QueueRepository.Entry) {
            txtTicket.text = "Q-${entry.ticketNumber}"
            txtName.text = entry.patientName
            txtPriority.text = entry.priority

            val elapsedMs = System.currentTimeMillis() - entry.joinedAt
            val mins = TimeUnit.MILLISECONDS.toMinutes(elapsedMs).coerceAtLeast(0)
            txtElapsed.text = "$mins min"

            val ctx = itemView.context

            when (entry.status) {
                "WAITING" -> {
                    activeBar.visibility = View.INVISIBLE
                    txtStatusChip.text = "WAITING"
                    txtStatusChip.setBackgroundResource(R.drawable.bg_pill_accent_solid)
                    btnPrimary.text = "Assist"
                    btnPrimary.background =
                        ctx.getDrawable(R.drawable.bg_button_primary_ripple)
                    btnPrimary.setTextColor(ctx.getColor(R.color.qq_white))
                    btnPrimary.isEnabled = true
                    btnRemove.visibility = View.VISIBLE
                }
                "CALLED", "SERVING" -> {
                    activeBar.visibility = View.VISIBLE
                    txtStatusChip.text = "BEING ASSISTED"
                    txtStatusChip.setBackgroundResource(R.drawable.bg_pill_accent_solid)
                    btnPrimary.text = "Complete"
                    btnPrimary.background =
                        ctx.getDrawable(R.drawable.bg_button_secondary)
                    btnPrimary.setTextColor(ctx.getColor(R.color.qq_text_primary))
                    btnPrimary.isEnabled = true
                    btnRemove.visibility = View.VISIBLE
                }
                "DONE" -> {
                    activeBar.visibility = View.INVISIBLE
                    txtStatusChip.text = "DONE"
                    txtStatusChip.setBackgroundResource(R.drawable.bg_pill_dark)
                    btnPrimary.text = "Complete"
                    btnPrimary.background =
                        ctx.getDrawable(R.drawable.bg_button_secondary)
                    btnPrimary.setTextColor(ctx.getColor(R.color.qq_text_tertiary))
                    btnPrimary.isEnabled = false
                    btnRemove.visibility = View.GONE
                }
                "SKIPPED", "CANCELLED" -> {
                    activeBar.visibility = View.INVISIBLE
                    txtStatusChip.text = entry.status
                    txtStatusChip.setBackgroundResource(R.drawable.bg_pill_dark)
                    btnPrimary.text = entry.status
                    btnPrimary.background =
                        ctx.getDrawable(R.drawable.bg_button_secondary)
                    btnPrimary.setTextColor(ctx.getColor(R.color.qq_text_tertiary))
                    btnPrimary.isEnabled = false
                    btnRemove.visibility = View.GONE
                }
            }

            btnPrimary.setOnClickListener { onPrimaryAction(entry) }
            btnRemove.setOnClickListener { onRemove(entry) }
        }
    }
}