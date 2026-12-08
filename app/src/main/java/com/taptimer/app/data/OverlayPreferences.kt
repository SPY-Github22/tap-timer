package com.taptimer.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight SharedPreferences-backed store for overlay behavior preferences.
 */
class OverlayPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _hapticsEnabled = MutableStateFlow(prefs.getBoolean(KEY_HAPTICS, true))
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private val _returnToDotAfterStop = MutableStateFlow(prefs.getBoolean(KEY_RETURN_TO_DOT, true))
    val returnToDotAfterStop: StateFlow<Boolean> = _returnToDotAfterStop.asStateFlow()

    private val _overlayRunning = MutableStateFlow(false)
    val overlayRunning: StateFlow<Boolean> = _overlayRunning.asStateFlow()

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
        _hapticsEnabled.value = enabled
    }

    fun setReturnToDotAfterStop(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_RETURN_TO_DOT, enabled).apply()
        _returnToDotAfterStop.value = enabled
    }

    fun setOverlayRunning(running: Boolean) {
        _overlayRunning.value = running
    }

    companion object {
        private const val PREFS_NAME = "tap_timer_prefs"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_RETURN_TO_DOT = "return_to_dot_after_stop"
    }
}
