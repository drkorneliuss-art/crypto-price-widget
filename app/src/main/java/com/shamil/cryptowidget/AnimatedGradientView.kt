package com.shamil.cryptowidget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.sin

/** Анимированный фон из мягких цветных пятен (под «стеклянными» карточками). */
class AnimatedGradientView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f
    private val animator = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
        duration = 24_000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            t = it.animatedValue as Float
            invalidate()
        }
    }

    private data class Blob(val color: Int, val cx: Float, val cy: Float, val r: Float, val speed: Float, val phase: Float)

    private val blobs = listOf(
        Blob(0xFFFF7A2F.toInt(), 0.25f, 0.20f, 0.75f, 1f, 0f),
        Blob(0xFF5B6CFF.toInt(), 0.80f, 0.35f, 0.70f, 0.7f, 2f),
        Blob(0xFF2EBD85.toInt(), 0.35f, 0.80f, 0.65f, 1.3f, 4f),
        Blob(0xFFB44CFF.toInt(), 0.85f, 0.85f, 0.60f, 0.9f, 1f),
    )

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!animator.isStarted) animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(0xFF0B0C12.toInt())
        val w = width.toFloat()
        val h = height.toFloat()
        val base = maxOf(w, h)
        for (b in blobs) {
            val cx = (b.cx + 0.10f * sin(t * b.speed + b.phase)) * w
            val cy = (b.cy + 0.08f * cos(t * b.speed + b.phase)) * h
            val r = b.r * base * 0.6f
            paint.shader = RadialGradient(
                cx, cy, r,
                intArrayOf(withAlpha(b.color, 0xB0), withAlpha(b.color, 0x40), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, r, paint)
        }
    }

    private fun withAlpha(c: Int, a: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
}
