package com.taptimer.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.taptimer.app.R
import com.taptimer.app.TapTimerApp
import com.taptimer.app.audio.ChimePlayer
import com.taptimer.app.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service hosting the invisible right-edge double-tap hotzone and circular timer overlay.
 */
class OverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var chimePlayer: ChimePlayer

    private var overlayView: CircularTimerOverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var isTimerRunning = false
    private var startedAtWallMillis = 0L
    private var startedAtRealtimeMillis = 0L
    private var tickerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        chimePlayer = ChimePlayer(this)

        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        attachOverlayView()
        (application as TapTimerApp).preferences.setOverlayRunning(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_ARM_EDGE -> {
                if (!isTimerRunning) {
                    positionEdgeParams()
                    overlayView?.enterInvisibleEdgeMode()
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        overlayView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        overlayView = null
        (application as TapTimerApp).preferences.setOverlayRunning(false)
        super.onDestroy()
    }

    private fun attachOverlayView() {
        if (overlayView != null) return

        val view = CircularTimerOverlayView(
            context = this,
            onDoubleTap = ::handleDoubleTap,
            onDragDelta = ::handleDragDelta,
            onWindowSizeChanged = ::updateOverlaySize
        )

        val metrics = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            view.edgeWidthPx,
            view.edgeHeightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (metrics.widthPixels - view.edgeWidthPx).coerceAtLeast(0)
            y = ((metrics.heightPixels - view.edgeHeightPx) / 2).coerceAtLeast(0)
        }

        layoutParams = params
        overlayView = view
        windowManager.addView(view, params)
        view.enterInvisibleEdgeMode()
    }

    private fun handleDoubleTap(tapRawY: Float) {
        if (isTimerRunning) {
            stopAndRecordTimer()
        } else {
            startTimer(tapRawY)
        }
    }

    private fun startTimer(tapRawY: Float) {
        val app = application as TapTimerApp
        isTimerRunning = true
        startedAtWallMillis = System.currentTimeMillis()
        startedAtRealtimeMillis = SystemClock.elapsedRealtime()

        chimePlayer.playStartChime()
        chimePlayer.triggerHaptic(app.preferences.hapticsEnabled.value)

        positionRunningTimerCentered()
        overlayView?.startRunningMode()

        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive && isTimerRunning) {
                val elapsed = SystemClock.elapsedRealtime() - startedAtRealtimeMillis
                overlayView?.updateElapsed(elapsed)
                delay(100L)
            }
        }
    }

    private fun stopAndRecordTimer() {
        val app = application as TapTimerApp
        isTimerRunning = false
        tickerJob?.cancel()

        val durationMillis = (SystemClock.elapsedRealtime() - startedAtRealtimeMillis)
            .coerceAtLeast(0L)
        val recordedStart = startedAtWallMillis

        chimePlayer.triggerHaptic(app.preferences.hapticsEnabled.value)
        overlayView?.shrinkAndDismiss(keepEdgeArmed = app.preferences.returnToDotAfterStop.value)

        serviceScope.launch(Dispatchers.IO) {
            app.repository.recordSession(
                startedAtMillis = recordedStart,
                durationMillis = durationMillis
            )
        }
    }

    private fun positionEdgeParams() {
        val params = layoutParams ?: return
        val view = overlayView ?: return
        val metrics = resources.displayMetrics
        params.width = view.edgeWidthPx
        params.height = view.edgeHeightPx
        params.x = (metrics.widthPixels - view.edgeWidthPx).coerceAtLeast(0)
        params.y = ((metrics.heightPixels - view.edgeHeightPx) / 2).coerceAtLeast(0)
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun positionRunningTimerCentered() {
        val params = layoutParams ?: return
        val view = overlayView ?: return
        val metrics = resources.displayMetrics
        val size = view.runningSizePx

        params.width = size
        params.height = size
        params.x = ((metrics.widthPixels - size) / 2).coerceAtLeast(0)
        params.y = ((metrics.heightPixels - size) / 2).coerceAtLeast(0)
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun handleDragDelta(dx: Int, dy: Int) {
        val params = layoutParams ?: return
        val view = overlayView ?: return
        val metrics = resources.displayMetrics
        val maxX = (metrics.widthPixels - params.width).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - params.height).coerceAtLeast(0)

        params.x = (params.x + dx).coerceIn(0, maxX)
        params.y = (params.y + dy).coerceIn(0, maxY)
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun updateOverlaySize(newWidthPx: Int, newHeightPx: Int) {
        val params = layoutParams ?: return
        val view = overlayView ?: return
        val metrics = resources.displayMetrics
        if (newWidthPx == view.edgeWidthPx && newHeightPx == view.edgeHeightPx) {
            positionEdgeParams()
            return
        }

        if (params.width == newWidthPx && params.height == newHeightPx) return
        val maxX = (metrics.widthPixels - newWidthPx).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - newHeightPx).coerceAtLeast(0)
        params.width = newWidthPx
        params.height = newHeightPx
        params.x = params.x.coerceIn(0, maxX)
        params.y = params.y.coerceIn(0, maxY)
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.overlay_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val armEdgeIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, OverlayService::class.java).apply { action = ACTION_ARM_EDGE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopServiceIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, OverlayService::class.java).apply { action = ACTION_STOP_SERVICE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .addAction(0, getString(R.string.overlay_action_arm_edge), armEdgeIntent)
            .addAction(0, getString(R.string.overlay_action_stop_service), stopServiceIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "tap_timer_overlay"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_STOP_SERVICE = "com.taptimer.app.action.STOP_OVERLAY"
        const val ACTION_ARM_EDGE = "com.taptimer.app.action.ARM_EDGE"

        fun start(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
            context.stopService(intent)
        }

        fun armEdge(context: Context) {
            val intent = Intent(context, OverlayService::class.java).apply {
                action = ACTION_ARM_EDGE
            }
            context.startForegroundService(intent)
        }
    }
}
