package com.langfansastronomy.dynamicisland.data

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display

data class DeviceSpecs(
    val sdkInt: Int,
    val androidVersionLabel: String,
    val totalRamMb: Long,
    val cpuCores: Int,
    val maxRefreshHz: Int,
    val recommendedTier: Int
)

data class EffectiveEffects(
    val glassBlur: Boolean,
    val glassLens: Boolean,
    val lyricBlur: Boolean,
    val movingCover: Boolean,
    val smoothAnim: Boolean,
    val highRefreshRate: Boolean,
    val imageQuality: Int // 0 = Hemat, 1 = Sedang, 2 = Tinggi
) {
    val activeCount: Int
        get() {
            var c = 0
            if (glassBlur) c++
            if (glassLens) c++
            if (lyricBlur) c++
            if (movingCover) c++
            if (smoothAnim) c++
            if (highRefreshRate) c++
            if (imageQuality > 0) c++
            return c
        }
}

/**
 * Pengelola Mode Performa berbasis spesifikasi perangkat nyata (RAM, Android SDK, CPU, Refresh Rate).
 */
object PerformanceManager {
    const val PERF_AUTO = 0
    const val PERF_LOW = 1       // Hemat
    const val PERF_BALANCED = 2  // Seimbang
    const val PERF_HIGH = 3      // Penuh
    const val PERF_CUSTOM = 4    // Kustom

    fun detectSpecs(context: Context): DeviceSpecs {
        val sdk = Build.VERSION.SDK_INT
        val verLabel = "Android ${Build.VERSION.RELEASE ?: sdk.toString()}"
        val ramMb = try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            mi.totalMem / (1024L * 1024L)
        } catch (_: Throwable) {
            3072L
        }
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val maxHz = try {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
            val modesMax = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && display != null) {
                display.supportedModes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
            } else {
                display?.refreshRate ?: 60f
            }
            modesMax.toInt().coerceAtLeast(60)
        } catch (_: Throwable) {
            60
        }

        val recommended = when {
            sdk < Build.VERSION_CODES.S || ramMb <= 3600L || cores <= 4 -> PERF_LOW
            ramMb <= 6400L -> PERF_BALANCED
            else -> PERF_HIGH
        }

        return DeviceSpecs(
            sdkInt = sdk,
            androidVersionLabel = verLabel,
            totalRamMb = ramMb,
            cpuCores = cores,
            maxRefreshHz = maxHz,
            recommendedTier = recommended
        )
    }

    fun tierLabel(tier: Int): String = when (tier) {
        PERF_LOW -> "Hemat"
        PERF_BALANCED -> "Seimbang"
        PERF_HIGH -> "Penuh"
        PERF_CUSTOM -> "Kustom"
        else -> "Otomatis"
    }

    fun modeDisplayLabel(context: Context): String {
        val mode = Prefs.getPerfMode(context)
        return if (mode == PERF_AUTO) {
            val rec = detectSpecs(context).recommendedTier
            "Otomatis · ${tierLabel(rec)}"
        } else {
            tierLabel(mode)
        }
    }

    fun resolveEffectiveEffects(context: Context): EffectiveEffects {
        val specs = detectSpecs(context)
        val mode = Prefs.getPerfMode(context)
        val targetTier = if (mode == PERF_AUTO) specs.recommendedTier else mode

        val raw = when (targetTier) {
            PERF_LOW -> EffectiveEffects(
                glassBlur = false,
                glassLens = false,
                lyricBlur = false,
                movingCover = false,
                smoothAnim = false,
                highRefreshRate = false,
                imageQuality = 0
            )
            PERF_BALANCED -> EffectiveEffects(
                glassBlur = true,
                glassLens = false,
                lyricBlur = true,
                movingCover = true,
                smoothAnim = true,
                highRefreshRate = false,
                imageQuality = 1
            )
            PERF_HIGH -> EffectiveEffects(
                glassBlur = true,
                glassLens = true,
                lyricBlur = true,
                movingCover = true,
                smoothAnim = true,
                highRefreshRate = true,
                imageQuality = 2
            )
            else -> EffectiveEffects(
                glassBlur = Prefs.isPerfGlassBlur(context),
                glassLens = Prefs.isPerfGlassLens(context),
                lyricBlur = Prefs.isPerfLyricBlur(context),
                movingCover = Prefs.isPerfMovingCover(context),
                smoothAnim = Prefs.isPerfSmoothAnim(context),
                highRefreshRate = Prefs.isPerfHighRefresh(context),
                imageQuality = Prefs.getPerfImageQuality(context)
            )
        }

        // Batasi fitur yang tidak didukung hardware/OS
        val canBlur = specs.sdkInt >= Build.VERSION_CODES.S
        val canLens = specs.sdkInt >= Build.VERSION_CODES.TIRAMISU
        val canHighHz = specs.maxRefreshHz > 65

        return raw.copy(
            glassBlur = raw.glassBlur && canBlur,
            glassLens = raw.glassLens && canLens,
            lyricBlur = raw.lyricBlur && canBlur,
            highRefreshRate = raw.highRefreshRate && canHighHz
        )
    }

    fun copyCurrentToCustomIfNeeded(context: Context) {
        if (Prefs.getPerfMode(context) == PERF_CUSTOM) return
        val eff = resolveEffectiveEffects(context)
        Prefs.setPerfGlassBlur(context, eff.glassBlur)
        Prefs.setPerfGlassLens(context, eff.glassLens)
        Prefs.setPerfLyricBlur(context, eff.lyricBlur)
        Prefs.setPerfMovingCover(context, eff.movingCover)
        Prefs.setPerfSmoothAnim(context, eff.smoothAnim)
        Prefs.setPerfHighRefresh(context, eff.highRefreshRate)
        Prefs.setPerfImageQuality(context, eff.imageQuality)
        Prefs.setPerfMode(context, PERF_CUSTOM)
    }

    fun getEffectiveImageMaxPx(context: Context): Int {
        return when (resolveEffectiveEffects(context).imageQuality) {
            0 -> 96
            1 -> 192
            else -> 320
        }
    }
}
