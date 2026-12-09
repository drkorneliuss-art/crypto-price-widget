package com.shamil.cryptowidget

import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Ticker(val price: Double, val changePct: Double)

/**
 * Публичный Binance API без ключа. Если основной хост недоступен или отвечает 451/403
 * (гео-блокировка), пробуем зеркала data-api.binance.vision и api1.binance.com.
 */
object BinanceClient {
    val HOSTS = listOf(
        "https://api.binance.com",
        "https://data-api.binance.vision",
        "https://api1.binance.com",
    )

    class ApiException(message: String) : IOException(message)

    /** Цены и изменение за 24ч для всех монет одним запросом. */
    fun fetchTickers(): Map<Coin, Ticker> {
        val symbols = Coin.ALL.joinToString(",", "[", "]") { "\"${it.symbol}\"" }
        val q = URLEncoder.encode(symbols, "UTF-8")
        val body = getWithFallback("/api/v3/ticker/24hr?symbols=$q")
        val arr = JSONArray(body)
        val bySymbol = HashMap<String, Ticker>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            bySymbol[o.getString("symbol")] = Ticker(
                price = o.getString("lastPrice").toDouble(),
                changePct = o.getString("priceChangePercent").toDouble(),
            )
        }
        return Coin.ALL.mapNotNull { c -> bySymbol[c.symbol]?.let { c to it } }.toMap()
    }

    /** Цены закрытия свечей: interval=1h&limit=24 (сутки) или interval=4h&limit=42 (неделя). */
    fun fetchCloses(c: Coin, interval: String, limit: Int): List<Double> {
        val body = getWithFallback("/api/v3/klines?symbol=${c.symbol}&interval=$interval&limit=$limit")
        val arr = JSONArray(body)
        val out = ArrayList<Double>(arr.length())
        for (i in 0 until arr.length()) {
            out.add(arr.getJSONArray(i).getString(4).toDouble())
        }
        return out
    }

    private fun getWithFallback(path: String): String {
        val errors = StringBuilder()
        for (host in HOSTS) {
            try {
                return httpGet(host + path)
            } catch (e: Exception) {
                errors.append(host).append(": ").append(e.message).append("; ")
            }
        }
        throw ApiException(errors.toString())
    }

    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "KriptoVidzhet/1.0 (Android)")
            val code = conn.responseCode
            if (code != 200) throw ApiException("HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
