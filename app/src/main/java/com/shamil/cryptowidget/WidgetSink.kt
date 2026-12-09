package com.shamil.cryptowidget

import android.graphics.Bitmap
import android.view.View
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView

/** Общий интерфейс для заполнения виджета (RemoteViews) и предпросмотра в приложении (обычные View). */
interface WidgetSink {
    fun text(id: Int, s: CharSequence)
    fun textColor(id: Int, color: Int)
    fun textSizeSp(id: Int, sp: Float)
    fun visible(id: Int, visible: Boolean)
    fun image(id: Int, bmp: Bitmap)
    fun background(id: Int, resId: Int)
}

class RemoteViewsSink(val rv: RemoteViews) : WidgetSink {
    override fun text(id: Int, s: CharSequence) = rv.setTextViewText(id, s)
    override fun textColor(id: Int, color: Int) = rv.setTextColor(id, color)
    override fun textSizeSp(id: Int, sp: Float) =
        rv.setTextViewTextSize(id, android.util.TypedValue.COMPLEX_UNIT_SP, sp)
    override fun visible(id: Int, visible: Boolean) =
        rv.setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)
    override fun image(id: Int, bmp: Bitmap) = rv.setImageViewBitmap(id, bmp)
    override fun background(id: Int, resId: Int) = rv.setInt(id, "setBackgroundResource", resId)
}

class ViewSink(val root: View) : WidgetSink {
    override fun text(id: Int, s: CharSequence) { root.findViewById<TextView>(id)?.text = s }
    override fun textColor(id: Int, color: Int) { root.findViewById<TextView>(id)?.setTextColor(color) }
    override fun textSizeSp(id: Int, sp: Float) { root.findViewById<TextView>(id)?.textSize = sp }
    override fun visible(id: Int, visible: Boolean) {
        root.findViewById<View>(id)?.visibility = if (visible) View.VISIBLE else View.GONE
    }
    override fun image(id: Int, bmp: Bitmap) { root.findViewById<ImageView>(id)?.setImageBitmap(bmp) }
    override fun background(id: Int, resId: Int) {
        val v = root.findViewById<View>(id) ?: return
        if (resId == 0) v.background = null else v.setBackgroundResource(resId)
    }
}
