package com.langfansastronomy.dynamicisland.media

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import com.langfansastronomy.dynamicisland.data.CacheManager
import com.langfansastronomy.dynamicisland.data.IslandEventBus
import com.langfansastronomy.dynamicisland.data.MusicState
import com.langfansastronomy.dynamicisland.data.Prefs
import com.langfansastronomy.dynamicisland.lyrics.LyricRepository
import com.langfansastronomy.dynamicisland.notification.DynamicIslandNotificationListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Detektor lagu universal (Auvalys, Spotify, YouTube Music, TikTok, dll).
 * Tetap jalan normal saat offline (kontrol Play/Pause/Prev/Next tetap aktif walau lirik kosong).
 */
object MediaDetector {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var appContext: Context? = null
    private var msm: MediaSessionManager? = null
    private var listenerComponent: ComponentName? = null
    private val registered = ArrayList<Pair<MediaController, MediaController.Callback>>()
    private var activeController: MediaController? = null

    private var fallbackPlayAction: PendingIntent? = null
    private var fallbackNextAction: PendingIntent? = null
    private var fallbackPrevAction: PendingIntent? = null
    private var lastTrackKey: String = ""
    private var lastPlatformPayload: String? = null
    private var lyricJob: Job? = null
    private var lastLyricRequestKey: String = ""
    private var lastLyricAttemptMs: Long = 0L

    private val sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindControllers(controllers)
    }

    fun init(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        val cn = ComponentName(appCtx, DynamicIslandNotificationListener::class.java)
        listenerComponent = cn
        msm = appCtx.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        try {
            msm?.removeOnActiveSessionsChangedListener(sessionListener)
            msm?.addOnActiveSessionsChangedListener(sessionListener, cn)
            bindControllers(msm?.getActiveSessions(cn))
        } catch (_: SecurityException) {
        } catch (_: Throwable) {}
    }

    fun release() {
        try {
            msm?.removeOnActiveSessionsChangedListener(sessionListener)
        } catch (_: Throwable) {}
        clearCallbacks()
    }

    fun refresh(context: Context) {
        appContext = context.applicationContext
        val cn = listenerComponent ?: ComponentName(context.applicationContext, DynamicIslandNotificationListener::class.java)
        try {
            bindControllers(msm?.getActiveSessions(cn))
        } catch (_: Throwable) {}
    }

    fun reloadLyrics(context: Context) {
        appContext = context.applicationContext
        LyricRepository.clearCache()
        val m = IslandEventBus.music.value
        if (!m.active || m.title.isBlank()) return
        fetchLyricsAsync(m.title, m.artist, m.durationMs, lastPlatformPayload, "${m.artist.lowercase()}|${m.title.lowercase()}")
    }

    private fun clearCallbacks() {
        registered.forEach { (ctl, cb) ->
            try { ctl.unregisterCallback(cb) } catch (_: Throwable) {}
        }
        registered.clear()
    }

    private fun bindControllers(controllers: List<MediaController>?) {
        clearCallbacks()
        controllers?.forEach { ctl ->
            val cb = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    pickBestController(controllers)
                }
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    pickBestController(controllers)
                }
            }
            try {
                ctl.registerCallback(cb)
                registered.add(ctl to cb)
            } catch (_: Throwable) {}
        }
        pickBestController(controllers)
    }

    private fun pickBestController(controllers: List<MediaController>?) {
        if (controllers.isNullOrEmpty()) {
            activeController = null
            return
        }
        val chosen = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PAUSED ||
                it.playbackState?.state == PlaybackState.STATE_BUFFERING
        } ?: return

        activeController = chosen
        publishFromController(chosen)
    }

    private fun publishFromController(ctl: MediaController) {
        val meta = ctl.metadata
        val pb = ctl.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        if (title.isBlank()) return

        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val state = pb?.state ?: PlaybackState.STATE_NONE
        val isPlaying = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
        val pos = pb?.position ?: 0L
        val speed = (pb?.playbackSpeed ?: 1f).let { if (it <= 0f) 1f else it }
        val updateTime = pb?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime()
        val platformLyrics = extractPlatformLyrics(meta, pb)

        updateMusicState(
            title = title,
            artist = artist,
            art = art,
            packageName = ctl.packageName ?: "",
            isPlaying = isPlaying,
            durationMs = duration,
            positionMs = pos,
            updateElapsedMs = updateTime,
            speed = speed,
            platformLyricPayload = platformLyrics
        )
    }

    private fun extractPlatformLyrics(meta: MediaMetadata?, pb: PlaybackState?): String? {
        val fromMeta = meta?.getString("android.media.metadata.LYRICS")
            ?: meta?.getString("lyrics")
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION)
        if (!fromMeta.isNullOrBlank()) return fromMeta

        val pbExtras = pb?.extras
        return pbExtras?.getString("lyrics")
            ?: pbExtras?.getString("current_lyric")
            ?: pbExtras?.getString("lyric_line")
    }

    @Suppress("DEPRECATION")
    fun updateFromNotification(context: Context, sbn: StatusBarNotification): Boolean {
        appContext = context.applicationContext
        val n = sbn.notification
        val ex = n.extras ?: return false

        val notifToken = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ex.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
        } else {
            ex.getParcelable(Notification.EXTRA_MEDIA_SESSION) as? MediaSession.Token
        }
        if (notifToken != null) {
            try {
                val ctl = MediaController(context.applicationContext, notifToken)
                activeController = ctl
                publishFromController(ctl)
                return true
            } catch (_: Throwable) {}
        }

        val tpl = ex.getString(Notification.EXTRA_TEMPLATE) ?: ""
        val pkg = sbn.packageName ?: ""
        val isKnownMusicApp = pkg.contains("auvalys", true) ||
            pkg.contains("spotify", true) ||
            pkg.contains("music", true) ||
            pkg.contains("joox", true) ||
            pkg.contains("resso", true) ||
            pkg.contains("soundcloud", true) ||
            pkg.contains("deezer", true) ||
            pkg.contains("apple", true)

        val actions = n.actions ?: emptyArray()
        val hasMediaButtons = actions.any { ac ->
            val t = ac.title?.toString()?.lowercase() ?: ""
            t.contains("play") || t.contains("pause") || t.contains("putar") ||
                t.contains("jeda") || t.contains("next") || t.contains("prev")
        }

        if (!tpl.contains("MediaStyle") && !(sbn.isOngoing && (isKnownMusicApp || hasMediaButtons))) {
            return false
        }

        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: ""
        val artist = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim() ?: ""
        val notifLyrics = ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()
            ?: ex.getString("lyrics")
        if (title.isBlank()) return false

        fallbackPrevAction = null
        fallbackPlayAction = null
        fallbackNextAction = null

        actions.forEach { ac ->
            val t = ac.title?.toString()?.lowercase() ?: ""
            when {
                t.contains("prev") || t.contains("sebelum") || t.contains("back") -> fallbackPrevAction = ac.actionIntent
                t.contains("next") || t.contains("berikut") || t.contains("skip") -> fallbackNextAction = ac.actionIntent
                t.contains("play") || t.contains("pause") || t.contains("putar") || t.contains("jeda") -> fallbackPlayAction = ac.actionIntent
            }
        }

        if (fallbackPlayAction == null && actions.isNotEmpty()) {
            when {
                actions.size >= 3 -> {
                    if (fallbackPrevAction == null) fallbackPrevAction = actions[0].actionIntent
                    fallbackPlayAction = actions[1].actionIntent
                    if (fallbackNextAction == null) fallbackNextAction = actions[2].actionIntent
                }
                actions.size == 2 -> {
                    fallbackPlayAction = actions[0].actionIntent
                    if (fallbackNextAction == null) fallbackNextAction = actions[1].actionIntent
                }
                else -> fallbackPlayAction = actions[0].actionIntent
            }
        }

        val largeIcon = try {
            val icon = n.getLargeIcon()
            icon?.loadDrawable(context)?.let { drawableToBitmap(it) }
        } catch (_: Throwable) { null }

        val isPlaying = actions.any {
            val t = it.title?.toString()?.lowercase() ?: ""
            t.contains("pause") || t.contains("jeda")
        } || sbn.isOngoing

        updateMusicState(
            title = title,
            artist = artist,
            art = largeIcon,
            packageName = pkg,
            isPlaying = isPlaying,
            durationMs = 0L,
            positionMs = IslandEventBus.music.value.positionMs,
            updateElapsedMs = SystemClock.elapsedRealtime(),
            speed = 1f,
            platformLyricPayload = notifLyrics
        )
        return true
    }

    private fun updateMusicState(
        title: String,
        artist: String,
        art: Bitmap?,
        packageName: String,
        isPlaying: Boolean,
        durationMs: Long,
        positionMs: Long,
        updateElapsedMs: Long,
        speed: Float,
        platformLyricPayload: String?
    ) {
        val current = IslandEventBus.music.value
        val trackKey = "${artist.lowercase()}|${title.lowercase()}"
        val trackChanged = trackKey != lastTrackKey
        lastTrackKey = trackKey
        if (!platformLyricPayload.isNullOrBlank()) {
            lastPlatformPayload = platformLyricPayload
        } else if (trackChanged) {
            lastPlatformPayload = null
        }

        val cachedArt = if (art != null) {
            appContext?.let { CacheManager.saveArt(it, trackKey, art) }
            art
        } else if (!trackChanged && current.albumArt != null) {
            current.albumArt
        } else {
            appContext?.let { CacheManager.loadArt(it, trackKey) }
        }

        val newState = current.copy(
            active = true,
            isPlaying = isPlaying,
            title = title,
            artist = artist,
            albumArt = cachedArt,
            packageName = packageName,
            sourceAppName = resolveAppName(packageName),
            durationMs = if (durationMs > 0L) durationMs else if (!trackChanged) current.durationMs else 0L,
            positionMs = positionMs,
            positionUpdateElapsedMs = updateElapsedMs,
            playbackSpeed = speed,
            lyrics = if (!trackChanged) current.lyrics else null,
            lyricStatus = if (!trackChanged) current.lyricStatus else "searching",
            activeLineIndex = if (!trackChanged) current.activeLineIndex else 0,
            activeWordIndex = if (!trackChanged) current.activeWordIndex else 0
        )
        IslandEventBus.updateMusic(newState)

        val nowElapsed = SystemClock.elapsedRealtime()
        val retryOffline = newState.lyricStatus == "offline" && (nowElapsed - lastLyricAttemptMs) > 15_000L
        val shouldFetch = newState.lyrics == null &&
            lyricJob?.isActive != true &&
            (trackChanged || trackKey != lastLyricRequestKey || retryOffline)
        if (shouldFetch) {
            lastLyricRequestKey = trackKey
            lastLyricAttemptMs = nowElapsed
            fetchLyricsAsync(title, artist, newState.durationMs, lastPlatformPayload, trackKey)
        }
    }

    private fun fetchLyricsAsync(
        title: String,
        artist: String,
        durationMs: Long,
        platformPayload: String?,
        trackKey: String
    ) {
        val ctx = appContext
        val source = ctx?.let { Prefs.getLyricSource(it) } ?: Prefs.LYRIC_SRC_LRCLIB
        val romanize = ctx?.let { Prefs.isLyricRomanize(it) } ?: true

        lyricJob?.cancel()
        val curBefore = IslandEventBus.music.value
        if (curBefore.lyricStatus != "searching") {
            IslandEventBus.updateMusic(curBefore.copy(lyricStatus = "searching"))
        }
        lyricJob = scope.launch {
            val synced = try {
                LyricRepository.getLyrics(
                    title = title,
                    artist = artist,
                    durationMs = durationMs,
                    source = source,
                    platformPayload = platformPayload,
                    romanize = romanize,
                    context = ctx
                )
            } catch (_: Throwable) {
                null
            }
            val status = when {
                synced != null -> "found"
                ctx != null && !isNetworkAvailable(ctx) -> "offline"
                else -> "not_found"
            }
            val latest = IslandEventBus.music.value
            if ("${latest.artist.lowercase()}|${latest.title.lowercase()}" == trackKey) {
                val off = ctx?.let { Prefs.getLyricOffsetMs(it) } ?: 0L
                val (lIdx, wIdx) = LyricRepository.resolveIndices(synced, (computeLivePosition(latest) + off).coerceAtLeast(0L))
                IslandEventBus.updateMusic(
                    latest.copy(
                        lyrics = synced,
                        lyricStatus = status,
                        activeLineIndex = lIdx,
                        activeWordIndex = wIdx
                    )
                )
            }
        }
    }

    fun computeLivePosition(state: MusicState): Long {
        if (!state.isPlaying) return state.positionMs
        val elapsed = (SystemClock.elapsedRealtime() - state.positionUpdateElapsedMs).coerceAtLeast(0L)
        return (state.positionMs + (elapsed * state.playbackSpeed).toLong()).coerceAtLeast(0L)
    }

    fun togglePlayPause() {
        val ctl = activeController
        if (ctl != null) {
            val playing = ctl.playbackState?.state == PlaybackState.STATE_PLAYING
            try {
                if (playing) ctl.transportControls.pause() else ctl.transportControls.play()
                return
            } catch (_: Throwable) {}
        }
        try { fallbackPlayAction?.send() } catch (_: Throwable) {}
    }

    fun skipNext() {
        val ctl = activeController
        if (ctl != null) {
            try { ctl.transportControls.skipToNext(); return } catch (_: Throwable) {}
        }
        try { fallbackNextAction?.send() } catch (_: Throwable) {}
    }

    fun skipPrevious() {
        val ctl = activeController
        if (ctl != null) {
            try { ctl.transportControls.skipToPrevious(); return } catch (_: Throwable) {}
        }
        try { fallbackPrevAction?.send() } catch (_: Throwable) {}
    }

    fun ensureMusicServiceRunning(context: Context) {
        if (!Prefs.isMusicServiceEnabled(context)) return
        val intent = Intent(context, MusicService::class.java)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (_: Throwable) {}
    }

    fun testDetection(context: Context): String {
        refresh(context)
        val m = IslandEventBus.music.value
        return if (m.active && m.title.isNotBlank()) {
            val status = if (m.isPlaying) "Sedang memutar" else "Dijeda"
            "$status: ${m.title} — ${m.artist.ifBlank { m.sourceAppName }} (${m.sourceAppName})"
        } else {
            "Belum ada pemutar musik aktif. Putar lagu di Auvalys, Spotify, atau YouTube Music lalu coba lagi."
        }
    }

    private fun resolveAppName(pkg: String): String {
        return when {
            pkg.contains("auvalys", true) -> "Auvalys"
            pkg.contains("spotify", true) -> "Spotify"
            pkg.contains("youtube.music", true) -> "YouTube Music"
            pkg.contains("youtube", true) -> "YouTube"
            pkg.contains("musically", true) || pkg.contains("trill", true) -> "TikTok"
            pkg.contains("joox", true) -> "JOOX"
            pkg.contains("resso", true) -> "Resso"
            pkg.contains("apple", true) -> "Apple Music"
            pkg.contains("deezer", true) -> "Deezer"
            pkg.contains("soundcloud", true) -> "SoundCloud"
            else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap? {
        if (drawable is BitmapDrawable && drawable.bitmap != null) return drawable.bitmap
        val w = drawable.intrinsicWidth.coerceAtLeast(1)
        val h = drawable.intrinsicHeight.coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bmp
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Throwable) {
            true
        }
    }

}
