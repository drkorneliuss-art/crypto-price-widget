package com.shamil.cryptowidget

object ChangeMath {
    /** Изменение в %: (last − base) / base × 100. */
    fun percent(last: Double, base: Double): Double {
        if (base == 0.0 || base.isNaN() || last.isNaN()) return Double.NaN
        return (last - base) / base * 100.0
    }

    /** 7д: последняя цена закрытия против цены открытия первой свечи периода. */
    fun sevenDayFromKlines(firstOpen: Double, lastClose: Double): Double = percent(lastClose, firstOpen)
}
