package com.shamil.cryptowidget

/**
 * Шрифты виджета (v1.1.1).
 * RemoteViews не умеет менять Typeface у TextView во время работы, поэтому шрифт
 * передаётся внутри самого текста как TypefaceSpan(семейство) — этот span поддерживается
 * при передаче RemoteViews в лаунчер. Семейства — системные шрифты Android.
 */
data class WidgetFont(val id: String, val title: String, val family: String?)

object WidgetFonts {
    const val STYLE_ID = "style"
    val ALL = listOf(
        WidgetFont(STYLE_ID, "Как в стиле", null),
        WidgetFont("sans", "Обычный", "sans-serif"),
        WidgetFont("light", "Тонкий", "sans-serif-light"),
        WidgetFont("medium", "Полужирный", "sans-serif-medium"),
        WidgetFont("condensed", "Узкий", "sans-serif-condensed"),
        WidgetFont("serif", "С засечками", "serif"),
        WidgetFont("mono", "Моноширинный", "monospace"),
    )

    fun of(id: String?): WidgetFont = ALL.firstOrNull { it.id == id } ?: ALL[0]
    fun normalize(id: String?): String = of(id).id
}

object TextSizes {
    const val DEFAULT = "M"
    val ALL = listOf("S" to "S", "M" to "M", "L" to "L")
    fun normalize(id: String?): String = if (id == "S" || id == "M" || id == "L") id else DEFAULT
    /** Множитель размера текста. */
    fun scale(id: String?): Float = when (id) {
        "S" -> 0.86f
        "L" -> 1.16f
        else -> 1f
    }
}

object Densities {
    const val DEFAULT = "normal"
    val ALL = listOf("compact" to "Компактно", "normal" to "Обычно", "airy" to "Просторно")
    fun normalize(id: String?): String = if (ALL.any { it.first == id }) id!! else DEFAULT

    /** Отступы содержимого (dp): left, top, right, bottom. */
    fun paddingDp(id: String?, single: Boolean): IntArray = when (id) {
        "compact" -> if (single) intArrayOf(7, 4, 7, 3) else intArrayOf(3, 2, 3, 2)
        "airy" -> if (single) intArrayOf(18, 14, 18, 10) else intArrayOf(12, 10, 12, 8)
        else -> if (single) intArrayOf(12, 8, 12, 6) else intArrayOf(6, 5, 6, 4)
    }
}
