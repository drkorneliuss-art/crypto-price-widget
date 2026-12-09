package com.shamil.cryptowidget

/** Позиция пользователя по монете (хранится только локально). */
data class Position(
    val open: Boolean = false,
    val qty: Double = 0.0,
    val entry: Double = 0.0,
    val isLong: Boolean = true,
) {
    val isActive: Boolean get() = open && qty > 0.0 && entry > 0.0
}

data class PnlResult(val usd: Double, val percent: Double)

/** Расчёт PNL без учёта комиссий, плеча и фандинга. */
object PnlMath {
    /** Long: (current − entry) × qty; Short: (entry − current) × qty. */
    fun pnlUsd(current: Double, entry: Double, qty: Double, isLong: Boolean): Double =
        if (isLong) (current - entry) * qty else (entry - current) * qty

    /** PNL % = PNL / (entry × qty) × 100. */
    fun pnlPercent(pnlUsd: Double, entry: Double, qty: Double): Double {
        val base = entry * qty
        return if (base == 0.0) 0.0 else pnlUsd / base * 100.0
    }

    fun compute(current: Double, p: Position): PnlResult? {
        if (!p.isActive || current <= 0.0 || current.isNaN()) return null
        val usd = pnlUsd(current, p.entry, p.qty, p.isLong)
        return PnlResult(usd, pnlPercent(usd, p.entry, p.qty))
    }

    /**
     * Разбор десятичного числа: принимает точку и запятую, пробелы (в т.ч. неразрывные)
     * как разделители тысяч. Возвращает null, если строка пустая или не число.
     */
    fun parseDecimal(raw: String?): Double? {
        if (raw == null) return null
        var s = raw.trim().replace("\u00A0", "").replace(" ", "").replace(',', '.')
        if (s.isEmpty()) return null
        if (s.count { it == '.' } > 1) return null
        if (s.startsWith("+")) s = s.substring(1)
        val v = s.toDoubleOrNull() ?: return null
        if (v.isNaN() || v.isInfinite()) return null
        return v
    }
}
