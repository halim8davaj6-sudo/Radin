package com.radin.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import kotlin.math.min

class OrbView(context: Context) : View(context) {
    var mode = "idle"
        set(value) {
            field = value
            invalidate()
        }

    private val dens = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0E3A6B")
    }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * dens
    }
    private val pulse = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * dens
    }
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EAF2FF")
        strokeCap = Paint.Cap.ROUND
    }
    private val box = RectF()

    private fun tint(): Int = when (mode) {
        "speak" -> Color.rgb(93, 255, 176)
        "think" -> Color.rgb(179, 136, 255)
        else -> Color.rgb(39, 240, 234)
    }

    override fun onDraw(canvas: Canvas) {
        val time = SystemClock.uptimeMillis() / 1000f
        val cx = width / 2f
        val cy = height / 2f
        val half = min(width, height) / 2f
        val r = half * 0.72f
        val color = tint()

        if (mode != "idle") {
            for (i in 0..1) {
                val phase = (time * 0.9f + i * 0.5f) % 1f
                pulse.color = color
                pulse.alpha = ((1f - phase) * 160).toInt()
                canvas.drawCircle(cx, cy, r + (half - r) * phase, pulse)
            }
        }
        canvas.drawCircle(cx, cy, r, fill)
        edge.color = color
        canvas.drawCircle(cx, cy, r, edge)

        // آیکون میکروفون
        val w = r * 0.34f
        glyph.style = Paint.Style.FILL
        box.set(cx - w / 2f, cy - r * 0.50f, cx + w / 2f, cy + r * 0.10f)
        canvas.drawRoundRect(box, w / 2f, w / 2f, glyph)
        glyph.style = Paint.Style.STROKE
        glyph.strokeWidth = r * 0.09f
        box.set(cx - r * 0.34f, cy - r * 0.30f, cx + r * 0.34f, cy + r * 0.38f)
        canvas.drawArc(box, 20f, 140f, false, glyph)
        canvas.drawLine(cx, cy + r * 0.38f, cx, cy + r * 0.56f, glyph)
        canvas.drawLine(cx - r * 0.18f, cy + r * 0.56f, cx + r * 0.18f, cy + r * 0.56f, glyph)

        if (mode != "idle") postInvalidateOnAnimation()
    }
}
