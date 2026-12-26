package com.langfansastronomy.dynamicisland.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build

object Prefs {
    private const val PREF_NAME = "dynamic_island_prefs"

    const val MODE_CLASSIC = 0      // Mode Biasa
    const val MODE_LIQUID_GLASS = 1 // Mode Liquid Glass

    const val SIZE_SMALL = 0
    const val SIZE_MEDIUM = 1
    const val SIZE_LARGE = 2

    const val POS_LEFT = 0
    const val POS_CENTER = 1
    const val POS_RIGHT = 2

    const val NOTIF_ISLAND_ONLY = 0
    const val NOTIF_SYSTEM_ONLY = 1

    const val STYLE_BLACK = 0
    const val STYLE_WHITE = 1
    const val STYLE_AUTO = 2
    const val STYLE_GLASS_BLUR = 3
    const val STYLE_GLASS_CLEAR = 4
    const val STYLE_COLOR_COVER = 5
    const val STYLE_COLOR_GRADIENT = 6

    const val LYRIC_SRC_AUTO = "auto"
    const val LYRIC_SRC_PLAYER = "player"
    const val LYRIC_SRC_LRCLIB = "lrclib"
    const val LYRIC_SRC_NETEASE = "netease"
    const val LYRIC_SRC_LYRICSOVH = "lyricsovh"

    private fun sp(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getIslandMode(context: Context): Int =
        sp(context).getInt("island_mode", MODE_LIQUID_GLASS)

    fun setIslandMode(context: Context, mode: Int) {
        sp(context).edit().putInt("island_mode", mode).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun getIslandStylePreset(context: Context): Int =
        sp(context).getInt("island_style_preset", STYLE_GLASS_BLUR)

    fun setIslandStylePreset(context: Context, preset: Int) {
        sp(context).edit().putInt("island_style_preset", preset).apply()
        val mappedMode = if (preset == STYLE_BLACK || preset == STYLE_WHITE || preset == STYLE_AUTO) {
            MODE_CLASSIC
        } else {
            MODE_LIQUID_GLASS
        }
        sp(context).edit().putInt("island_mode", mappedMode).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun getReadyTheme(context: Context): Int =
        sp(context).getInt("island_ready_theme", 2)

    fun setReadyTheme(context: Context, idx: Int) {
        sp(context).edit().putInt("island_ready_theme", idx).apply()
        val preset = when (idx) {
            0 -> STYLE_BLACK
            1 -> STYLE_WHITE
            2 -> STYLE_GLASS_BLUR
            3 -> STYLE_GLASS_CLEAR
            else -> STYLE_COLOR_GRADIENT
        }
        setIslandStylePreset(context, preset)
    }

    fun getCoverShape(context: Context): String =
        sp(context).getString("cover_shape", "Kotak") ?: "Kotak"

    fun setCoverShape(context: Context, shape: String) {
        sp(context).edit().putString("cover_shape", shape).apply()
    }

    fun getTouchAction(context: Context): String =
        sp(context).getString("touch_action", "Buka kartu") ?: "Buka kartu"

    fun setTouchAction(context: Context, action: String) {
        sp(context).edit().putString("touch_action", action).apply()
    }

    fun resetDynamicIsland(context: Context) {
        sp(context).edit()
            .putInt("island_mode", MODE_LIQUID_GLASS)
            .putInt("island_style_preset", STYLE_GLASS_BLUR)
            .putInt("island_ready_theme", 2)
            .putInt("island_size", SIZE_MEDIUM)
            .putInt("island_position", POS_CENTER)
            .putString("cover_shape", "Kotak")
            .putString("touch_action", "Buka kartu")
            .apply()
        IslandEventBus.refreshConfig(context)
    }

    fun isLowRamOrAndroid10(context: Context): Boolean {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) return true
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            am.isLowRamDevice || mi.totalMem <= 3_500_000_000L
        } catch (_: Throwable) {
            false
        }
    }

    fun isLowRamPromptShown(context: Context): Boolean =
        sp(context).getBoolean("low_ram_prompt_shown", false)

    fun setLowRamPromptShown(context: Context, shown: Boolean) {
        sp(context).edit().putBoolean("low_ram_prompt_shown", shown).apply()
    }

    fun isOverlayEnabled(context: Context): Boolean =
        sp(context).getBoolean("overlay_enabled", true)

    fun setOverlayEnabled(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean("overlay_enabled", enabled).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun getIslandSize(context: Context): Int =
        sp(context).getInt("island_size", SIZE_MEDIUM)

    fun setIslandSize(context: Context, size: Int) {
        sp(context).edit().putInt("island_size", size).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun getIslandPosition(context: Context): Int =
        sp(context).getInt("island_position", POS_CENTER)

    fun setIslandPosition(context: Context, pos: Int) {
        sp(context).edit().putInt("island_position", pos).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun isDarkTheme(context: Context): Boolean =
        sp(context).getBoolean("dark_theme", true)

    fun setDarkTheme(context: Context, dark: Boolean) {
        sp(context).edit().putBoolean("dark_theme", dark).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun getNotifMode(context: Context): Int =
        sp(context).getInt("notif_mode", NOTIF_ISLAND_ONLY)

    fun setNotifMode(context: Context, mode: Int) {
        sp(context).edit().putInt("notif_mode", mode).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun isHideNotifContent(context: Context): Boolean =
        sp(context).getBoolean("hide_notif_content", false)

    fun setHideNotifContent(context: Context, hide: Boolean) {
        sp(context).edit().putBoolean("hide_notif_content", hide).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun isAllowAllApps(context: Context): Boolean =
        sp(context).getBoolean("allow_all_apps", true)

    fun setAllowAllApps(context: Context, allowAll: Boolean) {
        sp(context).edit().putBoolean("allow_all_apps", allowAll).apply()
    }

    fun getAllowedPackages(context: Context): Set<String> =
        sp(context).getStringSet("allowed_packages", emptySet()) ?: emptySet()

    fun setAllowedPackages(context: Context, pkgs: Set<String>) {
        sp(context).edit().putStringSet("allowed_packages", HashSet(pkgs)).apply()
    }

    fun isPackageAllowed(context: Context, pkg: String): Boolean {
        if (isAllowAllApps(context)) return true
        return getAllowedPackages(context).contains(pkg)
    }

    fun isMusicServiceEnabled(context: Context): Boolean =
        sp(context).getBoolean("music_service_enabled", true)

    fun setMusicServiceEnabled(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean("music_service_enabled", enabled).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun isLyricsEnabled(context: Context): Boolean =
        sp(context).getBoolean("lyrics_enabled", true)

    fun setLyricsEnabled(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean("lyrics_enabled", enabled).apply()
        IslandEventBus.refreshConfig(context)
    }

    // ---- Sumber & Pengaturan Lirik ----
    fun getLyricSource(context: Context): String =
        sp(context).getString("lyric_source", LYRIC_SRC_LRCLIB) ?: LYRIC_SRC_LRCLIB

    fun setLyricSource(context: Context, src: String) {
        sp(context).edit().putString("lyric_source", src).apply()
    }

    fun getLyricAlign(context: Context): Int = sp(context).getInt("lyric_align", 0)
    fun setLyricAlign(context: Context, v: Int) = sp(context).edit().putInt("lyric_align", v).apply()

    fun isLyricDuetSplit(context: Context): Boolean = sp(context).getBoolean("lyric_duet_split", true)
    fun setLyricDuetSplit(context: Context, v: Boolean) = sp(context).edit().putBoolean("lyric_duet_split", v).apply()

    fun getLyricFontScale(context: Context): Float = sp(context).getFloat("lyric_font_scale", 1.0f)
    fun setLyricFontScale(context: Context, v: Float) = sp(context).edit().putFloat("lyric_font_scale", v).apply()

    fun getLyricSpacing(context: Context): Int = sp(context).getInt("lyric_spacing", 1)
    fun setLyricSpacing(context: Context, v: Int) = sp(context).edit().putInt("lyric_spacing", v).apply()

    fun isLyricFollowLine(context: Context): Boolean = sp(context).getBoolean("lyric_follow", true)
    fun setLyricFollowLine(context: Context, v: Boolean) = sp(context).edit().putBoolean("lyric_follow", v).apply()

    fun isLyricDimOthers(context: Context): Boolean = sp(context).getBoolean("lyric_dim_others", true)
    fun setLyricDimOthers(context: Context, v: Boolean) = sp(context).edit().putBoolean("lyric_dim_others", v).apply()

    fun isLyricDotsOnPause(context: Context): Boolean = sp(context).getBoolean("lyric_dots_pause", true)
    fun setLyricDotsOnPause(context: Context, v: Boolean) = sp(context).edit().putBoolean("lyric_dots_pause", v).apply()

    fun isLyricTapToSeek(context: Context): Boolean = sp(context).getBoolean("lyric_tap_seek", true)
    fun setLyricTapToSeek(context: Context, v: Boolean) = sp(context).edit().putBoolean("lyric_tap_seek", v).apply()

    fun isLyricFullScreen(context: Context): Boolean = sp(context).getBoolean("lyric_fullscreen", true)
    fun setLyricFullScreen(context: Context, v: Boolean) = sp(context).edit().putBoolean("lyric_fullscreen", v).apply()

    fun getLyricLanguage(context: Context): String = sp(context).getString("lyric_lang", "Indonesia") ?: "Indonesia"
    fun setLyricLanguage(context: Context, v: String) = sp(context).edit().putString("lyric_lang", v).apply()

    fun isLyricRomanize(context: Context): Boolean = sp(context).getBoolean("lyric_romanize", true)
    fun setLyricRomanize(context: Context, v: Boolean) = sp(context).edit().putBoolean("lyric_romanize", v).apply()

    fun isLyricTranslate(context: Context): Boolean = sp(context).getBoolean("lyric_translate", false)
    fun setLyricTranslate(context: Context, v: Boolean) = sp(context).edit().putBoolean("lyric_translate", v).apply()

    fun getLyricOnCoverMode(context: Context): String = sp(context).getString("lyric_cover_mode", "Baris sekarang") ?: "Baris sekarang"
    fun setLyricOnCoverMode(context: Context, v: String) = sp(context).edit().putString("lyric_cover_mode", v).apply()

    fun isLyricLockScreen(context: Context): Boolean = sp(context).getBoolean("lyric_lockscreen", false)
    fun setLyricLockScreen(context: Context, v: Boolean) = sp(context).edit().putBoolean("lyric_lockscreen", v).apply()

    fun isAutoUpdateEnabled(context: Context): Boolean =
        sp(context).getBoolean("auto_update_enabled", false)

    fun setAutoUpdateEnabled(context: Context, enabled: Boolean) {
        sp(context).edit().putBoolean("auto_update_enabled", enabled).apply()
    }

    fun isOverlayRationaleDismissed(context: Context): Boolean =
        sp(context).getBoolean("overlay_rationale_dismissed", false)

    fun setOverlayRationaleDismissed(context: Context, dismissed: Boolean) {
        sp(context).edit().putBoolean("overlay_rationale_dismissed", dismissed).apply()
    }

    // ---- Cache / Data ----
    fun isCacheLyricsEnabled(context: Context): Boolean =
        sp(context).getBoolean("cache_lyrics_enabled", true)

    fun setCacheLyricsEnabled(context: Context, enabled: Boolean) =
        sp(context).edit().putBoolean("cache_lyrics_enabled", enabled).apply()

    fun getLyricsCacheLimitMb(context: Context): Int =
        sp(context).getInt("cache_lyrics_limit_mb", 50)

    fun setLyricsCacheLimitMb(context: Context, mb: Int) =
        sp(context).edit().putInt("cache_lyrics_limit_mb", mb.coerceIn(10, 200)).apply()

    fun getArtCacheLimitMb(context: Context): Int =
        sp(context).getInt("cache_art_limit_mb", 100)

    fun setArtCacheLimitMb(context: Context, mb: Int) =
        sp(context).edit().putInt("cache_art_limit_mb", mb.coerceIn(10, 300)).apply()

    // ---- Mode Performa ----
    fun getPerfMode(context: Context): Int =
        sp(context).getInt("perf_mode", PerformanceManager.PERF_AUTO)

    fun setPerfMode(context: Context, mode: Int) {
        sp(context).edit().putInt("perf_mode", mode).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun isPerfGlassBlur(context: Context): Boolean = sp(context).getBoolean("perf_glass_blur", true)
    fun setPerfGlassBlur(context: Context, v: Boolean) {
        sp(context).edit().putBoolean("perf_glass_blur", v).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun isPerfGlassLens(context: Context): Boolean = sp(context).getBoolean("perf_glass_lens", true)
    fun setPerfGlassLens(context: Context, v: Boolean) {
        sp(context).edit().putBoolean("perf_glass_lens", v).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun isPerfLyricBlur(context: Context): Boolean = sp(context).getBoolean("perf_lyric_blur", true)
    fun setPerfLyricBlur(context: Context, v: Boolean) {
        sp(context).edit().putBoolean("perf_lyric_blur", v).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun isPerfMovingCover(context: Context): Boolean = sp(context).getBoolean("perf_moving_cover", true)
    fun setPerfMovingCover(context: Context, v: Boolean) {
        sp(context).edit().putBoolean("perf_moving_cover", v).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun isPerfSmoothAnim(context: Context): Boolean = sp(context).getBoolean("perf_smooth_anim", true)
    fun setPerfSmoothAnim(context: Context, v: Boolean) {
        sp(context).edit().putBoolean("perf_smooth_anim", v).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun isPerfHighRefresh(context: Context): Boolean = sp(context).getBoolean("perf_high_refresh", false)
    fun setPerfHighRefresh(context: Context, v: Boolean) {
        sp(context).edit().putBoolean("perf_high_refresh", v).apply()
        IslandEventBus.refreshConfig(context)
    }

    fun getPerfImageQuality(context: Context): Int = sp(context).getInt("perf_image_quality", 1)
    fun setPerfImageQuality(context: Context, v: Int) {
        sp(context).edit().putInt("perf_image_quality", v.coerceIn(0, 2)).apply()
        IslandEventBus.refreshConfig(context)
    }

    // ---- Rekam Layar / Video ----
    fun recMic(context: Context): Boolean = sp(context).getBoolean("rec_mic", false)
    fun setRecMic(context: Context, v: Boolean) = sp(context).edit().putBoolean("rec_mic", v).apply()
    fun recQuality(context: Context): Int = sp(context).getInt("rec_quality", 1)
    fun setRecQuality(context: Context, v: Int) = sp(context).edit().putInt("rec_quality", v.coerceIn(0, 2)).apply()

    // ---- Aktivitas & Pintasan ----
    fun isActMusicEnabled(context: Context): Boolean = sp(context).getBoolean("act_music", true)
    fun setActMusicEnabled(context: Context, v: Boolean) = sp(context).edit().putBoolean("act_music", v).apply()

    fun isActChargingEnabled(context: Context): Boolean = sp(context).getBoolean("act_charging", true)
    fun setActChargingEnabled(context: Context, v: Boolean) = sp(context).edit().putBoolean("act_charging", v).apply()

    fun isActRecEnabled(context: Context): Boolean = sp(context).getBoolean("act_rec", true)
    fun setActRecEnabled(context: Context, v: Boolean) = sp(context).edit().putBoolean("act_rec", v).apply()

    fun isActTorchEnabled(context: Context): Boolean = sp(context).getBoolean("act_torch", true)
    fun setActTorchEnabled(context: Context, v: Boolean) = sp(context).edit().putBoolean("act_torch", v).apply()

    fun isRingStatusEnabled(context: Context): Boolean = sp(context).getBoolean("act_ring", true)
    fun setRingStatusEnabled(context: Context, v: Boolean) = sp(context).edit().putBoolean("act_ring", v).apply()

    fun isBtConnectedPill(context: Context): Boolean = sp(context).getBoolean("act_bt_conn", true)
    fun setBtConnectedPill(context: Context, v: Boolean) = sp(context).edit().putBoolean("act_bt_conn", v).apply()

    fun isSysTogglePill(context: Context): Boolean = sp(context).getBoolean("act_sys_pill", true)
    fun setSysTogglePill(context: Context, v: Boolean) = sp(context).edit().putBoolean("act_sys_pill", v).apply()

    fun isUnlockCheckEnabled(context: Context): Boolean = sp(context).getBoolean("act_unlock_check", false)
    fun setUnlockCheckEnabled(context: Context, v: Boolean) = sp(context).edit().putBoolean("act_unlock_check", v).apply()

    fun isTorchAutoOff(context: Context): Boolean = sp(context).getBoolean("act_torch_auto", true)
    fun setTorchAutoOff(context: Context, v: Boolean) = sp(context).edit().putBoolean("act_torch_auto", v).apply()

    fun isDndShortcut(context: Context): Boolean = sp(context).getBoolean("pintasan_dnd", true)
    fun setDndShortcut(context: Context, v: Boolean) = sp(context).edit().putBoolean("pintasan_dnd", v).apply()

    fun isHapticFeedback(context: Context): Boolean = sp(context).getBoolean("pintasan_haptic", true)
    fun setHapticFeedback(context: Context, v: Boolean) = sp(context).edit().putBoolean("pintasan_haptic", v).apply()

    // ---- Material Cair, Geometri & Kamera ----
    fun getRefraction(context: Context): Int = sp(context).getInt("mat_refraction", 44)
    fun setRefraction(context: Context, v: Int) { sp(context).edit().putInt("mat_refraction", v.coerceIn(0, 100)).apply(); IslandEventBus.refreshConfig(context) }

    fun getSurfaceTension(context: Context): Int = sp(context).getInt("mat_tension", 50)
    fun setSurfaceTension(context: Context, v: Int) { sp(context).edit().putInt("mat_tension", v.coerceIn(0, 100)).apply(); IslandEventBus.refreshConfig(context) }

    fun getGlassOpacity(context: Context): Int = sp(context).getInt("mat_opacity", 100)
    fun setGlassOpacity(context: Context, v: Int) { sp(context).edit().putInt("mat_opacity", v.coerceIn(20, 100)).apply(); IslandEventBus.refreshConfig(context) }

    fun getBorderWidthTenths(context: Context): Int = sp(context).getInt("mat_border", 2)
    fun setBorderWidthTenths(context: Context, v: Int) { sp(context).edit().putInt("mat_border", v.coerceIn(0, 20)).apply(); IslandEventBus.refreshConfig(context) }

    fun getOffsetYDp(context: Context): Int = sp(context).getInt("geo_y", 0)
    fun setOffsetYDp(context: Context, v: Int) { sp(context).edit().putInt("geo_y", v.coerceIn(-40, 60)).apply(); IslandEventBus.refreshConfig(context) }

    fun getOffsetXDp(context: Context): Int = sp(context).getInt("geo_x", 0)
    fun setOffsetXDp(context: Context, v: Int) { sp(context).edit().putInt("geo_x", v.coerceIn(-60, 60)).apply(); IslandEventBus.refreshConfig(context) }

    fun getExtraWidthDp(context: Context): Int = sp(context).getInt("geo_w", 0)
    fun setExtraWidthDp(context: Context, v: Int) { sp(context).edit().putInt("geo_w", v.coerceIn(-40, 80)).apply(); IslandEventBus.refreshConfig(context) }

    fun getExtraHeightDp(context: Context): Int = sp(context).getInt("geo_h", 0)
    fun setExtraHeightDp(context: Context, v: Int) { sp(context).edit().putInt("geo_h", v.coerceIn(-10, 40)).apply(); IslandEventBus.refreshConfig(context) }

    fun getCompactWidthDp(context: Context): Int = sp(context).getInt("geo_compact_w", 0)
    fun setCompactWidthDp(context: Context, v: Int) { sp(context).edit().putInt("geo_compact_w", v.coerceIn(-20, 60)).apply(); IslandEventBus.refreshConfig(context) }

    fun getCamShape(context: Context): Int = sp(context).getInt("cam_shape", 0) // 0 Otomatis, 1 Punchhole, 2 Teardrop
    fun setCamShape(context: Context, v: Int) { sp(context).edit().putInt("cam_shape", v.coerceIn(0, 2)).apply(); IslandEventBus.refreshConfig(context) }

    fun resetGeometry(context: Context) {
        sp(context).edit()
            .putInt("geo_y", 0).putInt("geo_x", 0)
            .putInt("geo_w", 0).putInt("geo_h", 0)
            .putInt("geo_compact_w", 0).putInt("cam_shape", 0)
            .apply()
        IslandEventBus.refreshConfig(context)
    }

    // ---- Animasi ----
    fun getAnimPreset(context: Context): Int = sp(context).getInt("anim_preset", 0) // 0 iOS, 1 Bawaan, 2 Membal, 3 Lambat
    fun setAnimPreset(context: Context, v: Int) {
        val (dw, dh, sw, sh) = when (v) {
            1 -> listOf(85, 85, 420, 420)
            2 -> listOf(52, 48, 320, 280)
            3 -> listOf(78, 75, 190, 170)
            else -> listOf(70, 64, 380, 300)
        }
        sp(context).edit()
            .putInt("anim_preset", v)
            .putInt("anim_damp_w", dw).putInt("anim_damp_h", dh)
            .putInt("anim_stiff_w", sw).putInt("anim_stiff_h", sh)
            .apply()
    }

    fun getDampW(context: Context): Int = sp(context).getInt("anim_damp_w", 70)
    fun setDampW(context: Context, v: Int) = sp(context).edit().putInt("anim_damp_w", v.coerceIn(25, 100)).apply()
    fun getDampH(context: Context): Int = sp(context).getInt("anim_damp_h", 64)
    fun setDampH(context: Context, v: Int) = sp(context).edit().putInt("anim_damp_h", v.coerceIn(25, 100)).apply()
    fun getStiffW(context: Context): Int = sp(context).getInt("anim_stiff_w", 380)
    fun setStiffW(context: Context, v: Int) = sp(context).edit().putInt("anim_stiff_w", v.coerceIn(100, 800)).apply()
    fun getStiffH(context: Context): Int = sp(context).getInt("anim_stiff_h", 300)
    fun setStiffH(context: Context, v: Int) = sp(context).edit().putInt("anim_stiff_h", v.coerceIn(100, 800)).apply()
    fun getInitVel(context: Context): Int = sp(context).getInt("anim_init_vel", 0)
    fun setInitVel(context: Context, v: Int) = sp(context).edit().putInt("anim_init_vel", v.coerceIn(0, 100)).apply()
    fun getHeightDelayMs(context: Context): Int = sp(context).getInt("anim_height_delay", 0)
    fun setHeightDelayMs(context: Context, v: Int) = sp(context).edit().putInt("anim_height_delay", v.coerceIn(0, 200)).apply()

    // ---- Tampilan (Refresh Rate, Multitasking, Font) ----
    fun getTargetRefreshHz(context: Context): Int = sp(context).getInt("disp_refresh_hz", 0) // 0 Otomatis, 60, 90, 120, 165
    fun setTargetRefreshHz(context: Context, v: Int) = sp(context).edit().putInt("disp_refresh_hz", v).apply()

    fun getMultiMode(context: Context): Int = sp(context).getInt("disp_multi_mode", 0) // 0 Lingkaran, 1 Kartu
    fun setMultiMode(context: Context, v: Int) = sp(context).edit().putInt("disp_multi_mode", v).apply()

    fun getBubbleShape(context: Context): Int = sp(context).getInt("disp_bubble_shape", 0) // 0 Lingkaran, 1 Squircle, 2 Adaptif, 3 Kustom
    fun setBubbleShape(context: Context, v: Int) = sp(context).edit().putInt("disp_bubble_shape", v).apply()

    fun getBubbleWidthDp(context: Context): Int = sp(context).getInt("disp_bubble_w", 44)
    fun setBubbleWidthDp(context: Context, v: Int) = sp(context).edit().putInt("disp_bubble_w", v.coerceIn(28, 72)).apply()

    fun getBubbleCornerDp(context: Context): Int = sp(context).getInt("disp_bubble_r", 16)
    fun setBubbleCornerDp(context: Context, v: Int) = sp(context).edit().putInt("disp_bubble_r", v.coerceIn(4, 32)).apply()

    fun getIslandFont(context: Context): String = sp(context).getString("disp_island_font", "Default") ?: "Default"
    fun setIslandFont(context: Context, v: String) { sp(context).edit().putString("disp_island_font", v).apply(); IslandEventBus.refreshConfig(context) }

    fun exportConfigJson(context: Context): String {
        val obj = org.json.JSONObject()
        sp(context).all.forEach { (k, v) ->
            if (v is Boolean || v is Int || v is Long || v is Float || v is String) {
                obj.put(k, v)
            }
        }
        return obj.toString()
    }

    fun importConfigJson(context: Context, raw: String): Boolean {
        return try {
            val obj = org.json.JSONObject(raw)
            val ed = sp(context).edit()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                when (val v = obj.get(k)) {
                    is Boolean -> ed.putBoolean(k, v)
                    is Int -> ed.putInt(k, v)
                    is Double -> ed.putFloat(k, v.toFloat())
                    is String -> ed.putString(k, v)
                }
            }
            ed.apply()
            IslandEventBus.refreshConfig(context)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun getLyricOffsetMs(context: Context): Long =
        sp(context).getLong("lyric_offset_ms", 0L)

    fun setLyricOffsetMs(context: Context, offsetMs: Long) {
        sp(context).edit().putLong("lyric_offset_ms", offsetMs.coerceIn(-5000L, 5000L)).apply()
    }

}
