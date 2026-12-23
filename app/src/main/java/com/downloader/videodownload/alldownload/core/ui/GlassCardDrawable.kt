package com.downloader.videodownload.alldownload.core.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Custom Drawable reproducing the Figma glass card/pill specification:
 * - Two fill layers: Radial (20% opacity: #FFFFFF -> #0089FD) and Linear (20% opacity: 65% transparent -> #0089FD)
 * - Inner shadow: X=0, Y=-2dp, Blur=4dp, Color=#0089FD
 * - Inside linear stroke (1dp): 5-stop specular gradient (#A0FEFF -> #1499FD@25% -> #A0FEFF@0% -> #1499FD@25% -> #FFFFFF)
 *
 * Pre-renders into a cached ARGB_8888 Bitmap on bounds change so BlurMaskFilter works identically
 * across all Android versions (API 24+) with zero per-frame allocation.
 */
class GlassCardDrawable(
    context: Context,
    private val cornerRadiusDp: Float = 12f,
    private val isPill: Boolean = false,
    private val strokeWidthDp: Float = 1f,
    private val baseTintColor: Int = 0x40040E24
) : Drawable() {

    private val density = context.resources.displayMetrics.density
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var cachedBitmap: Bitmap? = null

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        rebuildBitmap(bounds.width(), bounds.height())
    }

    private fun rebuildBitmap(width: Int, height: Int) {
        cachedBitmap?.recycle()
        cachedBitmap = null
        if (width <= 0 || height <= 0) return

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val w = width.toFloat()
        val h = height.toFloat()
        val rect = RectF(0f, 0f, w, h)
        val rawRadius = if (isPill) h / 2f else cornerRadiusDp * density
        val radius = rawRadius.coerceAtMost(min(w, h) / 2f)

        val clipPath = Path().apply {
            addRoundRect(rect, radius, radius, Path.Direction.CW)
        }

        canvas.save()
        canvas.clipPath(clipPath)

        // Subtle dark navy glass tint to anchor over #1B1B33 background
        if (baseTintColor != 0) {
            val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseTintColor
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(rect, radius, radius, basePaint)
        }

        // Fill Layer 2 (bottom): Radial subtle icy-white center -> #0089FD edge
        val radialRadius = max(w, h) * 0.55f
        val radialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f,
                h * 0.5f,
                radialRadius,
                intArrayOf(0x1FD9F2FF, 0x330089FD),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, radialPaint)

        // Fill Layer 1 (top): Linear 20% (0..65% transparent -> 100% #0089FD)
        val linearFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                w,
                h,
                intArrayOf(0x00FFFFFF, 0x00FFFFFF, 0x330089FD),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, linearFillPaint)

        // Effect: Inner shadow (X=0, Y=-2dp, Blur=4dp, Color=#0089FD 100%)
        val shadowDy = -2f * density
        val blurRadius = 4f * density
        val pad = blurRadius * 2f + abs(shadowDy) + 4f * density
        val inversePath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(-pad, -pad, w + pad, h + pad, Path.Direction.CW)
            addRoundRect(rect, radius, radius, Path.Direction.CW)
        }
        val innerShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0089FD.toInt()
            style = Paint.Style.FILL
            maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.save()
        canvas.translate(0f, shadowDy)
        canvas.drawPath(inversePath, innerShadowPaint)
        canvas.restore()

        canvas.restore()

        // Stroke: Linear, Inside, Weight 1dp (soft icy cyan-blue at bottom-right instead of harsh white)
        val strokeWidth = strokeWidthDp * density
        val halfStroke = strokeWidth / 2f
        val strokeRect = RectF(halfStroke, halfStroke, w - halfStroke, h - halfStroke)
        val strokeRadius = (radius - halfStroke).coerceAtLeast(0f)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            shader = LinearGradient(
                0f,
                0f,
                w,
                h,
                intArrayOf(
                    0xCCA0FEFF.toInt(),
                    0x4D1499FD,
                    0x00A0FEFF,
                    0x661499FD,
                    0x997ED8FF.toInt()
                ),
                floatArrayOf(0f, 0.25f, 0.50f, 0.75f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(strokeRect, strokeRadius, strokeRadius, strokePaint)

        cachedBitmap = bitmap
    }

    override fun draw(canvas: Canvas) {
        val bmp = cachedBitmap ?: return
        if (!bmp.isRecycled) {
            canvas.drawBitmap(bmp, bounds.left.toFloat(), bounds.top.toFloat(), bitmapPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        bitmapPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        bitmapPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
