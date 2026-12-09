package com.shamil.cryptowidget

/**
 * Визуальные стили виджета. У каждого стиля свои варианты разметки (RemoteViews не умеет менять шрифт),
 * свой фон/рамка и оформление «чипов». Данные подставляются общим кодом по одинаковым id.
 */
enum class VisualStyle(
    val id: String,
    val title: String,
    val singleLayout: Int,
    val rowsLayout: Int,
    val fontFamily: String,
    val defaultAccent: Int,
    val cornerDp: Float,
) {
    GLASS("glass", "Жидкое стекло", R.layout.ws_single_glass, R.layout.ws_rows_glass, "sans-serif-medium", 0xFFFF9A4D.toInt(), 24f),
    FLAT("flat", "Плоский минимализм", R.layout.ws_single_flat, R.layout.ws_rows_flat, "sans-serif", 0xFF4C8DFF.toInt(), 20f),
    OUTLINE("outline", "Обводка", R.layout.ws_single_outline, R.layout.ws_rows_outline, "sans-serif-light", 0xFFFFFFFF.toInt(), 22f),
    NEON("neon", "Тёмный неон", R.layout.ws_single_neon, R.layout.ws_rows_neon, "sans-serif-condensed", 0xFF00E5FF.toInt(), 18f),
    TERMINAL("terminal", "Терминал", R.layout.ws_single_terminal, R.layout.ws_rows_terminal, "monospace", 0xFFFFB000.toInt(), 6f),
    GRADIENT("gradient", "Мягкий градиент", R.layout.ws_single_gradient, R.layout.ws_rows_gradient, "sans-serif", 0xFFFF8FB1.toInt(), 28f);

    companion object {
        fun of(id: String?): VisualStyle = entries.firstOrNull { it.id == id } ?: GLASS
    }
}

object VisualStyles {
    const val DEFAULT_ID = "glass"
    fun normalize(id: String?): String = VisualStyle.of(id).id
}
