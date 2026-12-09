package com.shamil.cryptowidget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color

/** Итоговые цвета виджета для выбранного стиля + пресета/акцента. */
data class StyleTheme(
    val style: VisualStyle,
    /** Базовый цвет фона (RGB). */
    val bgColor: Int,
    /** Непрозрачность фона 0..1 (до применения ползунка прозрачности). */
    val bgOpacity: Float,
    val accent: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val up: Int,
    val down: Int,
    val shadow: Boolean,
    /** Заливка чипов процентов. */
    val chipFilled: Boolean,
)

object StyleThemes {
    fun resolve(context: Context, cfg: WidgetConfig): StyleTheme {
        val style = VisualStyle.of(cfg.style)
        val presetAccent: Int? = when (cfg.colorPreset) {
            ColorPresets.CUSTOM_ID -> cfg.customColor
            ColorPresets.AUTO_ID -> if (android.os.Build.VERSION.SDK_INT >= 31) context.getColor(android.R.color.system_accent1_200) else null
            else -> ColorPresets.byId(cfg.colorPreset).accent
        }
        val presetTint: Int? = when (cfg.colorPreset) {
            ColorPresets.CUSTOM_ID -> cfg.customColor
            ColorPresets.AUTO_ID -> if (android.os.Build.VERSION.SDK_INT >= 31) context.getColor(android.R.color.system_accent1_600) else null
            ColorPresets.DEFAULT_ID -> null // «Графит» = фон стиля по умолчанию
            else -> ColorPresets.byId(cfg.colorPreset).tint
        }
        val accent = presetAccent ?: style.defaultAccent
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        return when (style) {
            VisualStyle.GLASS -> StyleTheme(
                style, presetTint ?: 0xFF101014.toInt(), 0.44f, accent,
                0xFFFFFFFF.toInt(), 0xCCFFFFFF.toInt(), 0xFF7BE3BB.toInt(), 0xFFFF9BAA.toInt(),
                shadow = true, chipFilled = true,
            )
            VisualStyle.FLAT -> {
                val light = (!systemDark && presetTint == null) || cfg.colorPreset == "white"
                if (light) StyleTheme(
                    style, presetTint?.let { blend(it, 0xFFFFFFFF.toInt(), 0.75f) } ?: 0xFFF4F5F7.toInt(), 1f, accent,
                    0xFF14161A.toInt(), 0xFF5B616B.toInt(), 0xFF0E9F6E.toInt(), 0xFFE0245E.toInt(),
                    shadow = false, chipFilled = true,
                ) else StyleTheme(
                    style, presetTint ?: 0xFF1B1D22.toInt(), 1f, accent,
                    0xFFF2F3F5.toInt(), 0xFFA0A6B0.toInt(), 0xFF2EBD85.toInt(), 0xFFF6465D.toInt(),
                    shadow = false, chipFilled = true,
                )
            }
            VisualStyle.OUTLINE -> StyleTheme(
                style, presetTint ?: 0xFF000000.toInt(), if (presetTint != null) 0.25f else 0f, accent,
                0xFFFFFFFF.toInt(), 0xCCFFFFFF.toInt(), 0xFF2EBD85.toInt(), 0xFFF6465D.toInt(),
                shadow = true, chipFilled = false,
            )
            VisualStyle.NEON -> StyleTheme(
                style, presetTint?.let { blend(it, 0xFF05060A.toInt(), 0.7f) } ?: 0xFF05060A.toInt(), 0.94f, accent,
                0xFFF4FBFF.toInt(), 0xFF9FB3C8.toInt(), 0xFF39FF88.toInt(), 0xFFFF3D81.toInt(),
                shadow = false, chipFilled = false,
            )
            VisualStyle.TERMINAL -> StyleTheme(
                style, 0xFF000000.toInt(), 0.92f, accent,
                0xFF33FF66.toInt(), 0xFF1FA844.toInt(), 0xFF33FF66.toInt(), 0xFFFF4D4D.toInt(),
                shadow = false, chipFilled = false,
            )
            VisualStyle.GRADIENT -> StyleTheme(
                style, presetTint ?: 0xFF5B4B8A.toInt(), 0.92f, accent,
                0xFFFFFFFF.toInt(), 0xDDFFFFFF.toInt(), 0xFFB9F6D3.toInt(), 0xFFFFB3C1.toInt(),
                shadow = true, chipFilled = true,
            )
        }
    }

    fun blend(a: Int, b: Int, t: Float): Int {
        val r = (Color.red(a) * (1 - t) + Color.red(b) * t).toInt()
        val g = (Color.green(a) * (1 - t) + Color.green(b) * t).toInt()
        val bl = (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt()
        return Color.rgb(r, g, bl)
    }

    fun withAlpha(c: Int, alpha: Float): Int =
        Color.argb((alpha.coerceIn(0f, 1f) * 255).toInt(), Color.red(c), Color.green(c), Color.blue(c))
}
