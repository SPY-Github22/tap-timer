package com.taptimer.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Data access object for [TimerSession] records.
 */
@Dao
interface TimerSessionDao {
    @Query("SELECT * FROM timer_sessions ORDER BY startedAtMillis DESC")
    fun observeAll(): Flow<List<TimerSession>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: TimerSession): Long

    @Query("UPDATE timer_sessions SET label = :label WHERE id = :id")
    suspend fun updateLabel(id: Long, label: String)

    @Query("DELETE FROM timer_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM timer_sessions")
    suspend fun clearAll()
}
