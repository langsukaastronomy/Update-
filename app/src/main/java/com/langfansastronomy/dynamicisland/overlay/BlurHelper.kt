package com.langfansastronomy.dynamicisland.overlay

import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.View

object BlurHelper {
    fun applyViewBlur(view: View, enabled: Boolean, radiusPx: Float = 24f) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (enabled) {
                    view.setRenderEffect(
                        RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                    )
                } else {
                    view.setRenderEffect(null)
                }
            } catch (_: Throwable) {}
        }
    }

    /** Fallback box blur ringan untuk Android 10-11 (API 29-30) pada bitmap kecil. */
    fun fastBoxBlur(src: Bitmap, radius: Int = 8): Bitmap {
        val w = src.width.coerceAtLeast(1)
        val h = src.height.coerceAtLeast(1)
        val scaledW = (w / 4).coerceAtLeast(8)
        val scaledH = (h / 4).coerceAtLeast(8)
        val small = Bitmap.createScaledBitmap(src, scaledW, scaledH, true)
        val pixels = IntArray(scaledW * scaledH)
        small.getPixels(pixels, 0, scaledW, 0, 0, scaledW, scaledH)
        val temp = IntArray(scaledW * scaledH)
        val r = radius.coerceIn(1, 12)
        val div = r * 2 + 1

        for (y in 0 until scaledH) {
            val row = y * scaledW
            for (x in 0 until scaledW) {
                var sr = 0; var sg = 0; var sb = 0
                for (dx in -r..r) {
                    val c = pixels[row + (x + dx).coerceIn(0, scaledW - 1)]
                    sr += (c shr 16) and 0xFF
                    sg += (c shr 8) and 0xFF
                    sb += c and 0xFF
                }
                temp[row + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
            }
        }

        for (x in 0 until scaledW) {
            for (y in 0 until scaledH) {
                var sr = 0; var sg = 0; var sb = 0
                for (dy in -r..r) {
                    val c = temp[(y + dy).coerceIn(0, scaledH - 1) * scaledW + x]
                    sr += (c shr 16) and 0xFF
                    sg += (c shr 8) and 0xFF
                    sb += c and 0xFF
                }
                pixels[y * scaledW + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
            }
        }

        val out = Bitmap.createBitmap(scaledW, scaledH, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, scaledW, 0, 0, scaledW, scaledH)
        return out
    }
}
