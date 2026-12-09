package com.shamil.cryptowidget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader

/** Рисует фон виджета (стекло/плоский/обводка/неон/терминал/градиент) с учётом прозрачности. */
object BackgroundRenderer {
    fun render(theme: StyleTheme, transparency: Int, wPx: Int, hPx: Int, density: Float): Bitmap {
        val w = wPx.coerceIn(16, 1200)
        val h = hPx.coerceIn(16, 1200)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val k = (1f - transparency.coerceIn(0, 100) / 100f) // множитель непрозрачности фона
        val r = theme.style.cornerDp * density
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        when (theme.style) {
            VisualStyle.GLASS -> {
                p.color = StyleThemes.withAlpha(theme.bgColor, theme.bgOpacity * k)
                c.drawRoundRect(rect, r, r, p)
                // белый градиент сверху вниз 18% → 6%
                p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(),
                    intArrayOf(StyleThemes.withAlpha(Color.WHITE, 0.18f * k), StyleThemes.withAlpha(Color.WHITE, 0.10f * k), StyleThemes.withAlpha(Color.WHITE, 0.06f * k)),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
                c.drawRoundRect(rect, r, r, p)
                p.shader = null
                // светлая кромка 45% → 5%
                val sw = 1f * density
                val inset = RectF(sw / 2, sw / 2, w - sw / 2, h - sw / 2)
                p.style = Paint.Style.STROKE
                p.strokeWidth = sw
                p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(),
                    StyleThemes.withAlpha(Color.WHITE, 0.45f * k), StyleThemes.withAlpha(Color.WHITE, 0.05f * k), Shader.TileMode.CLAMP)
                c.drawRoundRect(inset, r, r, p)
                p.shader = null
                p.style = Paint.Style.FILL
            }
            VisualStyle.FLAT -> {
                p.color = StyleThemes.withAlpha(theme.bgColor, theme.bgOpacity * k)
                c.drawRoundRect(rect, r, r, p)
            }
            VisualStyle.OUTLINE -> {
                if (theme.bgOpacity > 0f) {
                    p.color = StyleThemes.withAlpha(theme.bgColor, theme.bgOpacity * k)
                    c.drawRoundRect(rect, r, r, p)
                }
                val sw = 1.5f * density
                p.style = Paint.Style.STROKE
                p.strokeWidth = sw
                p.color = StyleThemes.withAlpha(theme.accent, 0.95f * k.coerceAtLeast(0.35f))
                c.drawRoundRect(RectF(sw / 2, sw / 2, w - sw / 2, h - sw / 2), r, r, p)
                p.style = Paint.Style.FILL
            }
            VisualStyle.NEON -> {
                p.color = StyleThemes.withAlpha(theme.bgColor, theme.bgOpacity * k)
                c.drawRoundRect(rect, r, r, p)
                // неоновая рамка со свечением
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 4f * density
                    color = StyleThemes.withAlpha(theme.accent, 0.25f * k.coerceAtLeast(0.4f))
                }
                val sw = 1.2f * density
                val inset = RectF(2f * density, 2f * density, w - 2f * density, h - 2f * density)
                c.drawRoundRect(inset, r, r, glow)
                p.style = Paint.Style.STROKE
                p.strokeWidth = sw
                p.color = StyleThemes.withAlpha(theme.accent, 0.9f * k.coerceAtLeast(0.4f))
                c.drawRoundRect(inset, r, r, p)
                p.style = Paint.Style.FILL
                // вторая неоновая линия снизу (пурпурная)
                val mag = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = StyleThemes.withAlpha(0xFFFF3DF0.toInt(), 0.6f * k.coerceAtLeast(0.4f))
                }
                c.drawRect(r, h - 2.2f * density, w - r, h - 1.2f * density, mag)
            }
            VisualStyle.TERMINAL -> {
                p.color = StyleThemes.withAlpha(theme.bgColor, theme.bgOpacity * k)
                c.drawRoundRect(rect, r, r, p)
                val sw = 1f * density
                p.style = Paint.Style.STROKE
                p.strokeWidth = sw
                p.color = StyleThemes.withAlpha(theme.textPrimary, 0.6f * k.coerceAtLeast(0.5f))
                c.drawRoundRect(RectF(sw, sw, w - sw, h - sw), r, r, p)
                p.style = Paint.Style.FILL
            }
            VisualStyle.GRADIENT -> {
                val c1 = StyleThemes.blend(theme.bgColor, Color.WHITE, 0.18f)
                val c2 = theme.bgColor
                val c3 = StyleThemes.blend(theme.bgColor, theme.accent, 0.45f)
                p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(StyleThemes.withAlpha(c1, theme.bgOpacity * k), StyleThemes.withAlpha(c2, theme.bgOpacity * k), StyleThemes.withAlpha(c3, theme.bgOpacity * k)),
                    floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                c.drawRoundRect(rect, r, r, p)
                p.shader = null
                val sw = 1f * density
                p.style = Paint.Style.STROKE
                p.strokeWidth = sw
                p.color = StyleThemes.withAlpha(Color.WHITE, 0.25f * k)
                c.drawRoundRect(RectF(sw / 2, sw / 2, w - sw / 2, h - sw / 2), r, r, p)
                p.style = Paint.Style.FILL
            }
        }
        return bmp
    }
}
