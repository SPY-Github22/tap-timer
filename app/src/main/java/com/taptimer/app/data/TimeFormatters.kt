package com.taptimer.app.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formatting helpers for elapsed timer durations and start timestamps.
 */
object TimeFormatters {
    /**
     * Formats [durationMillis] as `MM:SS` (or `HH:MM:SS` when >= 1 hour).
     */
    fun formatElapsed(durationMillis: Long): String {
        val totalSeconds = (durationMillis.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    /**
     * Formats a recorded epoch timestamp as a readable start time + date string.
     */
    fun formatStartTimestamp(startedAtMillis: Long): Pair<String, String> {
        val date = Date(startedAtMillis)
        val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
        return timeFmt.format(date) to dateFmt.format(date)
    }
}
