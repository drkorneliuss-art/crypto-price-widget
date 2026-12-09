package com.shamil.cryptowidget

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView

/** Небольшой набор элементов интерфейса в стиле приложения (для экранов, собранных в коде). */
class UiKit(private val a: Activity) {
    fun dp(v: Int) = (v * a.resources.displayMetrics.density).toInt()

    /** Корневой экран: градиентный фон + прокрутка + вертикальный столбец. */
    fun screen(): Pair<ScrollView, LinearLayout> {
        val scroll = ScrollView(a)
        scroll.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF141A33.toInt(), 0xFF2A1F3D.toInt(), 0xFF3A1E3C.toInt())
        )
        scroll.isFillViewport = true
        val col = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(32))
        }
        scroll.addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return scroll to col
    }

    fun title(text: String) = TextView(a).apply {
        this.text = text
        textSize = 24f
        setTextColor(Color.WHITE)
        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
    }

    fun body(text: String, size: Float = 13f, alpha: Int = 0xCC) = TextView(a).apply {
        this.text = text
        textSize = size
        setTextColor(Color.argb(alpha, 255, 255, 255))
    }

    fun card(): LinearLayout = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(R.drawable.glass_card_bg)
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .also { it.topMargin = dp(14) }
    }

    fun section(text: String) = TextView(a).apply {
        this.text = text
        textSize = 16f
        setTextColor(Color.WHITE)
        typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
    }

    fun button(text: String, accent: Boolean = false, onClick: (View) -> Unit) = Button(a).apply {
        this.text = text
        isAllCaps = false
        setTextColor(Color.WHITE)
        textSize = 15f
        setBackgroundResource(if (accent) R.drawable.button_accent else R.drawable.button_glass)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).also { it.topMargin = dp(10) }
        setOnClickListener(onClick)
    }

    fun input(hint: String, numeric: Boolean = false) = EditText(a).apply {
        this.hint = hint
        setHintTextColor(0x80FFFFFF.toInt())
        setTextColor(Color.WHITE)
        textSize = 15f
        setBackgroundResource(R.drawable.input_bg)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        if (numeric) inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        isSingleLine = true
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .also { it.topMargin = dp(8) }
    }

    /** Сегментированный переключатель. */
    fun segment(options: List<String>, checked: Int, onChange: (Int) -> Unit): RadioGroup {
        val g = RadioGroup(a).apply {
            orientation = RadioGroup.HORIZONTAL
            setBackgroundResource(R.drawable.segment_group_bg)
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .also { it.topMargin = dp(8) }
        }
        options.forEachIndexed { i, label ->
            val rb = RadioButton(a).apply {
                id = View.generateViewId()
                text = label
                buttonDrawable = null
                setBackgroundResource(R.drawable.segment_bg)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                textSize = 13f
                setPadding(dp(2), 0, dp(2), 0)
            }
            g.addView(rb, RadioGroup.LayoutParams(0, dp(38), 1f))
            if (i == checked) rb.isChecked = true
        }
        g.setOnCheckedChangeListener { grp, id ->
            val idx = (0 until grp.childCount).firstOrNull { grp.getChildAt(it).id == id } ?: return@setOnCheckedChangeListener
            onChange(idx)
        }
        return g
    }

    /** Чип выбора (как в настройке виджета). */
    fun chip(text: String, onClick: (View) -> Unit) = TextView(a).apply {
        this.text = text
        textSize = 13f
        setTextColor(Color.WHITE)
        setPadding(dp(12), dp(7), dp(12), dp(7))
        setBackgroundResource(R.drawable.chip_choice)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .also { it.rightMargin = dp(6) }
        setOnClickListener(onClick)
    }
}
