package com.shamil.cryptowidget

import android.content.Context

/**
 * Обновление данных с Binance и запись в кэш.
 * Цены и свечи 24ч — на каждом тике; свечи 7д — не чаще раза в 5 минут.
 */
object MarketData {
    private const val WEEK_MIN_INTERVAL_MS = 5 * 60_000L
    val lock = Any()

    /** Возвращает true, если цены успешно получены. */
    fun refresh(context: Context, forceCharts: Boolean = false): Boolean {
        synchronized(lock) {
            val prefs = Prefs(context)
            var ok = false
            try {
                val tickers = BinanceClient.fetchTickers()
                if (tickers.isNotEmpty()) {
                    for ((c, t) in tickers) prefs.savePrice(c, t.price, t.changePct)
                    prefs.lastUpdateMs = System.currentTimeMillis()
                    ok = true
                }
            } catch (e: Exception) {
                ok = false
            }
            prefs.lastError = !ok

            if (ok || forceCharts) {
                for (c in Coin.ALL) {
                    try {
                        val closes = BinanceClient.fetchCloses(c, "1h", 24)
                        if (closes.size >= 2) prefs.saveCloses(c, weekly = false, closes = closes)
                    } catch (_: Exception) {
                    }
                }
                val weekAge = System.currentTimeMillis() - prefs.weekFetchedMs
                val weekMissing = Coin.ALL.any { prefs.closes(it, weekly = true).size < 2 }
                if (forceCharts || weekMissing || weekAge >= WEEK_MIN_INTERVAL_MS) {
                    var allOk = true
                    for (c in Coin.ALL) {
                        try {
                            val closes = BinanceClient.fetchCloses(c, "4h", 42)
                            if (closes.size >= 2) prefs.saveCloses(c, weekly = true, closes = closes) else allOk = false
                        } catch (_: Exception) {
                            allOk = false
                        }
                    }
                    if (!allOk) {
                        // повторим на следующем тике
                        prefs.weekFetchedMs = 0L
                    }
                }
            }
            return ok
        }
    }
}
