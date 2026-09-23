package com.example.queuequick

import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar

/**
 * Read-only analytics over queues/{queueId}/entries.
 * All calculations happen client-side for the prototype (works fine up to a few thousand entries).
 */
object AnalyticsRepository {

    data class Analytics(
        val totalPatients: Int = 0,
        val avgWaitMinutes: Int = 0,
        val peakHourRange: String = "—",
        val completionRatePercent: Int = 0,
        val dailyVolume: List<Int> = emptyList(),    // 7 numbers, one per day
        val dailyLabels: List<String> = emptyList(), // ["Mon", "Tue", ...]
        val priorityCounts: Map<String, Int> = emptyMap(),
        val totalPriority: Int = 0
    )

    /**
     * @param daysBack how many days to include (7 for "Last 7 Days", 30 for "Last 30 Days", 1 for "Today")
     */
    fun loadAnalytics(
        daysBack: Int,
        queueId: String = QueueRepository.DEMO_QUEUE_ID,
        onResult: (Analytics) -> Unit
    ) {
        val now = System.currentTimeMillis()
        val daysMillis = daysBack * 24L * 60L * 60L * 1000L
        val since = now - daysMillis

        FirebaseFirestore.getInstance()
            .collection("queues").document(queueId)
            .collection("entries")
            .get()
            .addOnSuccessListener { snap ->
                val docs = snap.documents

                // Filter by joinedAt >= since
                val inRange = docs.filter { doc ->
                    val joined = doc.getLong("joinedAt") ?: 0L
                    joined >= since
                }

                val total = inRange.size

                // Average wait: (calledAt - joinedAt) for entries that were called
                val waits = inRange.mapNotNull { doc ->
                    val j = doc.getLong("joinedAt") ?: return@mapNotNull null
                    val c = doc.getLong("calledAt") ?: return@mapNotNull null
                    if (c > j) (c - j) / 60000.0 else null
                }
                val avgWait = if (waits.isEmpty()) 0 else waits.average().toInt()

                // Peak hour: histogram of joinedAt hours
                val hours = IntArray(24)
                inRange.forEach { doc ->
                    val j = doc.getLong("joinedAt") ?: 0L
                    val cal = Calendar.getInstance().apply { timeInMillis = j }
                    hours[cal.get(Calendar.HOUR_OF_DAY)]++
                }
                val peakHour = hours.indices.maxByOrNull { hours[it] } ?: 0
                val peakRange = "${formatHour(peakHour)} - ${formatHour(peakHour + 1)}"

                // Completion rate: DONE / total
                val done = inRange.count { it.getString("status") == "DONE" }
                val completionRate = if (total == 0) 0 else (done * 100) / total

                // Daily volume for last [daysBack] days (or up to 7 for chart)
                val chartDays = minOf(daysBack, 7)
                val perDay = IntArray(chartDays)
                val labels = mutableListOf<String>()
                val dayMs = 24L * 60L * 60L * 1000L
                val cal = Calendar.getInstance()

                for (i in (chartDays - 1) downTo 0) {
                    cal.timeInMillis = now - (i * dayMs)
                    labels.add(dayLabel(cal.get(Calendar.DAY_OF_WEEK)))
                }

                inRange.forEach { doc ->
                    val j = doc.getLong("joinedAt") ?: 0L
                    val daysAgo = ((now - j) / dayMs).toInt()
                    val idx = chartDays - 1 - daysAgo
                    if (idx in 0 until chartDays) perDay[idx]++
                }

                // Priority distribution
                val priorityMap = mutableMapOf<String, Int>()
                inRange.forEach { doc ->
                    val p = doc.getString("priority") ?: "STANDARD"
                    priorityMap[p] = (priorityMap[p] ?: 0) + 1
                }

                onResult(
                    Analytics(
                        totalPatients = total,
                        avgWaitMinutes = avgWait,
                        peakHourRange = if (total == 0) "—" else peakRange,
                        completionRatePercent = completionRate,
                        dailyVolume = perDay.toList(),
                        dailyLabels = labels,
                        priorityCounts = priorityMap,
                        totalPriority = total
                    )
                )
            }
            .addOnFailureListener {
                onResult(Analytics())
            }
    }

    private fun formatHour(h: Int): String {
        val hh = ((h + 24) % 24)
        return when {
            hh == 0 -> "12 AM"
            hh < 12 -> "$hh AM"
            hh == 12 -> "12 PM"
            else -> "${hh - 12} PM"
        }
    }

    private fun dayLabel(dayOfWeek: Int): String = when (dayOfWeek) {
        Calendar.MONDAY -> "Mon"
        Calendar.TUESDAY -> "Tue"
        Calendar.WEDNESDAY -> "Wed"
        Calendar.THURSDAY -> "Thu"
        Calendar.FRIDAY -> "Fri"
        Calendar.SATURDAY -> "Sat"
        else -> "Sun"
    }
}