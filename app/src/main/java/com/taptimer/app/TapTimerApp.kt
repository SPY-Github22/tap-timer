package com.taptimer.app

import android.app.Application
import com.taptimer.app.data.AppDatabase
import com.taptimer.app.data.OverlayPreferences
import com.taptimer.app.data.TimerRepository

/**
 * Application entry point holding shared database, repository, and preference singletons.
 */
class TapTimerApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: TimerRepository by lazy { TimerRepository(database.timerSessionDao()) }
    val preferences: OverlayPreferences by lazy { OverlayPreferences(this) }
}
