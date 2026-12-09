package com.shamil.cryptowidget

import org.json.JSONArray
import org.json.JSONObject

/** Цена и изменение за 24 ч с биржи. */
data class SpotTicker(val price: Double, val change24hPct: Double)

/**
 * Биржи-источники спотовых цен (v1.1.1). Все запросы публичные, без ключей.
 * Binance — по умолчанию (пакетные запросы, см. [QuoteRepository]); Bybit и OKX — поштучно.
 * Если выбранная биржа не ответила или не знает пару, используется следующая по списку.
 */
object Exchanges {
    const val BINANCE = "binance"
    const val BYBIT = "bybit"
    const val OKX = "okx"
    const val DEFAULT = BINANCE

    val ALL = listOf(BINANCE to "Binance", BYBIT to "Bybit", OKX to "OKX")

    fun normalize(id: String?): String = if (ALL.any { it.first == id }) id!! else DEFAULT
    fun title(id: String?): String = ALL.firstOrNull { it.first == id }?.second ?: "Binance"

    /** Порядок опроса: выбранная биржа, затем остальные (Binance первой из резервных). */
    fun order(selected: String?): List<String> {
        val sel = normalize(selected)
        return listOf(sel) + listOf(BINANCE, BYBIT, OKX).filter { it != sel }
    }

    /** BTCUSDT → BTC-USDT (формат OKX). */
    fun okxInstId(symbol: String): String =
        if (symbol.endsWith("USDT")) symbol.removeSuffix("USDT") + "-USDT" else symbol

    // ---------------- Bybit ----------------
    private const val BYBIT_HOST = "https://api.bybit.com"

    fun bybitTicker(symbol: String): SpotTicker? =
        QuoteClient.httpGet("$BYBIT_HOST/v5/market/tickers?category=spot&symbol=$symbol")?.let { parseBybitTicker(it) }

    /** interval: 5, 60, 240 (минуты). */
    fun bybitKlines(symbol: String, intervalMin: Int, limit: Int): KlineSeries? =
        QuoteClient.httpGet("$BYBIT_HOST/v5/market/kline?category=spot&symbol=$symbol&interval=$intervalMin&limit=$limit")
            ?.let { parseBybitKlines(it) }

    internal fun parseBybitTicker(body: String): SpotTicker? = try {
        val o = JSONObject(body)
        if (o.optInt("retCode", -1) != 0) null else {
            val list = o.getJSONObject("result").getJSONArray("list")
            if (list.length() == 0) null else {
                val t = list.getJSONObject(0)
                val price = t.getString("lastPrice").toDouble()
                // price24hPcnt — доля (0.0123 = +1,23 %)
                val pct = t.optString("price24hPcnt").toDoubleOrNull()?.times(100) ?: Double.NaN
                if (price > 0) SpotTicker(price, pct) else null
            }
        }
    } catch (e: Exception) {
        null
    }

    /** Bybit отдаёт свечи от новых к старым: [start, open, high, low, close, …]. */
    internal fun parseBybitKlines(body: String): KlineSeries? = try {
        val o = JSONObject(body)
        if (o.optInt("retCode", -1) != 0) null else newestFirst(o.getJSONObject("result").getJSONArray("list"))
    } catch (e: Exception) {
        null
    }

    // ---------------- OKX ----------------
    private const val OKX_HOST = "https://www.okx.com"

    fun okxTicker(symbol: String): SpotTicker? =
        QuoteClient.httpGet("$OKX_HOST/api/v5/market/ticker?instId=${okxInstId(symbol)}")?.let { parseOkxTicker(it) }

    /** bar: 5m, 1H, 4H. */
    fun okxKlines(symbol: String, bar: String, limit: Int): KlineSeries? =
        QuoteClient.httpGet("$OKX_HOST/api/v5/market/candles?instId=${okxInstId(symbol)}&bar=$bar&limit=$limit")
            ?.let { parseOkxKlines(it) }

    internal fun parseOkxTicker(body: String): SpotTicker? = try {
        val o = JSONObject(body)
        if (o.optString("code") != "0") null else {
            val data = o.getJSONArray("data")
            if (data.length() == 0) null else {
                val t = data.getJSONObject(0)
                val last = t.getString("last").toDouble()
                val open24 = t.optString("open24h").toDoubleOrNull() ?: Double.NaN
                if (last > 0) SpotTicker(last, ChangeMath.percent(last, open24)) else null
            }
        }
    } catch (e: Exception) {
        null
    }

    /** OKX: [ts, o, h, l, c, …], от новых к старым. */
    internal fun parseOkxKlines(body: String): KlineSeries? = try {
        val o = JSONObject(body)
        if (o.optString("code") != "0") null else newestFirst(o.getJSONArray("data"))
    } catch (e: Exception) {
        null
    }

    private fun newestFirst(arr: JSONArray): KlineSeries? {
        if (arr.length() == 0) return null
        val closes = ArrayList<Double>(arr.length())
        for (i in arr.length() - 1 downTo 0) closes.add(arr.getJSONArray(i).getString(4).toDouble())
        val firstOpen = arr.getJSONArray(arr.length() - 1).getString(1).toDouble()
        return KlineSeries(firstOpen, closes)
    }

    // ---------------- общий доступ для не-Binance ----------------
    fun ticker(exchange: String, symbol: String): SpotTicker? = when (exchange) {
        BYBIT -> bybitTicker(symbol)
        OKX -> okxTicker(symbol)
        else -> null
    }

    enum class KlineKind { M5x13, H1x24, H4x42 }

    fun klines(exchange: String, symbol: String, kind: KlineKind): KlineSeries? = when (exchange) {
        BYBIT -> when (kind) {
            KlineKind.M5x13 -> bybitKlines(symbol, 5, 13)
            KlineKind.H1x24 -> bybitKlines(symbol, 60, 24)
            KlineKind.H4x42 -> bybitKlines(symbol, 240, 42)
        }
        OKX -> when (kind) {
            KlineKind.M5x13 -> okxKlines(symbol, "5m", 13)
            KlineKind.H1x24 -> okxKlines(symbol, "1H", 24)
            KlineKind.H4x42 -> okxKlines(symbol, "4H", 42)
        }
        else -> null
    }
}
