package com.shamil.cryptowidget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader

/** Рисует мини-график (sparkline) в Bitmap: сглаженная линия + мягкая заливка под ней. */
object SparklineRenderer {
    val GREEN = 0xFF2EBD85.toInt()
    val RED = 0xFFF6465D.toInt()

    fun isUp(values: List<Double>): Boolean =
        values.size >= 2 && values.last() >= values.first()

    fun render(
        values: List<Double>, widthPx: Int, heightPx: Int, density: Float,
        upColor: Int = GREEN, downColor: Int = RED, glow: Boolean = false,
    ): Bitmap {
        val w = widthPx.coerceAtLeast(8)
        val h = heightPx.coerceAtLeast(8)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        if (values.size < 2) return bmp
        val canvas = Canvas(bmp)
        val color = if (isUp(values)) upColor else downColor

        val pad = 2.5f * density
        val min = values.min()
        val max = values.max()
        val range = (max - min).let { if (it <= 0.0) 1.0 else it }
        val stepX = (w - 2 * pad) / (values.size - 1)
        val xs = FloatArray(values.size)
        val ys = FloatArray(values.size)
        for (i in values.indices) {
            xs[i] = pad + i * stepX
            val norm = ((values[i] - min) / range).toFloat()
            ys[i] = pad + (1f - norm) * (h - 2 * pad)
        }

        val line = Path()
        line.moveTo(xs[0], ys[0])
        for (i in 1 until values.size) {
            val midX = (xs[i - 1] + xs[i]) / 2f
            line.cubicTo(midX, ys[i - 1], midX, ys[i], xs[i], ys[i])
        }

        val fill = Path(line)
        fill.lineTo(xs.last(), h.toFloat())
        fill.lineTo(xs.first(), h.toFloat())
        fill.close()
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                withAlpha(color, 0x70), withAlpha(color, 0x00),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(fill, fillPaint)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            this.color = color
        }
        if (glow) {
            val glowPaint = Paint(linePaint).apply {
                strokeWidth = 5f * density
                this.color = withAlpha(color, 0x40)
            }
            canvas.drawPath(line, glowPaint)
        }
        canvas.drawPath(line, linePaint)

        // точка последней цены
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        canvas.drawCircle(xs.last(), ys.last(), 2.0f * density, dot)
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = withAlpha(color, 0x55) }
        canvas.drawCircle(xs.last(), ys.last(), 3.6f * density, halo)
        canvas.drawCircle(xs.last(), ys.last(), 2.0f * density, dot)
        return bmp
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
}
