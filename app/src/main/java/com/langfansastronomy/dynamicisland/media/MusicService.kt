package com.langfansastronomy.dynamicisland.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import com.langfansastronomy.dynamicisland.R
import com.langfansastronomy.dynamicisland.data.IslandEventBus
import com.langfansastronomy.dynamicisland.data.Prefs
import com.langfansastronomy.dynamicisland.lyrics.LyricRepository
import com.langfansastronomy.dynamicisland.ui.MainActivity

class MusicService : Service() {
    companion object {
        private const val CHANNEL_ID = "dynamic_island_music_svc"
        private const val NOTIF_ID = 1002
        private const val IDLE_SLEEP_MS = 10 * 60_000L // Tidur otomatis jika berhenti > 10 menit
    }

    private val handler = Handler(Looper.getMainLooper())
    private var lastActiveAtMs = 0L
    private var phase = 0f

    private val ticker = object : Runnable {
        override fun run() {
            if (!Prefs.isMusicServiceEnabled(this@MusicService)) {
                stopSelf()
                return
            }

            val m = IslandEventBus.music.value
            val now = SystemClock.elapsedRealtime()
            if (m.active && m.isPlaying) {
                lastActiveAtMs = now
                phase = (phase + 0.25f) % 6.28318f
                val livePos = MediaDetector.computeLivePosition(m)
                val offsetMs = Prefs.getLyricOffsetMs(this@MusicService)
                val (lineIdx, wordIdx) = LyricRepository.resolveIndices(m.lyrics, (livePos + offsetMs).coerceAtLeast(0L))
                IslandEventBus.updateMusic(
                    m.copy(
                        activeLineIndex = lineIdx,
                        activeWordIndex = wordIdx,
                        beatPhase = phase
                    )
                )
            } else if (lastActiveAtMs > 0L && now - lastActiveAtMs > IDLE_SLEEP_MS) {
                // Musik berhenti > 10 menit: layanan tidur untuk hemat baterai
                stopSelf()
                return
            }

            handler.postDelayed(this, 80L) // Akurasi 0.1 detik untuk lirik & equalizer
        }
    }

    override fun onCreate() {
        super.onCreate()
        lastActiveAtMs = SystemClock.elapsedRealtime()
        IslandEventBus.setMusicServiceRunning(true)
        MediaDetector.init(this)
        startForegroundSafe()
        handler.post(ticker)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Prefs.isMusicServiceEnabled(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        lastActiveAtMs = SystemClock.elapsedRealtime()
        MediaDetector.refresh(this)
        return START_STICKY
    }

    private fun startForegroundSafe() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Layanan Musik Alat iOS",
                    NotificationManager.IMPORTANCE_LOW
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
            .setContentText("Layanan musik aktif")
            .setContentIntent(pi)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        IslandEventBus.setMusicServiceRunning(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
