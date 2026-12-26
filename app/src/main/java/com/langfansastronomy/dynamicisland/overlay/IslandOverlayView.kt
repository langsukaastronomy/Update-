package com.langfansastronomy.dynamicisland.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.FloatPropertyCompat
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.langfansastronomy.dynamicisland.data.ChargingState
import com.langfansastronomy.dynamicisland.data.IslandUiConfig
import com.langfansastronomy.dynamicisland.data.MusicState
import com.langfansastronomy.dynamicisland.data.NotificationBannerState
import com.langfansastronomy.dynamicisland.data.Prefs
import com.langfansastronomy.dynamicisland.data.TimerState
import com.langfansastronomy.dynamicisland.media.MediaDetector
import kotlin.math.sin

/**
 * View Dynamic Island untuk Overlay sistem (Android 10-15).
 * Mendukung animasi jelly spring, Mode Biasa vs Mode Liquid Glass,
 * notifikasi singkat, pengisian daya, timer, serta Mode Lagu dengan 1 baris lirik aktif sync per kata.
 */
class IslandOverlayView(
    context: Context,
    private val onSizeChangedCallback: (wPx: Int, hPx: Int) -> Unit,
    private val onToggleLyricsCallback: () -> Unit
) : FrameLayout(context) {

    private val d = resources.displayMetrics.density
    private fun dp(v: Int): Int = (v * d).toInt()

    private val capsuleDrawable = IslandCapsuleDrawable(d)
    private var config = IslandUiConfig()
    private var isExpanded = false

    private var currentW = dp(136).toFloat()
    private var currentH = dp(36).toFloat()
    private var lastTargetW = -1f
    private var lastTargetH = -1f

    // Kontainer konten di dalam kapsul
    private val contentHost = FrameLayout(context)

    // Mini views
    private val miniRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(10), 0, dp(10), 0)
    }
    private val miniArt = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        background = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(0xFF22262B.toInt())
        }
        clipToOutline = true
    }
    private val miniTitle = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 12.5f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val miniEq = EqualizerBarsView(context)

    // Expanded Music + Lyrics views (350dp x 180dp)
    private val musicExpanded = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(12))
        visibility = View.GONE
    }
    private val expArt = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(0xFF22262B.toInt())
        }
        clipToOutline = true
    }
    private val expTitle = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 14f
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val expArtist = TextView(context).apply {
        setTextColor(0xB3FFFFFF.toInt())
        textSize = 12f
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val lyricsToggleBtn = TextView(context).apply {
        text = "Lirik"
        textSize = 11f
        setTextColor(Color.WHITE)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setPadding(dp(10), dp(4), dp(10), dp(4))
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onToggleLyricsCallback()
        }
    }
    // 1 baris lirik aktif (tanpa scroll manual)
    private val activeLyricView = TextView(context).apply {
        textSize = 18f
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER_VERTICAL
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
    }
    private val beatWaveView = WaveformView(context).apply {
        visibility = View.GONE
    }
    private val progressBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 1000
        progressTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
        progressBackgroundTintList = android.content.res.ColorStateList.valueOf(0x33FFFFFF)
    }
    private val prevBtn = createControlButton("‹") { MediaDetector.skipPrevious() }
    private val playPauseBtn = createControlButton("❚❚") { MediaDetector.togglePlayPause() }
    private val nextBtn = createControlButton("›") { MediaDetector.skipNext() }

    // Expanded Notification / Charging / Timer view (350dp x 90dp)
    private val compactExpanded = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(12), dp(16), dp(12))
        visibility = View.GONE
    }
    private val notifIcon = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(0xFF22262B.toInt())
        }
        clipToOutline = true
    }
    private val notifTitle = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 14f
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val notifBody = TextView(context).apply {
        setTextColor(0xCCFFFFFF.toInt())
        textSize = 13f
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }

    private var lastRenderedLineIndex = -1
    private var lastMusicState = MusicState()
    private var lastNotifState: NotificationBannerState? = null
    private var lastChargingState: ChargingState? = null
    private var lastTimerState = TimerState()

    private val widthAnim = SpringAnimation(this, object : FloatPropertyCompat<IslandOverlayView>("islandW") {
        override fun getValue(v: IslandOverlayView): Float = v.currentW
        override fun setValue(v: IslandOverlayView, value: Float) {
            v.currentW = value
            v.applyLayoutSize()
        }
    })

    private val heightAnim = SpringAnimation(this, object : FloatPropertyCompat<IslandOverlayView>("islandH") {
        override fun getValue(v: IslandOverlayView): Float = v.currentH
        override fun setValue(v: IslandOverlayView, value: Float) {
            v.currentH = value
            v.applyLayoutSize()
        }
    })

    init {
        background = capsuleDrawable
        clipToOutline = true
        elevation = dp(10).toFloat()

        addView(contentHost, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // Setup mini row
        miniRow.addView(miniArt, LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(8) })
        miniRow.addView(miniTitle, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        miniRow.addView(miniEq, LinearLayout.LayoutParams(dp(22), dp(14)).apply { marginStart = dp(6) })
        contentHost.addView(miniRow, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // Setup expanded music + lyrics
        val topHeader = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topHeader.addView(expArt, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(10) })
        val metaCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        metaCol.addView(expTitle)
        metaCol.addView(expArtist)
        topHeader.addView(metaCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        topHeader.addView(lyricsToggleBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        musicExpanded.addView(topHeader, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val lyricBox = FrameLayout(context).apply {
            setPadding(0, dp(8), 0, dp(6))
        }
        lyricBox.addView(activeLyricView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        lyricBox.addView(beatWaveView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36), Gravity.CENTER_VERTICAL))
        musicExpanded.addView(lyricBox, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val bottomBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        bottomBar.addView(progressBar, LinearLayout.LayoutParams(0, dp(4), 1f).apply { marginEnd = dp(12) })
        bottomBar.addView(prevBtn, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(6) })
        bottomBar.addView(playPauseBtn, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(6) })
        bottomBar.addView(nextBtn, LinearLayout.LayoutParams(dp(34), dp(34)))
        musicExpanded.addView(bottomBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        contentHost.addView(musicExpanded, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // Setup compact expanded (Notification / Charging / Timer)
        compactExpanded.addView(notifIcon, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(12) })
        val textCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        textCol.addView(notifTitle)
        textCol.addView(notifBody)
        compactExpanded.addView(textCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        contentHost.addView(compactExpanded, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            isExpanded = !isExpanded
            updateLayoutAndContent()
        }
    }

    private fun createControlButton(label: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
        }
    }

    private fun resolveFont(name: String, bold: Boolean): Typeface {
        val style = if (bold) Typeface.BOLD else Typeface.NORMAL
        return when (name) {
            "Condensed" -> Typeface.create("sans-serif-condensed", style)
            "Serif" -> Typeface.create(Typeface.SERIF, style)
            "Mono" -> Typeface.create(Typeface.MONOSPACE, style)
            "Casual" -> Typeface.create("casual", style)
            "Cursive" -> Typeface.create("cursive", style)
            "Light" -> Typeface.create("sans-serif-light", style)
            else -> Typeface.create("sans-serif-medium", style)
        }
    }

    fun applyConfig(newConfig: IslandUiConfig) {
        config = newConfig
        val fontName = Prefs.getIslandFont(context)
        miniTitle.typeface = resolveFont(fontName, false)
        expTitle.typeface = resolveFont(fontName, true)
        expArtist.typeface = resolveFont(fontName, false)
        alpha = (Prefs.getGlassOpacity(context) / 100f).coerceIn(0.2f, 1f)
        capsuleDrawable.updateStyle(config.mode, extractAmbientColor(lastMusicState.albumArt))
        styleButtonsForMode()
        updateLayoutAndContent()
    }

    fun updateStates(
        music: MusicState,
        notification: NotificationBannerState?,
        charging: ChargingState?,
        timer: TimerState
    ) {
        val prevPlaying = lastMusicState.active && lastMusicState.isPlaying
        lastMusicState = music
        lastNotifState = notification
        lastChargingState = charging
        lastTimerState = timer

        if (config.mode == Prefs.MODE_LIQUID_GLASS) {
            capsuleDrawable.updateStyle(config.mode, extractAmbientColor(music.albumArt))
        }

        // Jika ada notifikasi baru saat musik tidak memutar, buka otomatis sebentar
        if (notification != null && !prevPlaying) {
            isExpanded = true
        }
        updateLayoutAndContent()
    }

    private fun styleButtonsForMode() {
        val glass = config.mode == Prefs.MODE_LIQUID_GLASS
        val btnFill = if (glass) 0x2EFFFFFF else 0xFF1C1C1E.toInt()
        val btnStroke = if (glass) 0x44FFFFFF else 0x00000000

        listOf(prevBtn, playPauseBtn, nextBtn).forEach { btn ->
            btn.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(btnFill)
                if (glass) setStroke(dp(1), btnStroke)
            }
        }

        lyricsToggleBtn.background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(if (config.lyricsEnabled) (if (glass) 0x44FFFFFF else 0xFF2C2C2E.toInt()) else btnFill)
            if (glass) setStroke(dp(1), btnStroke)
        }
    }

    private fun updateLayoutAndContent() {
        val scale = when (config.size) {
            Prefs.SIZE_SMALL -> 0.94f
            Prefs.SIZE_LARGE -> 1.16f
            else -> 1.04f
        }
        val maxW = (resources.displayMetrics.widthPixels - dp(16)).toFloat().coerceAtLeast(dp(260).toFloat())

        val hasMusic = lastMusicState.active && config.musicServiceEnabled
        val hasNotif = lastNotifState != null
        val hasCharging = lastChargingState?.isCharging == true && !hasMusic && !hasNotif
        val hasTimer = lastTimerState.active && !hasMusic && !hasNotif

        val targetW: Float
        val targetH: Float

        when {
            hasNotif -> {
                targetW = minOf(dp(360).toFloat(), maxW)
                targetH = dp(92).toFloat()
                showCompactExpanded(hasNotif = true, hasCharging = false, hasTimer = false)
            }
            isExpanded && hasMusic -> {
                targetW = minOf(dp(360).toFloat(), maxW)
                targetH = dp(182).toFloat()
                showMusicExpanded()
            }
            isExpanded && (hasCharging || hasTimer) -> {
                targetW = minOf(dp(356).toFloat(), maxW)
                targetH = dp(92).toFloat()
                showCompactExpanded(hasNotif = false, hasCharging = hasCharging, hasTimer = hasTimer)
            }
            isExpanded -> {
                targetW = minOf(dp(356).toFloat(), maxW)
                targetH = dp(92).toFloat()
                showIdleExpanded()
            }
            hasCharging -> {
                targetW = dp(300).toFloat()
                targetH = dp(72).toFloat()
                showCompactExpanded(hasNotif = false, hasCharging = true, hasTimer = false)
            }
            hasMusic -> {
                targetW = minOf((dp(224) * scale), maxW)
                targetH = (dp(38) * scale)
                showMiniMusic()
            }
            hasTimer -> {
                targetW = minOf((dp(196) * scale), maxW)
                targetH = (dp(36) * scale)
                showMiniTimer()
            }
            else -> {
                targetW = minOf((dp(136 + Prefs.getExtraWidthDp(context)) * scale).coerceAtLeast(dp(104).toFloat()), maxW)
                targetH = (dp(36 + Prefs.getExtraHeightDp(context)) * scale).coerceAtLeast(dp(30).toFloat())
                showMiniIdle()
            }
        }

        animateTo(targetW, targetH)
    }

    private fun showMiniIdle() {
        miniRow.visibility = View.GONE
        musicExpanded.visibility = View.GONE
        compactExpanded.visibility = View.GONE
    }

    private fun showMiniMusic() {
        musicExpanded.visibility = View.GONE
        compactExpanded.visibility = View.GONE
        miniRow.visibility = View.VISIBLE
        miniArt.visibility = View.VISIBLE
        miniEq.visibility = View.VISIBLE

        if (lastMusicState.albumArt != null) {
            miniArt.setImageBitmap(lastMusicState.albumArt)
        } else {
            miniArt.setImageResource(android.R.drawable.ic_media_play)
        }
        miniTitle.text = lastMusicState.title
        miniEq.updatePhase(lastMusicState.beatPhase, lastMusicState.isPlaying)
    }

    private fun showMiniTimer() {
        musicExpanded.visibility = View.GONE
        compactExpanded.visibility = View.GONE
        miniRow.visibility = View.VISIBLE
        miniArt.visibility = View.GONE
        miniEq.visibility = View.GONE
        val sec = (lastTimerState.remainingMs / 1000L).coerceAtLeast(0L)
        miniTitle.text = String.format("%s  %02d:%02d", lastTimerState.label, sec / 60, sec % 60)
    }

    private fun showMusicExpanded() {
        miniRow.visibility = View.GONE
        compactExpanded.visibility = View.GONE
        musicExpanded.visibility = View.VISIBLE

        if (lastMusicState.albumArt != null) {
            expArt.setImageBitmap(lastMusicState.albumArt)
        }
        expTitle.text = lastMusicState.title
        expArtist.text = lastMusicState.artist.ifBlank { lastMusicState.sourceAppName }
        playPauseBtn.text = if (lastMusicState.isPlaying) "❚❚" else "▶"
        lyricsToggleBtn.text = if (config.lyricsEnabled) "Lirik ON" else "Lirik OFF"
        styleButtonsForMode()

        val dur = lastMusicState.durationMs.coerceAtLeast(1L)
        val livePos = MediaDetector.computeLivePosition(lastMusicState)
        progressBar.progress = ((livePos.toFloat() / dur.toFloat()) * 1000f).toInt().coerceIn(0, 1000)

        val lyrics = lastMusicState.lyrics
        val lineIdx = lastMusicState.activeLineIndex
        val line = lyrics?.lines?.getOrNull(lineIdx)

        if (!config.lyricsEnabled) {
            activeLyricView.visibility = View.GONE
            beatWaveView.visibility = View.VISIBLE
            beatWaveView.update(lastMusicState.beatPhase, lastMusicState.isPlaying)
        } else if (line == null || line.isInstrumentalBreak) {
            beatWaveView.visibility = View.VISIBLE
            beatWaveView.update(lastMusicState.beatPhase, lastMusicState.isPlaying)
            activeLyricView.visibility = View.VISIBLE
            activeLyricView.alpha = 0.72f
            activeLyricView.text = when {
                lyrics != null -> "♪"
                lastMusicState.lyricStatus == "searching" -> "Mencari lirik..."
                lastMusicState.lyricStatus == "offline" -> "Offline • Kontrol aktif"
                lastMusicState.lyricStatus == "not_found" -> "Lirik tidak ditemukan"
                else -> "♪"
            }
        } else {
            beatWaveView.visibility = View.GONE
            activeLyricView.visibility = View.VISIBLE

            if (lineIdx != lastRenderedLineIndex) {
                lastRenderedLineIndex = lineIdx
                activeLyricView.alpha = 0.25f
                activeLyricView.translationY = dp(8).toFloat()
                activeLyricView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(300L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }

            // Sinkronisasi per kata: kata yang dinyanyikan terang (#FFFFFF), sisanya redup (#70FFFFFF)
            val ssb = SpannableStringBuilder()
            val activeW = lastMusicState.activeWordIndex
            line.words.forEachIndexed { idx, w ->
                val start = ssb.length
                ssb.append(w.text)
                if (idx < line.words.lastIndex) ssb.append(" ")
                val color = if (idx <= activeW) Color.WHITE else 0x70FFFFFF
                ssb.setSpan(ForegroundColorSpan(color), start, start + w.text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            activeLyricView.text = ssb
        }
    }

    private fun showCompactExpanded(hasNotif: Boolean, hasCharging: Boolean, hasTimer: Boolean) {
        miniRow.visibility = View.GONE
        musicExpanded.visibility = View.GONE
        compactExpanded.visibility = View.VISIBLE

        when {
            hasNotif -> {
                val n = lastNotifState!!
                if (n.appIcon != null) notifIcon.setImageDrawable(n.appIcon)
                notifTitle.text = n.title
                notifBody.text = n.text.ifBlank { n.appName }
            }
            hasCharging -> {
                val ch = lastChargingState!!
                notifIcon.setImageResource(android.R.drawable.ic_lock_idle_charging)
                notifTitle.text = "Mengisi Daya • ${ch.level}%"
                notifBody.text = if (ch.watts > 0.5f) String.format("%.1f W Terhubung", ch.watts) else "Pengisian aktif"
            }
            hasTimer -> {
                val sec = (lastTimerState.remainingMs / 1000L).coerceAtLeast(0L)
                notifIcon.setImageResource(android.R.drawable.ic_menu_recent_history)
                notifTitle.text = lastTimerState.label
                notifBody.text = String.format("%02d:%02d tersisa", sec / 60, sec % 60)
            }
        }
    }

    private fun showIdleExpanded() {
        miniRow.visibility = View.GONE
        musicExpanded.visibility = View.GONE
        compactExpanded.visibility = View.VISIBLE
        notifIcon.setImageResource(android.R.drawable.ic_media_play)
        notifTitle.text = "Alat iOS"
        notifBody.text = if (config.mode == Prefs.MODE_LIQUID_GLASS) "Mode Liquid Glass aktif" else "Mode Biasa aktif"
    }

    private fun animateTo(targetW: Float, targetH: Float) {
        if (kotlin.math.abs(targetW - lastTargetW) < 1f && kotlin.math.abs(targetH - lastTargetH) < 1f) {
            return
        }
        val expanding = (targetW * targetH) > (lastTargetW * lastTargetH)
        lastTargetW = targetW
        lastTargetH = targetH
        currentW = targetW
        currentH = targetH

        // Hentikan animasi spring lama agar tidak membanjiri IPC WindowManagerService
        widthAnim.cancel()
        heightAnim.cancel()
        animate().cancel()

        // Resize WindowManager SEKALI saja (tanpa IPC per frame -> respon sentuh instan!)
        onSizeChangedCallback(targetW.toInt().coerceAtLeast(dp(60)), targetH.toInt().coerceAtLeast(dp(24)))

        val isLiquid = config.mode == Prefs.MODE_LIQUID_GLASS
        pivotX = targetW / 2f
        pivotY = 0f
        if (expanding) {
            scaleX = 0.76f
            scaleY = 0.72f
            contentHost.alpha = 0.25f
            animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(if (isLiquid) 240L else 190L)
                .setInterpolator(android.view.animation.OvershootInterpolator(if (isLiquid) 1.05f else 0.7f))
                .start()
            contentHost.animate().alpha(1f).setDuration(160L).start()
        } else {
            scaleX = 1.06f
            scaleY = 1.08f
            animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(160L)
                .setInterpolator(DecelerateInterpolator())
                .start()
            contentHost.alpha = 1f
        }
    }

    private fun applyLayoutSize() {
        onSizeChangedCallback(currentW.toInt().coerceAtLeast(dp(60)), currentH.toInt().coerceAtLeast(dp(24)))
    }

    private fun extractAmbientColor(bmp: Bitmap?): Int {
        if (bmp == null || bmp.isRecycled) return 0
        return try {
            bmp.getPixel(bmp.width / 2, bmp.height / 2)
        } catch (_: Throwable) {
            0
        }
    }

    private class EqualizerBarsView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF30D158.toInt()
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.4f * resources.displayMetrics.density
        }
        private var phase = 0f
        private var playing = false

        fun updatePhase(p: Float, isPlaying: Boolean) {
            phase = p
            playing = isPlaying
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val cy = h / 2f
            val bars = 4
            val step = w / (bars + 1)
            for (i in 0 until bars) {
                val x = step * (i + 1)
                val amp = if (playing) (0.35f + 0.65f * kotlin.math.abs(sin(phase + i * 1.1f))) else 0.25f
                val half = (h * 0.42f) * amp
                canvas.drawLine(x, cy - half, x, cy + half, paint)
            }
        }
    }

    private class WaveformView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 3f * resources.displayMetrics.density
        }
        private var phase = 0f
        private var playing = false

        fun update(p: Float, isPlaying: Boolean) {
            phase = p
            playing = isPlaying
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val cy = h / 2f
            val count = 18
            val step = w / (count + 1)
            for (i in 0 until count) {
                val x = step * (i + 1)
                val amp = if (playing) (0.25f + 0.75f * kotlin.math.abs(sin(phase * 1.3f + i * 0.65f))) else 0.2f
                val half = (h * 0.42f) * amp
                canvas.drawLine(x, cy - half, x, cy + half, paint)
            }
        }
    }
}
