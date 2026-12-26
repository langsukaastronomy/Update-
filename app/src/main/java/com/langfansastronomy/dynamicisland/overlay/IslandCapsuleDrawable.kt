package com.langfansastronomy.dynamicisland.overlay

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import com.langfansastronomy.dynamicisland.data.Prefs

/**
 * Renderer kapsul Dynamic Island:
 * - Mode Biasa (MODE_CLASSIC): Hitam pekat solid #000000, tepi tegas, tanpa blur.
 * - Mode Liquid Glass (MODE_LIQUID_GLASS): Kaca gelap transparan ala Auvalys/iOS 26 dengan
 *   pantulan cahaya atas, pantulan bawah halus, difusi optik lembut, dan tepi refraksi kaca.
 */
class IslandCapsuleDrawable(
    private val density: Float,
    var mode: Int = Prefs.MODE_LIQUID_GLASS,
    var ambientColor: Int = 0
) : Drawable() {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val leftGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rightGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val topHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val topGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bottomBouncePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF()
    private var radius = 0f

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        updateShaders(bounds)
    }

    fun updateStyle(newMode: Int, newAmbient: Int = 0) {
        mode = newMode
        ambientColor = newAmbient
        if (!bounds.isEmpty) {
            updateShaders(bounds)
        }
        invalidateSelf()
    }

    private fun updateShaders(b: Rect) {
        val strokeW = if (mode == Prefs.MODE_LIQUID_GLASS) 1.25f * density else 0.75f * density
        rimPaint.strokeWidth = strokeW
        topHighlightPaint.strokeWidth = 1.1f * density
        topGlowPaint.strokeWidth = 3.2f * density
        bottomBouncePaint.strokeWidth = 0.9f * density

        rect.set(
            b.left + strokeW / 2f,
            b.top + strokeW / 2f,
            b.right - strokeW / 2f,
            b.bottom - strokeW / 2f
        )
        radius = if (rect.height() <= 46f * density) rect.height() / 2f else minOf(rect.height() / 2f, 32f * density)

        if (mode == Prefs.MODE_CLASSIC) {
            fillPaint.shader = null
            fillPaint.color = Color.BLACK
            rimPaint.shader = null
            rimPaint.color = 0x16FFFFFF
        } else {
            // Inti kaca gelap transparan (sesuai gaya Auvalys Screenshot 3 & 6)
            fillPaint.shader = LinearGradient(
                0f, rect.top, 0f, rect.bottom,
                intArrayOf(0xCC14171C.toInt(), 0xB80B0D10.toInt(), 0xC4101317.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )

            // Difusi cahaya optik lembut di dalam kaca (mengikuti warna sampul lagu atau netral)
            val glowRgb = if (ambientColor != 0) (ambientColor and 0x00FFFFFF) else 0x8BA6B8
            val glowR = maxOf(rect.height() * 0.95f, 44f * density)
            leftGlowPaint.shader = RadialGradient(
                rect.left + rect.width() * 0.22f,
                rect.centerY(),
                glowR,
                intArrayOf((0x34 shl 24) or glowRgb, 0x00000000),
                null,
                Shader.TileMode.CLAMP
            )
            rightGlowPaint.shader = RadialGradient(
                rect.right - rect.width() * 0.18f,
                rect.centerY(),
                glowR * 0.85f,
                intArrayOf(0x22FFFFFF, 0x00000000),
                null,
                Shader.TileMode.CLAMP
            )

            // Pantulan cahaya atas (tipis tajam + glow lembut 30%)
            val hy = rect.top + 1.5f * density
            val hx0 = rect.left + radius * 0.45f
            val hx1 = rect.right - radius * 0.45f
            topHighlightPaint.shader = LinearGradient(
                hx0, hy, hx1, hy,
                intArrayOf(0x00FFFFFF, 0x6BFFFFFF, 0x00FFFFFF),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            topGlowPaint.shader = LinearGradient(
                hx0, hy, hx1, hy,
                intArrayOf(0x00FFFFFF, 0x33FFFFFF, 0x00FFFFFF),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            topGlowPaint.maskFilter = null

            // Pantulan halus di bibir bawah kaca
            val by = rect.bottom - 1.5f * density
            bottomBouncePaint.shader = LinearGradient(
                hx0, by, hx1, by,
                intArrayOf(0x00FFFFFF, 0x28FFFFFF, 0x00FFFFFF),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )

            // Tepi refraksi kaca melengkung
            rimPaint.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(0x66FFFFFF, 0x1EFFFFFF, 0x12FFFFFF, 0x45FFFFFF),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
    }

    override fun draw(canvas: Canvas) {
        if (rect.isEmpty) return
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        if (mode == Prefs.MODE_LIQUID_GLASS) {
            canvas.drawRoundRect(rect, radius, radius, leftGlowPaint)
            canvas.drawRoundRect(rect, radius, radius, rightGlowPaint)

            val hy = rect.top + 1.5f * density
            val hx0 = rect.left + radius * 0.45f
            val hx1 = rect.right - radius * 0.45f
            if (hx1 > hx0) {
                canvas.drawLine(hx0, hy + 0.8f * density, hx1, hy + 0.8f * density, topGlowPaint)
                canvas.drawLine(hx0, hy, hx1, hy, topHighlightPaint)
                val by = rect.bottom - 1.5f * density
                canvas.drawLine(hx0, by, hx1, by, bottomBouncePaint)
            }
        }
        canvas.drawRoundRect(rect, radius, radius, rimPaint)
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = if (mode == Prefs.MODE_CLASSIC) PixelFormat.OPAQUE else PixelFormat.TRANSLUCENT
}
