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
import java.util.Collections

/**
 * Menangkap notifikasi sistem untuk Alat iOS (Dynamic Island) tanpa banner hilang atau double notif.
 */
class DynamicIslandNotificationListener : NotificationListenerService() {
    private val recentSignatures = HashMap<String, Long>()
    private val suppressedKeys = Collections.synchronizedSet(HashSet<String>())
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

        // 1. Deteksi sesi musik / notifikasi pemutar lagu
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

        // 5. Ekstrak teks notifikasi
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: ""
        val rawBody = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim() ?: ""
        if (title.isBlank() && rawBody.isBlank()) return

        // 6. Anti-duplikat 60 detik (mencegah notif ganda saat un-snooze atau update berturut-turut)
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

        // Tandai key SEBELUM snooze agar onNotificationRemoved tidak langsung menghapus banner di Dynamic Island
        suppressedKeys.add(sbn.key)
        try {
            snoozeNotification(sbn.key, 10_000L)
        } catch (_: Throwable) {
            suppressedKeys.remove(sbn.key)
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
        handler.post {
            IslandEventBus.postNotification(banner)
        }

        // Tutup banner otomatis setelah 4,5 detik
        handler.postDelayed({
            suppressedKeys.remove(sbn.key)
            IslandEventBus.clearNotification(sbn.key)
        }, 4500L)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        // Jangan hapus banner jika removal berasal dari snooze kita sendiri
        if (suppressedKeys.remove(sbn.key)) return
        IslandEventBus.clearNotification(sbn.key)
    }

    private fun isDuplicate(sig: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val prev = recentSignatures[sig]
        recentSignatures[sig] = now
        if (recentSignatures.size > 128) {
            recentSignatures.entries.removeAll { now - it.value > 120_000L }
        }
        return prev != null && (now - prev) < 60_000L
    }
}
