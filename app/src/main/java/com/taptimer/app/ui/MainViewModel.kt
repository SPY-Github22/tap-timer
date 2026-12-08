package com.taptimer.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.taptimer.app.TapTimerApp
import com.taptimer.app.data.TimerSession
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel backing [MainScreen], exposing recorded timer sessions and overlay settings.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as TapTimerApp
    private val repository = app.repository
    private val preferences = app.preferences

    val sessions: StateFlow<List<TimerSession>> = repository.sessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val overlayRunning: StateFlow<Boolean> = preferences.overlayRunning
    val hapticsEnabled: StateFlow<Boolean> = preferences.hapticsEnabled
    val returnToDotAfterStop: StateFlow<Boolean> = preferences.returnToDotAfterStop

    fun setHapticsEnabled(enabled: Boolean) {
        preferences.setHapticsEnabled(enabled)
    }

    fun setReturnToDotAfterStop(enabled: Boolean) {
        preferences.setReturnToDotAfterStop(enabled)
    }

    fun updateLabel(sessionId: Long, label: String) {
        viewModelScope.launch {
            repository.updateLabel(sessionId, label)
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            repository.clearAll()
        }
    }
}
