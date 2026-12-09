package com.shamil.cryptowidget

import android.animation.ValueAnimator
import android.view.animation.DecelerateInterpolator
import android.widget.TextView

/** Плавный переход числа от старого значения к новому. */
class AnimatedNumber(
    private val view: TextView,
    private val formatter: (Double) -> String,
) {
    private var current = Double.NaN
    private var animator: ValueAnimator? = null

    fun set(target: Double, animate: Boolean = true) {
        animator?.cancel()
        if (target.isNaN()) {
            current = Double.NaN
            view.text = formatter(target)
            return
        }
        if (!animate || current.isNaN()) {
            current = target
            view.text = formatter(target)
            return
        }
        val from = current
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 700
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val f = it.animatedValue as Float
                val v = from + (target - from) * f
                current = v
                view.text = formatter(v)
            }
            start()
        }
    }
}
