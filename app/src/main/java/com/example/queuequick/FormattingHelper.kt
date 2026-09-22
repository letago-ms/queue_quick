package com.example.queuequick

object FormattingHelper {

    /** "75" -> "1h 15m"; "45" -> "45m"; "0" -> "0m" */
    fun formatMinutes(minutes: Long): String {
        if (minutes <= 0) return "0m"
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0L -> "${m}m"
            m == 0L -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }

    /** "Just now", "3 min ago", "2 hr ago", "Yesterday" */
    fun timeAgo(timestampMs: Long): String {
        val mins = ((System.currentTimeMillis() - timestampMs) / 60000L).coerceAtLeast(0)
        return when {
            mins < 1 -> "Just now"
            mins < 60 -> "$mins min ago"
            mins < 60 * 24 -> "${mins / 60} hr ago"
            mins < 60 * 24 * 2 -> "Yesterday"
            else -> "${mins / (60 * 24)} days ago"
        }
    }
}