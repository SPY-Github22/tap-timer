package com.taptimer.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.taptimer.app.overlay.OverlayService
import com.taptimer.app.ui.theme.TapTimerTheme

/**
 * Main activity managing overlay/notification permissions and displaying recorded timer sessions.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private var hasOverlayPermission by mutableStateOf(false)
    private var hasNotificationPermission by mutableStateOf(true)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshPermissions()

        setContent {
            TapTimerTheme {
                val sessions by viewModel.sessions.collectAsState()
                val overlayRunning by viewModel.overlayRunning.collectAsState()
                val hapticsEnabled by viewModel.hapticsEnabled.collectAsState()
                val returnToDotAfterStop by viewModel.returnToDotAfterStop.collectAsState()

                MainScreen(
                    hasOverlayPermission = hasOverlayPermission,
                    hasNotificationPermission = hasNotificationPermission,
                    overlayRunning = overlayRunning,
                    hapticsEnabled = hapticsEnabled,
                    returnToDotAfterStop = returnToDotAfterStop,
                    sessions = sessions,
                    onRequestOverlayPermission = ::requestOverlayPermission,
                    onRequestNotificationPermission = ::requestNotificationPermission,
                    onToggleOverlay = { enable ->
                        if (enable) {
                            if (Settings.canDrawOverlays(this)) {
                                OverlayService.start(this)
                            } else {
                                requestOverlayPermission()
                            }
                        } else {
                            OverlayService.stop(this)
                        }
                    },
                    onShowDot = { OverlayService.showDot(this) },
                    onToggleHaptics = viewModel::setHapticsEnabled,
                    onToggleReturnToDot = viewModel::setReturnToDotAfterStop,
                    onUpdateLabel = viewModel::updateLabel,
                    onDeleteSession = viewModel::deleteSession,
                    onClearAll = viewModel::clearAll
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    private fun refreshPermissions() {
        hasOverlayPermission = Settings.canDrawOverlays(this)
        hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
