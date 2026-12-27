package io.github.yumedebug.assistivetouch

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View

/**
 * The floating orb: a translucent dark disc with concentric rings and a
 * bright center dot, drawn from scratch. Reads clearly at small sizes,
 * over light and dark backgrounds alike.
 */
class OrbView(context: Context) : View(context) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

    /** 0..1, dims the orb when idle. Combined with View.alpha by caller. */
    var dimFactor: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f
        if (r <= 0f) return
        val dim = dimFactor

        // Soft shadow so the orb lifts off any background.
        fill.shader = null
        fill.color = Color.argb((70 * dim).toInt(), 0, 0, 0)
        canvas.drawCircle(cx, cy + r * 0.06f, r * 0.94f, fill)

        // Translucent body with a gentle top-left light.
        fill.shader = RadialGradient(
            cx - r * 0.35f, cy - r * 0.4f, r * 1.6f,
            intArrayOf(
                Color.argb((215 * dim).toInt(), 86, 94, 110),
                Color.argb((205 * dim).toInt(), 44, 49, 60),
                Color.argb((200 * dim).toInt(), 26, 29, 37)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r * 0.94f, fill)
        fill.shader = null

        // Outer rim.
        ring.strokeWidth = r * 0.045f
        ring.color = Color.argb((150 * dim).toInt(), 255, 255, 255)
        canvas.drawCircle(cx, cy, r * 0.915f, ring)

        // Middle ring.
        ring.strokeWidth = r * 0.07f
        ring.color = Color.argb((165 * dim).toInt(), 226, 232, 240)
        canvas.drawCircle(cx, cy, r * 0.62f, ring)

        // Inner ring.
        ring.strokeWidth = r * 0.055f
        ring.color = Color.argb((140 * dim).toInt(), 190, 200, 214)
        canvas.drawCircle(cx, cy, r * 0.40f, ring)

        // Center dot.
        dot.shader = RadialGradient(
            cx - r * 0.08f, cy - r * 0.1f, r * 0.34f,
            intArrayOf(
                Color.argb((255 * dim).toInt(), 255, 255, 255),
                Color.argb((235 * dim).toInt(), 203, 213, 225)
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r * 0.21f, dot)
        dot.shader = null
    }
}
