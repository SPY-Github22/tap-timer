package com.taptimer.app.data

import kotlinx.coroutines.flow.Flow

/**
 * Repository encapsulating [TimerSession] persistence and label updates.
 */
class TimerRepository(private val dao: TimerSessionDao) {
    val sessions: Flow<List<TimerSession>> = dao.observeAll()

    suspend fun recordSession(startedAtMillis: Long, durationMillis: Long, label: String = ""): Long {
        val sanitizedDuration = durationMillis.coerceAtLeast(0L)
        return dao.insert(
            TimerSession(
                startedAtMillis = startedAtMillis,
                durationMillis = sanitizedDuration,
                label = label.trim()
            )
        )
    }

    suspend fun updateLabel(id: Long, label: String) {
        dao.updateLabel(id, label.trim())
    }

    suspend fun deleteSession(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}
