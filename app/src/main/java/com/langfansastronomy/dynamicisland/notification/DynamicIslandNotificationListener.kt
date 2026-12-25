package com.langfansastronomy.dynamicisland.notification

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.langfansastronomy.dynamicisland.data.IslandEventBus
import com.langfansastronomy.dynamicisland.data.NotificationBannerState
import com.langfansastronomy.dynamicisland.data.Prefs
import com.langfansastronomy.dynamicisland.data.TimerState
import com.langfansastronomy.dynamicisland.media.MediaDetector

/**
 * Menangkap notifikasi sistem untuk Dynamic Island tanpa membuat notifikasi ganda.
 */
class DynamicIslandNotificationListener : NotificationListenerService() {
    private val recentSignatures = HashMap<String, Long>()
    private val handler = Handler(Looper.getMainLooper())

    override fun onListenerConnected() {
        super.onListenerConnected()
        MediaDetector.init(this)
        if (Prefs.isMusicServiceEnabled(this)) {
            MediaDetector.ensureMusicServiceRunning(this)
        }
    }

    override fun onListenerDisconnected() {
        MediaDetector.release()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return

        // 1. Deteksi sesi musik / notifikasi pemutar lagu (termasuk Auvalys)
        if (Prefs.isMusicServiceEnabled(this) && MediaDetector.updateFromNotification(this, sbn)) {
            MediaDetector.ensureMusicServiceRunning(this)
            return
        }

        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        // 2. Deteksi timer aktif dari aplikasi jam
        val ex = n.extras
        if (sbn.isOngoing && ex.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)) {
            val base = n.`when`
            val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "Timer"
            val remaining = (base - System.currentTimeMillis()).coerceAtLeast(0L)
            if (remaining > 0L) {
                IslandEventBus.updateTimer(TimerState(active = true, label = title, remainingMs = remaining, totalMs = remaining))
            }
            return
        }

        if (sbn.isOngoing) return

        // 3. Hormati mode notifikasi (Mode 1: Dynamic Island Saja, Mode 2: Sistem Saja)
        if (Prefs.getNotifMode(this) == Prefs.NOTIF_SYSTEM_ONLY) return

        // 4. Filter aplikasi yang diizinkan user
        if (!Prefs.isPackageAllowed(this, sbn.packageName)) return

        // 5. Anti-duplikat: jangan tampilkan notifikasi yang sama 2x
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: ""
        val rawBody = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim() ?: ""
        if (title.isBlank() && rawBody.isBlank()) return

        val sig = "${sbn.packageName}|$title|$rawBody"
        if (isDuplicate(sig)) return

        val appName = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        } catch (_: Throwable) {
            sbn.packageName
        }
        val iconDrawable = try {
            n.smallIcon?.loadDrawable(this) ?: packageManager.getApplicationIcon(sbn.packageName)
        } catch (_: Throwable) {
            null
        }

        val displayBody = if (Prefs.isHideNotifContent(this)) "Pesan baru diterima" else rawBody

        // Batalkan notifikasi sistem agar tidak terjadi heads-up ganda (tanpa membuat NotificationManager.notify baru!)
        try {
            snoozeNotification(sbn.key, 8_000L)
        } catch (_: Throwable) {
            try { cancelNotification(sbn.key) } catch (_: Throwable) {}
        }

        val banner = NotificationBannerState(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = appName,
            title = title.ifBlank { appName },
            text = displayBody,
            appIcon = iconDrawable,
            timestampMs = SystemClock.elapsedRealtime()
        )
        IslandEventBus.postNotification(banner)

        // Tutup otomatis setelah 4 detik jika sedang tidak dalam mode musik
        handler.postDelayed({
            IslandEventBus.clearNotification(sbn.key)
        }, 4000L)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        IslandEventBus.clearNotification(sbn.key)
    }

    private fun isDuplicate(sig: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val prev = recentSignatures[sig]
        recentSignatures[sig] = now
        if (recentSignatures.size > 64) {
            recentSignatures.entries.removeAll { now - it.value > 15_000L }
        }
        return prev != null && (now - prev) < 6_000L
    }
}
