package com.langfansastronomy.dynamicisland.data

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import com.langfansastronomy.dynamicisland.lyrics.SyncedLyrics

data class IslandUiConfig(
    val mode: Int = Prefs.MODE_LIQUID_GLASS,
    val size: Int = Prefs.SIZE_MEDIUM,
    val position: Int = Prefs.POS_CENTER,
    val darkTheme: Boolean = true,
    val overlayEnabled: Boolean = true,
    val notifMode: Int = Prefs.NOTIF_ISLAND_ONLY,
    val hideNotifContent: Boolean = false,
    val musicServiceEnabled: Boolean = true,
    val lyricsEnabled: Boolean = true
)

data class MusicState(
    val active: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val packageName: String = "",
    val sourceAppName: String = "",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val positionUpdateElapsedMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val lyrics: SyncedLyrics? = null,
    val lyricStatus: String = "",
    val activeLineIndex: Int = 0,
    val activeWordIndex: Int = 0,
    val beatPhase: Float = 0f
)

data class NotificationBannerState(
    val key: String = "",
    val packageName: String = "",
    val appName: String = "",
    val title: String = "",
    val text: String = "",
    val appIcon: Drawable? = null,
    val timestampMs: Long = 0L
)

data class ChargingState(
    val isCharging: Boolean = false,
    val level: Int = 0,
    val watts: Float = 0f,
    val timestampMs: Long = 0L
)

data class TimerState(
    val active: Boolean = false,
    val label: String = "Timer",
    val remainingMs: Long = 0L,
    val totalMs: Long = 0L
)
