package com.shamil.cryptowidget

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Курсы валют (единиц валюты за 1 USD), бесплатные API без ключа:
 * 1) https://open.er-api.com/v6/latest/USD
 * 2) https://www.cbr-xml-daily.ru/latest.js (база RUB)
 * Кэш 6 часов.
 */
object FxRates {
    private const val TTL_MS = 6 * 60 * 60_000L

    /** Возвращает курс «валюта за 1 USD» или null. Для USD/USDT — 1. */
    fun rate(context: Context, fiat: Fiat): Double? {
        if (fiat.isUsd) return 1.0
        val prefs = Prefs(context)
        val cached = prefs.fxRate(fiat)
        val age = System.currentTimeMillis() - prefs.fxFetchedMs
        if (cached != null && age < TTL_MS) return cached
        val fresh = fetchAll()
        if (fresh != null) {
            prefs.saveFxRates(fresh)
            return fresh[fiat]
        }
        return cached // устаревший курс лучше, чем ничего
    }

    fun cachedRate(context: Context, fiat: Fiat): Double? =
        if (fiat.isUsd) 1.0 else Prefs(context).fxRate(fiat)

    internal fun fetchAll(): Map<Fiat, Double>? {
        parseErApi(httpGet("https://open.er-api.com/v6/latest/USD"))?.let { return it }
        parseCbr(httpGet("https://www.cbr-xml-daily.ru/latest.js"))?.let { return it }
        return null
    }

    internal fun parseErApi(body: String?): Map<Fiat, Double>? {
        if (body == null) return null
        return try {
            val o = JSONObject(body)
            if (o.optString("result") != "success") return null
            val r = o.getJSONObject("rates")
            val out = HashMap<Fiat, Double>()
            for (f in listOf(Fiat.RUB, Fiat.EUR, Fiat.TJS)) {
                val v = r.optDouble(f.code, Double.NaN)
                if (!v.isNaN() && v > 0) out[f] = v
            }
            if (out.isEmpty()) null else out
        } catch (e: Exception) {
            null
        }
    }

    /** cbr-xml-daily: база RUB, rates[X] = сколько X за 1 RUB. Значит X за 1 USD = rates[X] / rates[USD]. */
    internal fun parseCbr(body: String?): Map<Fiat, Double>? {
        if (body == null) return null
        return try {
            val r = JSONObject(body).getJSONObject("rates")
            val usd = r.optDouble("USD", Double.NaN)
            if (usd.isNaN() || usd <= 0) return null
            val out = HashMap<Fiat, Double>()
            out[Fiat.RUB] = 1.0 / usd
            val eur = r.optDouble("EUR", Double.NaN)
            if (!eur.isNaN() && eur > 0) out[Fiat.EUR] = eur / usd
            val tjs = r.optDouble("TJS", Double.NaN)
            if (!tjs.isNaN() && tjs > 0) out[Fiat.TJS] = tjs / usd
            out
        } catch (e: Exception) {
            null
        }
    }

    private fun httpGet(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            if (conn.responseCode != 200) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
