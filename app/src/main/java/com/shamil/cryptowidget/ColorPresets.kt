package com.shamil.cryptowidget

/** Цветовые пресеты фона виджета. [tint] — оттенок стекла, [accent] — акцент (бейджи, нейтральные элементы). */
data class ColorPreset(val id: String, val title: String, val tint: Int, val accent: Int)

object ColorPresets {
    const val DEFAULT_ID = "graphite"
    const val CUSTOM_ID = "custom"
    const val AUTO_ID = "auto"

    val ALL: List<ColorPreset> = listOf(
        ColorPreset("graphite", "Графит", 0xFF1C1E24.toInt(), 0xFFFF9A4D.toInt()),
        ColorPreset("midnight", "Полночь", 0xFF0E1A3A.toInt(), 0xFF6C8CFF.toInt()),
        ColorPreset("purple", "Фиолетовый", 0xFF2E1A4D.toInt(), 0xFFC08CFF.toInt()),
        ColorPreset("teal", "Бирюза", 0xFF0B3333.toInt(), 0xFF4DD6C8.toInt()),
        ColorPreset("gold", "Тёплое золото", 0xFF4A3812.toInt(), 0xFFFFD166.toInt()),
        ColorPreset("rose", "Роза", 0xFF45192B.toInt(), 0xFFFF8FB1.toInt()),
        ColorPreset("forest", "Лес", 0xFF12301F.toInt(), 0xFF7BE3A5.toInt()),
        ColorPreset("ocean", "Океан", 0xFF0D2C4A.toInt(), 0xFF62C3FF.toInt()),
        ColorPreset("white", "Белое стекло", 0xFFDDE3EC.toInt(), 0xFF3A6BFF.toInt()),
    )

    fun byId(id: String?): ColorPreset = ALL.firstOrNull { it.id == id } ?: ALL[0]
}
