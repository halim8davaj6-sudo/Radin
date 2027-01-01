package com.radin.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

class AvatarView(context: Context, private val frames: List<Bitmap>) : View(context) {
    var mode = "idle"
    var blink = false

    private val dens = resources.displayMetrics.density
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * dens
    }
    private val pic = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val box = RectF()

    private fun tint(): Int = when (mode) {
        "speak" -> Color.rgb(93, 255, 176)
        "think" -> Color.rgb(179, 136, 255)
        else -> Color.rgb(39, 240, 234)
    }

    override fun onDraw(canvas: Canvas) {
        val time = SystemClock.uptimeMillis() / 1000f
        val level = when (mode) {
            "listen" -> 0.5f + 0.5f * sin(time * 3f)
            "speak" -> abs(sin(time * 9f) * sin(time * 5.3f))
            "think" -> 0.3f
            else -> 0.15f
        }
        val cx = width / 2f
        val cy = height / 2f
        val base = min(width, height) / 2f
        val color = tint()
        val r = base * (0.80f + 0.12f * level)
        glow.shader = RadialGradient(
            cx, cy, r,
            Color.argb(130, Color.red(color), Color.green(color), Color.blue(color)),
            Color.argb(0, Color.red(color), Color.green(color), Color.blue(color)),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r, glow)

        if (mode == "listen" || mode == "speak") {
            for (i in 0..2) {
                val phase = (time * 0.7f + i / 3f) % 1f
                ring.color = color
                ring.alpha = ((1f - phase) * 150).toInt()
                canvas.drawCircle(cx, cy, base * (0.55f + 0.45f * phase), ring)
            }
        }

        val idx = if (blink) 3 else when (mode) {
            "speak" -> 1
            "think" -> 2
            else -> 0
        }
        val bmp = frames[idx]
        var bw = width * 0.82f
        var bh = bw * bmp.height / bmp.width
        if (bh > height * 0.92f) {
            bh = height * 0.92f
            bw = bh * bmp.width / bmp.height
        }
        val bob = sin(time * 1.6f) * 6f * dens
        val breathe = 1f + 0.012f * sin(time * 2f)
        canvas.save()
        canvas.translate(cx, cy + bob)
        canvas.scale(breathe, breathe)
        box.set(-bw / 2f, -bh / 2f, bw / 2f, bh / 2f)
        canvas.drawBitmap(bmp, null, box, pic)
        canvas.restore()
        postInvalidateOnAnimation()
    }
}
