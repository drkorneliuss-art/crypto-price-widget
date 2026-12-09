package com.shamil.cryptowidget

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.View

/** Мини-график для предпросмотра в приложении (тот же рендер, что и в виджете). */
class SparklineView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : View(context, attrs) {
    private var values: List<Double> = emptyList()
    private var bmp: android.graphics.Bitmap? = null

    fun setValues(v: List<Double>) {
        values = v
        bmp = null
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        bmp = null
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0 || values.size < 2) return
        val b = bmp ?: SparklineRenderer.render(values, width, height, resources.displayMetrics.density).also { bmp = it }
        canvas.drawBitmap(b, 0f, 0f, null)
    }
}
