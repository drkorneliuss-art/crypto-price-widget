package com.shamil.cryptowidget

import android.graphics.Bitmap
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.TypefaceSpan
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
    /** Отступы в пикселях. */
    fun padding(id: Int, l: Int, t: Int, r: Int, b: Int)
}

class RemoteViewsSink(val rv: RemoteViews) : WidgetSink {
    /** Суммарный размер переданных битмапов, байт (для контроля лимита IPC). */
    var bitmapBytes = 0L
        private set

    override fun text(id: Int, s: CharSequence) = rv.setTextViewText(id, s)
    override fun textColor(id: Int, color: Int) = rv.setTextColor(id, color)
    override fun textSizeSp(id: Int, sp: Float) =
        rv.setTextViewTextSize(id, android.util.TypedValue.COMPLEX_UNIT_SP, sp)
    override fun visible(id: Int, visible: Boolean) =
        rv.setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)
    override fun image(id: Int, bmp: Bitmap) {
        bitmapBytes += bmp.byteCount.toLong()
        rv.setImageViewBitmap(id, bmp)
    }
    override fun background(id: Int, resId: Int) = rv.setInt(id, "setBackgroundResource", resId)
    override fun padding(id: Int, l: Int, t: Int, r: Int, b: Int) = rv.setViewPadding(id, l, t, r, b)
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
    override fun padding(id: Int, l: Int, t: Int, r: Int, b: Int) {
        root.findViewById<View>(id)?.setPadding(l, t, r, b)
    }
}

/**
 * Декоратор: применяет выбранный шрифт и размер текста через span'ы
 * (TypefaceSpan и RelativeSizeSpan передаются в RemoteViews без ограничений).
 * Для полей с autoSize размер не меняется — их подгоняет сама разметка.
 */
class StyledSink(
    private val inner: WidgetSink,
    private val family: String?,
    private val scale: Float,
    private val autoSizeIds: Set<Int> = emptySet(),
) : WidgetSink by inner {
    override fun text(id: Int, s: CharSequence) = inner.text(id, styled(id, s))

    internal fun styled(id: Int, s: CharSequence): CharSequence {
        val needFont = family != null
        val needSize = scale != 1f && id !in autoSizeIds
        if ((!needFont && !needSize) || s.isEmpty()) return s
        val sp = SpannableString(s)
        if (needFont) sp.setSpan(TypefaceSpan(family), 0, sp.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
        if (needSize) sp.setSpan(RelativeSizeSpan(scale), 0, sp.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
        return sp
    }
}
