package com.taptimer.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Represents a single recorded timer session triggered from the floating overlay.
 */
@Entity(tableName = "timer_sessions")
data class TimerSession(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val startedAtMillis: Long,
    val durationMillis: Long,
    val label: String = ""
)
