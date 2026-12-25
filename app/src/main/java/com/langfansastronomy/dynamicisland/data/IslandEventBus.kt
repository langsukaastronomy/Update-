package com.langfansastronomy.dynamicisland.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object IslandEventBus {
    private val _config = MutableStateFlow(IslandUiConfig())
    val config: StateFlow<IslandUiConfig> = _config.asStateFlow()

    private val _music = MutableStateFlow(MusicState())
    val music: StateFlow<MusicState> = _music.asStateFlow()

    private val _notification = MutableStateFlow<NotificationBannerState?>(null)
    val notification: StateFlow<NotificationBannerState?> = _notification.asStateFlow()

    private val _deferredNotification = MutableStateFlow<NotificationBannerState?>(null)
    val deferredNotification: StateFlow<NotificationBannerState?> = _deferredNotification.asStateFlow()

    private val _charging = MutableStateFlow<ChargingState?>(null)
    val charging: StateFlow<ChargingState?> = _charging.asStateFlow()

    private val _timer = MutableStateFlow(TimerState())
    val timer: StateFlow<TimerState> = _timer.asStateFlow()

    private val _musicServiceRunning = MutableStateFlow(false)
    val musicServiceRunning: StateFlow<Boolean> = _musicServiceRunning.asStateFlow()

    fun refreshConfig(context: Context) {
        _config.value = IslandUiConfig(
            mode = Prefs.getIslandMode(context),
            size = Prefs.getIslandSize(context),
            position = Prefs.getIslandPosition(context),
            darkTheme = Prefs.isDarkTheme(context),
            overlayEnabled = Prefs.isOverlayEnabled(context),
            notifMode = Prefs.getNotifMode(context),
            hideNotifContent = Prefs.isHideNotifContent(context),
            musicServiceEnabled = Prefs.isMusicServiceEnabled(context),
            lyricsEnabled = Prefs.isLyricsEnabled(context)
        )
    }

    fun updateMusic(state: MusicState) {
        val wasPlaying = _music.value.isPlaying
        _music.value = state
        // Jika musik baru berhenti/pause dan ada notifikasi yang ditunda, tampilkan sekarang
        if (wasPlaying && !state.isPlaying) {
            val deferred = _deferredNotification.value
            if (deferred != null) {
                _deferredNotification.value = null
                _notification.value = deferred
            }
        }
    }

    fun postNotification(banner: NotificationBannerState) {
        // Saat Mode Lagu AKTIF (sedang memutar), tunda notifikasi agar tidak mengganggu lirik
        if (_music.value.active && _music.value.isPlaying) {
            _deferredNotification.value = banner
        } else {
            _notification.value = banner
        }
    }

    fun clearNotification(key: String? = null) {
        val cur = _notification.value ?: return
        if (key == null || cur.key == key) {
            _notification.value = null
        }
    }

    fun postCharging(state: ChargingState?) {
        _charging.value = state
    }

    fun updateTimer(state: TimerState) {
        _timer.value = state
    }

    fun setMusicServiceRunning(running: Boolean) {
        _musicServiceRunning.value = running
    }
}
