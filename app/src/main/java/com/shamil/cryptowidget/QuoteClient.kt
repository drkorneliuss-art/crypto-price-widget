package com.shamil.cryptowidget

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class QuoteData(
    val price: Double = Double.NaN,
    val c1h: Double = Double.NaN,
    val c24h: Double = Double.NaN,
    val c7d: Double = Double.NaN,
)

data class KlineSeries(val firstOpen: Double, val closes: List<Double>)

enum class SymbolCheck { VALID, NOT_FOUND, NETWORK_ERROR }

/**
 * Котировки для произвольных пар: спот Binance (с зеркалами), фьючерс XAUUSDT (fapi),
 * запасной источник золота — CoinGecko (pax-gold).
 */
object QuoteClient {
    private val SPOT_HOSTS = BinanceClient.HOSTS
    private const val FAPI = "https://fapi.binance.com"

    private fun symbolsParam(symbols: Collection<String>): String =
        URLEncoder.encode(symbols.joinToString(",", "[", "]") { "\"$it\"" }, "UTF-8")

    // ---------------- Спот ----------------

    /** Пакетный запрос статистики: window = null → 24ч, "1h", "7d". */
    fun spotStats(symbols: Collection<String>, window: String?): Map<String, JSONObject>? {
        if (symbols.isEmpty()) return emptyMap()
        val w = if (window == null) "" else "&windowSize=$window"
        val path = "/api/v3/ticker?symbols=${symbolsParam(symbols)}$w"
        var body: String? = null
        for (h in SPOT_HOSTS) {
            body = httpGet(h + path)
            if (body != null) break
        }
        if (body == null) return null
        return try {
            val arr = JSONArray(body)
            val out = HashMap<String, JSONObject>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out[o.getString("symbol")] = o
            }
            out
        } catch (e: Exception) {
            null
        }
    }

    /** Поштучно (если пакетный запрос упал, например из-за одной делистнутой пары). */
    fun spotStatsSingle(symbol: String, window: String?): JSONObject? {
        val w = if (window == null) "" else "&windowSize=$window"
        for (h in SPOT_HOSTS) {
            val body = httpGet("$h/api/v3/ticker?symbol=$symbol$w") ?: continue
            return try { JSONObject(body) } catch (e: Exception) { null }
        }
        return null
    }

    fun spotKlines(symbol: String, interval: String, limit: Int): KlineSeries? {
        for (h in SPOT_HOSTS) {
            val body = httpGet("$h/api/v3/klines?symbol=$symbol&interval=$interval&limit=$limit") ?: continue
            parseKlines(body)?.let { return it }
        }
        return null
    }

    fun checkSpotSymbol(symbol: String): SymbolCheck {
        var sawNotFound = false
        for (h in SPOT_HOSTS) {
            val (code, body) = httpGetWithCode("$h/api/v3/ticker/price?symbol=$symbol")
            if (code == 200 && body != null) {
                return try {
                    val p = JSONObject(body).optString("price").toDoubleOrNull()
                    if (p != null && p > 0) SymbolCheck.VALID else SymbolCheck.NOT_FOUND
                } catch (e: Exception) {
                    SymbolCheck.NOT_FOUND
                }
            }
            if (code == 400) sawNotFound = true
        }
        return if (sawNotFound) SymbolCheck.NOT_FOUND else SymbolCheck.NETWORK_ERROR
    }

    // ---------------- Фьючерс XAUUSDT ----------------

    fun futuresStats(symbol: String): JSONObject? {
        val body = httpGet("$FAPI/fapi/v1/ticker/24hr?symbol=$symbol") ?: return null
        return try { JSONObject(body) } catch (e: Exception) { null }
    }

    fun futuresKlines(symbol: String, interval: String, limit: Int): KlineSeries? {
        val body = httpGet("$FAPI/fapi/v1/klines?symbol=$symbol&interval=$interval&limit=$limit") ?: return null
        return parseKlines(body)
    }

    /** Изменение за последний час из минутных свечей: последняя цена закрытия против открытия 60 минут назад. */
    fun oneHourFromMinutes(k: KlineSeries?): Double {
        if (k == null || k.closes.isEmpty()) return Double.NaN
        return ChangeMath.percent(k.closes.last(), k.firstOpen)
    }

    // ---------------- CoinGecko (золото) ----------------

    fun coinGeckoGoldPrice(): Pair<Double, Double>? {
        val body = httpGet("https://api.coingecko.com/api/v3/simple/price?ids=pax-gold&vs_currencies=usd&include_24hr_change=true") ?: return null
        return try {
            val o = JSONObject(body).getJSONObject("pax-gold")
            o.getDouble("usd") to o.optDouble("usd_24h_change", Double.NaN)
        } catch (e: Exception) {
            null
        }
    }

    /** days=1 → точки ~каждые 5 минут, days=7 → ~каждый час. Прореживаем до [target] точек. */
    fun coinGeckoGoldChart(days: Int, target: Int): List<Double>? {
        val body = httpGet("https://api.coingecko.com/api/v3/coins/pax-gold/market_chart?vs_currency=usd&days=$days") ?: return null
        return try {
            val arr = JSONObject(body).getJSONArray("prices")
            val all = ArrayList<Double>(arr.length())
            for (i in 0 until arr.length()) all.add(arr.getJSONArray(i).getDouble(1))
            downsample(all, target)
        } catch (e: Exception) {
            null
        }
    }

    internal fun downsample(values: List<Double>, target: Int): List<Double> {
        if (values.size <= target || target < 2) return values
        val out = ArrayList<Double>(target)
        for (i in 0 until target) {
            val idx = Math.round(i * (values.size - 1).toDouble() / (target - 1)).toInt()
            out.add(values[idx])
        }
        return out
    }

    // ---------------- helpers ----------------

    private fun parseKlines(body: String): KlineSeries? = try {
        val arr = JSONArray(body)
        if (arr.length() == 0) null else {
            val closes = ArrayList<Double>(arr.length())
            for (i in 0 until arr.length()) closes.add(arr.getJSONArray(i).getString(4).toDouble())
            KlineSeries(arr.getJSONArray(0).getString(1).toDouble(), closes)
        }
    } catch (e: Exception) {
        null
    }

    internal fun httpGet(url: String): String? {
        val (code, body) = httpGetWithCode(url)
        return if (code == 200) body else null
    }

    private fun httpGetWithCode(url: String): Pair<Int, String?> {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "KriptoVidzhet/1.1.1 (Android)")
            val code = conn.responseCode
            val stream = if (code == 200) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            code to body
        } catch (e: Exception) {
            -1 to null
        } finally {
            conn?.disconnect()
        }
    }
}
