package com.taptimer.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TimerRepositoryTest {
    private class FakeTimerSessionDao : TimerSessionDao {
        private val items = MutableStateFlow<List<TimerSession>>(emptyList())
        private var nextId = 1L

        override fun observeAll(): Flow<List<TimerSession>> = items

        override suspend fun insert(session: TimerSession): Long {
            val assigned = session.copy(id = nextId++)
            items.value = listOf(assigned) + items.value
            return assigned.id
        }

        override suspend fun updateLabel(id: Long, label: String) {
            items.value = items.value.map { if (it.id == id) it.copy(label = label) else it }
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun clearAll() {
            items.value = emptyList()
        }
    }

    @Test
    fun recordAndUpdateAndDelete_workCorrectly() = runTest {
        val repo = TimerRepository(FakeTimerSessionDao())
        val id = repo.recordSession(startedAtMillis = 1_700_000_000_000L, durationMillis = -50L, label = "  Focus  ")

        var list = repo.sessions.first()
        assertEquals(1, list.size)
        assertEquals(0L, list[0].durationMillis)
        assertEquals("Focus", list[0].label)

        repo.updateLabel(id, "  Deep Work ")
        list = repo.sessions.first()
        assertEquals("Deep Work", list[0].label)

        repo.deleteSession(id)
        assertEquals(0, repo.sessions.first().size)
    }
}
