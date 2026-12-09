package com.shamil.cryptowidget

import org.json.JSONArray
import org.json.JSONObject

enum class PositionMode { QTY, AMOUNT }

enum class Fiat(val code: String, val sign: String) {
    USD("USD", "$"),
    USDT("USDT", "$"),
    RUB("RUB", "₽"),
    EUR("EUR", "€"),
    TJS("TJS", "TJS");

    val isUsd: Boolean get() = this == USD || this == USDT

    companion object {
        fun of(code: String?): Fiat = entries.firstOrNull { it.code == code } ?: USD
    }
}

/**
 * Позиция слота (необязательная).
 * Режим QTY: количество + цена входа.
 * Режим AMOUNT: потраченная сумма в валюте [fiat] + цена входа (USD за монету);
 *   курс [fxRate] — единиц валюты за 1 USD на момент входа, хранится вместе с позицией.
 */
data class SlotPosition(
    val enabled: Boolean = false,
    val mode: PositionMode = PositionMode.QTY,
    val qty: Double = 0.0,
    val entry: Double = 0.0,
    val isLong: Boolean = true,
    val amount: Double = 0.0,
    val fiat: Fiat = Fiat.USD,
    val fxRate: Double = 1.0,
) {
    /** Количество монет с учётом режима. */
    val effectiveQty: Double
        get() = if (mode == PositionMode.QTY) qty else PositionMath.qtyFromAmount(amount, fiat, fxRate, entry)

    val isActive: Boolean get() = enabled && effectiveQty > 0.0 && entry > 0.0
}

object PositionMath {
    /** Сумма в USD = сумма / курс (валюта за 1 USD). USD и USDT — курс 1. */
    fun amountUsd(amount: Double, fiat: Fiat, fxRate: Double): Double {
        if (fiat.isUsd) return amount
        if (fxRate <= 0.0 || fxRate.isNaN()) return 0.0
        return amount / fxRate
    }

    /** qty = amountUSD / entryPrice. */
    fun qtyFromAmount(amount: Double, fiat: Fiat, fxRate: Double, entry: Double): Double {
        if (entry <= 0.0) return 0.0
        return amountUsd(amount, fiat, fxRate) / entry
    }
}

data class Slot(
    val asset: Asset = AssetCatalog.DEFAULT,
    val label: String = "",
    val position: SlotPosition = SlotPosition(),
    /** v1.1.1: закрепить слот вверху многострочного виджета. */
    val pinned: Boolean = false,
)

/** Порядок строк: сначала закреплённые (в исходном порядке), затем остальные. */
fun List<Slot>.pinnedFirst(): List<Slot> = filter { it.pinned } + filter { !it.pinned }

data class WidgetConfig(
    val slots: List<Slot> = listOf(Slot()),
    /** 0 — стекло как в v1.0, 100 — фон полностью прозрачный. */
    val transparency: Int = 0,
    val colorPreset: String = ColorPresets.DEFAULT_ID,
    val customColor: Int? = null,
    /** Визуальный стиль (тема) виджета. */
    val style: String = VisualStyles.DEFAULT_ID,
    /** v1.1.1: шрифт (id из [WidgetFonts]), "style" — как задано стилем. */
    val font: String = WidgetFonts.STYLE_ID,
    /** v1.1.1: размер текста S / M / L. */
    val textSize: String = TextSizes.DEFAULT,
    /** v1.1.1: отступы compact / normal / airy. */
    val density: String = Densities.DEFAULT,
) {
    val slotCount: Int get() = slots.size.coerceIn(1, 10)
}

object WidgetConfigJson {
    fun toJson(c: WidgetConfig): String {
        val o = JSONObject()
        val arr = JSONArray()
        for (s in c.slots) {
            val so = JSONObject()
            so.put("symbol", s.asset.symbol)
            so.put("source", s.asset.source.name)
            so.put("gold", s.asset.gold)
            so.put("label", s.label)
            val p = s.position
            so.put("pEnabled", p.enabled)
            so.put("pMode", p.mode.name)
            so.put("pQty", p.qty)
            so.put("pEntry", p.entry)
            so.put("pLong", p.isLong)
            so.put("pAmount", p.amount)
            so.put("pFiat", p.fiat.code)
            so.put("pFx", p.fxRate)
            so.put("pinned", s.pinned)
            arr.put(so)
        }
        o.put("slots", arr)
        o.put("transparency", c.transparency)
        o.put("color", c.colorPreset)
        c.customColor?.let { o.put("custom", it) }
        o.put("style", c.style)
        o.put("font", c.font)
        o.put("textSize", c.textSize)
        o.put("density", c.density)
        return o.toString()
    }

    fun fromJson(s: String?): WidgetConfig? {
        if (s.isNullOrBlank()) return null
        return try {
            val o = JSONObject(s)
            val arr = o.optJSONArray("slots") ?: JSONArray()
            val slots = ArrayList<Slot>()
            for (i in 0 until arr.length()) {
                val so = arr.getJSONObject(i)
                val asset = Asset(
                    symbol = so.optString("symbol", "BTCUSDT"),
                    source = runCatching { PriceSource.valueOf(so.optString("source", "SPOT")) }.getOrDefault(PriceSource.SPOT),
                    gold = so.optBoolean("gold", false),
                )
                val pos = SlotPosition(
                    enabled = so.optBoolean("pEnabled", false),
                    mode = runCatching { PositionMode.valueOf(so.optString("pMode", "QTY")) }.getOrDefault(PositionMode.QTY),
                    qty = so.optDouble("pQty", 0.0),
                    entry = so.optDouble("pEntry", 0.0),
                    isLong = so.optBoolean("pLong", true),
                    amount = so.optDouble("pAmount", 0.0),
                    fiat = Fiat.of(so.optString("pFiat", "USD")),
                    fxRate = so.optDouble("pFx", 1.0),
                )
                slots.add(Slot(asset, so.optString("label", ""), pos, so.optBoolean("pinned", false)))
            }
            WidgetConfig(
                slots = if (slots.isEmpty()) listOf(Slot()) else slots.take(10),
                transparency = o.optInt("transparency", 0).coerceIn(0, 100),
                colorPreset = o.optString("color", ColorPresets.DEFAULT_ID),
                customColor = if (o.has("custom")) o.getInt("custom") else null,
                style = VisualStyles.normalize(o.optString("style", VisualStyles.DEFAULT_ID)),
                font = WidgetFonts.normalize(o.optString("font", WidgetFonts.STYLE_ID)),
                textSize = TextSizes.normalize(o.optString("textSize", TextSizes.DEFAULT)),
                density = Densities.normalize(o.optString("density", Densities.DEFAULT)),
            )
        } catch (e: Exception) {
            null
        }
    }
}
