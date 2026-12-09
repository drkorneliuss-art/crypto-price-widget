package com.shamil.cryptowidget

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View

/** Простой график истории PNL: линия, нулевой уровень, заливка. */
class PnlChartView(context: Context) : View(context) {
    var points: List<PnlPoint> = emptyList()
        set(v) { field = v.sortedBy { it.timeMs }; invalidate() }

    private val d = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f * d; strokeJoin = Paint.Join.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val zero = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1f * d; color = 0x66FFFFFF
        pathEffect = DashPathEffect(floatArrayOf(6 * d, 5 * d), 0f)
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAAFFFFFF.toInt(); textSize = 11f * d }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        val pad = 8f * d
        if (points.size < 2) {
            canvas.drawText("Недостаточно данных: снимки сохраняются раз в 15 минут, пока есть открытые позиции", pad, h / 2, label)
            return
        }
        val t0 = points.first().timeMs.toDouble(); val t1 = points.last().timeMs.toDouble()
        var mn = points.minOf { it.usd }; var mx = points.maxOf { it.usd }
        mn = minOf(mn, 0.0); mx = maxOf(mx, 0.0)
        if (mx - mn < 1e-9) { mx += 1; mn -= 1 }
        fun x(t: Long) = (pad + (t - t0) / maxOf(1.0, t1 - t0) * (w - 2 * pad)).toFloat()
        fun y(v: Double) = (pad + (1 - (v - mn) / (mx - mn)) * (h - 2 * pad)).toFloat()
        val up = points.last().usd >= 0
        val c = if (up) 0xFF2EBD85.toInt() else 0xFFF6465D.toInt()
        line.color = c
        val path = Path()
        points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p.timeMs), y(p.usd)) else path.lineTo(x(p.timeMs), y(p.usd)) }
        val area = Path(path)
        val y0 = y(0.0)
        area.lineTo(x(points.last().timeMs), y0); area.lineTo(x(points.first().timeMs), y0); area.close()
        fill.shader = LinearGradient(0f, pad, 0f, h, (c and 0x00FFFFFF) or 0x55000000, c and 0x00FFFFFF, Shader.TileMode.CLAMP)
        canvas.drawPath(area, fill)
        canvas.drawLine(pad, y0, w - pad, y0, zero)
        canvas.drawPath(path, line)
        canvas.drawText(Format.usdSigned(mx), pad, pad + label.textSize, label)
        canvas.drawText(Format.usdSigned(mn), pad, h - pad, label)
    }
}
