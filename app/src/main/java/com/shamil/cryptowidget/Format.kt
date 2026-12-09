package com.shamil.cryptowidget

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Форматирование чисел в русском стиле: пробел — тысячи, запятая — дробная часть. */
object Format {
    private val ru = DecimalFormatSymbols(Locale("ru", "RU")).apply {
        groupingSeparator = '\u00A0'
        decimalSeparator = ','
    }

    private fun df(decimals: Int) = DecimalFormat(
        "#,##0" + if (decimals > 0) "." + "0".repeat(decimals) else "", ru
    )

    fun price(c: Coin, v: Double): String =
        if (v.isNaN()) "—" else "$" + df(c.priceDecimals).format(v)

    /** Цена произвольного актива: чем меньше цена, тем больше знаков. */
    fun priceAuto(v: Double): String {
        if (v.isNaN()) return "—"
        val a = Math.abs(v)
        val dec = when {
            a >= 1000 -> 2
            a >= 1 -> 2
            a >= 0.01 -> 4
            a >= 0.0001 -> 6
            else -> 8
        }
        // известные монеты
        return "$" + df(dec).format(v)
    }

    fun priceFor(asset: Asset, v: Double): String {
        if (v.isNaN()) return "—"
        val dec = when (asset.ticker) {
            "BTC", "ETH", "SOL", "BNB", "XAU" -> 2
            "XRP" -> 4
            else -> return priceAuto(v)
        }
        return "$" + df(dec).format(v)
    }

    fun percent(v: Double, decimals: Int = 2): String {
        if (v.isNaN()) return "—"
        val sign = if (v > 0) "+" else if (v < 0) "−" else ""
        return sign + df(decimals).format(abs(v)) + "%"
    }

    fun usdSigned(v: Double): String {
        val sign = if (v > 0) "+" else if (v < 0) "−" else ""
        val a = abs(v)
        val decimals = if (a > 0 && a < 0.01) 4 else 2
        return sign + "$" + df(decimals).format(a)
    }

    fun pnlLine(r: PnlResult): String =
        "PNL " + usdSigned(r.usd) + " (" + percent(r.percent) + ")"

    fun time(ms: Long): String =
        if (ms <= 0) "—" else SimpleDateFormat("HH:mm", Locale("ru", "RU")).format(Date(ms))

    fun qty(v: Double): String {
        val s = DecimalFormat("0.########", DecimalFormatSymbols(Locale.US)).format(v)
        return s
    }
}
