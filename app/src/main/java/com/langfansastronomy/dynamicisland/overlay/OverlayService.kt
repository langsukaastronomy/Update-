package com.langfansastronomy.dynamicisland.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import com.langfansastronomy.dynamicisland.R
import com.langfansastronomy.dynamicisland.data.IslandEventBus
import com.langfansastronomy.dynamicisland.data.PerformanceManager
import com.langfansastronomy.dynamicisland.data.Prefs
import com.langfansastronomy.dynamicisland.receiver.PowerTimerReceiver
import com.langfansastronomy.dynamicisland.receiver.SystemStatusMonitor
import com.langfansastronomy.dynamicisland.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Service Overlay bersih: hanya menampilkan Dynamic Island di atas aplikasi lain.
 * Mendukung blur background real-time (blurBehindRadius) pada Android 12+ untuk Mode Liquid Glass.
 */
class OverlayService : Service() {
    companion object {
        private const val CHANNEL_ID = "dynamic_island_overlay_svc"
        private const val NOTIF_ID = 1001
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var wm: WindowManager
    private var islandView: IslandOverlayView? = null
    private var lp: WindowManager.LayoutParams? = null
    private val powerReceiver = PowerTimerReceiver()
    private var sysMonitor: SystemStatusMonitor? = null
    private var powerRegistered = false

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundSafe()
        registerPowerReceiver()
        sysMonitor = SystemStatusMonitor(this).also { it.start() }
        attachOverlayIfAllowed()
        observeBus()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Prefs.isOverlayEnabled(this) || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        attachOverlayIfAllowed()
        return START_STICKY
    }

    private fun startForegroundSafe() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Overlay Alat iOS",
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                }
            )
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
            .setSmallIcon(R.drawable.ic_notif_island)
            .setContentTitle("Alat iOS")
            .setContentText("Aktif di layar")
            .setContentIntent(pi)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun attachOverlayIfAllowed() {
        if (islandView != null) return
        if (!Settings.canDrawOverlays(this) || !Prefs.isOverlayEnabled(this)) return

        val d = resources.displayMetrics.density
        val initPos = Prefs.getIslandPosition(this@OverlayService)
        val params = WindowManager.LayoutParams(
            (136 * d).toInt(),
            (36 * d).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = resolveGravity(initPos)
            x = resolveOffsetX(initPos, Prefs.getOffsetXDp(this@OverlayService), d)
            y = ((6 + Prefs.getOffsetYDp(this@OverlayService)) * d).toInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        applyWindowBlur(params, Prefs.getIslandMode(this) == Prefs.MODE_LIQUID_GLASS && PerformanceManager.resolveEffectiveEffects(this).glassBlur, d)

        val view = IslandOverlayView(
            context = this,
            onSizeChangedCallback = { wPx, hPx ->
                val curLp = lp ?: return@IslandOverlayView
                if (curLp.width != wPx || curLp.height != hPx) {
                    curLp.width = wPx
                    curLp.height = hPx
                    try {
                        wm.updateViewLayout(islandView, curLp)
                    } catch (_: Throwable) {}
                }
            },
            onToggleLyricsCallback = {
                Prefs.setLyricsEnabled(this, !Prefs.isLyricsEnabled(this))
            }
        )

        try {
            wm.addView(view, params)
            islandView = view
            lp = params
        } catch (_: Throwable) {}
    }

    private fun applyWindowBlur(params: WindowManager.LayoutParams, liquidGlass: Boolean, density: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (liquidGlass) {
                    params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                    params.blurBehindRadius = (24 * density).toInt()
                } else {
                    params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
                    params.blurBehindRadius = 0
                }
            } catch (_: Throwable) {}
        }
    }

    private fun observeBus() {
        val d = resources.displayMetrics.density
        scope.launch {
            IslandEventBus.config.collect { cfg ->
                if (!cfg.overlayEnabled || !Settings.canDrawOverlays(this@OverlayService)) {
                    stopSelf()
                    return@collect
                }
                val curLp = lp
                val curView = islandView
                if (curLp != null && curView != null) {
                    curLp.gravity = resolveGravity(cfg.position)
                    curLp.x = resolveOffsetX(cfg.position, Prefs.getOffsetXDp(this@OverlayService), d)
                    curLp.y = ((6 + Prefs.getOffsetYDp(this@OverlayService)) * d).toInt()
                    applyWindowBlur(curLp, cfg.mode == Prefs.MODE_LIQUID_GLASS && PerformanceManager.resolveEffectiveEffects(this@OverlayService).glassBlur, d)
                    try { wm.updateViewLayout(curView, curLp) } catch (_: Throwable) {}
                    curView.applyConfig(cfg)
                }
            }
        }

        scope.launch {
            combine(
                IslandEventBus.music,
                IslandEventBus.notification,
                IslandEventBus.charging,
                IslandEventBus.timer
            ) { m, n, c, t ->
                Quad(m, n, c, t)
            }.collect { (m, n, c, t) ->
                islandView?.updateStates(m, n, c, t)
            }
        }
    }


    private fun resolveOffsetX(pos: Int, userOffsetDp: Int, d: Float): Int = when (pos) {
        Prefs.POS_LEFT, Prefs.POS_RIGHT -> ((12 + userOffsetDp) * d).toInt()
        else -> (userOffsetDp * d).toInt() // Dead-center di kamera depan!
    }

    private fun resolveGravity(pos: Int): Int = when (pos) {
        Prefs.POS_LEFT -> Gravity.TOP or Gravity.START
        Prefs.POS_RIGHT -> Gravity.TOP or Gravity.END
        else -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
    }

    private fun registerPowerReceiver() {
        if (powerRegistered) return
        try {
            registerReceiver(powerReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            powerRegistered = true
        } catch (_: Throwable) {}
    }

    override fun onDestroy() {
        scope.cancel()
        if (powerRegistered) {
            try { unregisterReceiver(powerReceiver) } catch (_: Throwable) {}
            powerRegistered = false
        }
        islandView?.let {
            try { wm.removeView(it) } catch (_: Throwable) {}
        }
        islandView = null
        lp = null
        sysMonitor?.stop()
        sysMonitor = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
