package com.shamil.cryptowidget

import android.content.Context
import org.json.JSONObject

/**
 * Обновляет котировки всех активов, используемых виджетами.
 * Спот: три пакетных запроса (24ч, 1ч, 7д). Фьючерс XAUUSDT и CoinGecko — отдельно.
 */
object QuoteRepository {
    private const val WEEK_MIN_INTERVAL_MS = 5 * 60_000L

    private fun pct(o: JSONObject?): Double =
        o?.optString("priceChangePercent")?.toDoubleOrNull() ?: Double.NaN

    private fun last(o: JSONObject?): Double =
        o?.optString("lastPrice")?.toDoubleOrNull() ?: Double.NaN

    fun refresh(context: Context, assets: Collection<Asset>, forceCharts: Boolean = false): Boolean {
        synchronized(MarketData.lock) {
            val prefs = Prefs(context)
            val distinct = assets.distinctBy { it.key }
            val spot = distinct.filter { it.source == PriceSource.SPOT }
            val futures = distinct.filter { it.source == PriceSource.FUTURES }
            var anyOk = false

            if (spot.isNotEmpty()) {
                // v1.1.1: выбранная биржа, затем резервные; золото — в конце ещё и CoinGecko
                var remaining: List<Asset> = spot
                for (ex in Exchanges.order(prefs.exchange)) {
                    if (remaining.isEmpty()) break
                    val done = if (ex == Exchanges.BINANCE) refreshBinanceSpot(prefs, remaining, forceCharts)
                    else refreshOtherSpot(prefs, ex, remaining, forceCharts)
                    if (done.isNotEmpty()) anyOk = true
                    remaining = remaining.filter { it.key !in done }
                }
                for (a in remaining) {
                    if (a.gold && goldFromCoinGecko(prefs, a)) {
                        prefs.saveSourceUsed(a.key, "coingecko")
                        anyOk = true
                    }
                }
            }

            for (a in futures) {
                if (updateFutures(prefs, a)) anyOk = true
            }

            if (anyOk) prefs.lastUpdateMs = System.currentTimeMillis()
            prefs.lastError = !anyOk
            return anyOk
        }
    }

    /** Binance: пакетные запросы 24ч / 1ч / 7д, при ошибке — поштучно. Возвращает ключи обновлённых активов. */
    private fun refreshBinanceSpot(prefs: Prefs, spot: List<Asset>, forceCharts: Boolean): Set<String> {
        val done = HashSet<String>()
        val syms = spot.map { it.symbol }.distinct()
        var d24 = QuoteClient.spotStats(syms, null)
        val d1h = QuoteClient.spotStats(syms, "1h")
        val d7d = QuoteClient.spotStats(syms, "7d")
        if (d24 == null) {
            val single24 = HashMap<String, JSONObject>()
            for (s in syms) QuoteClient.spotStatsSingle(s, null)?.let { single24[s] = it }
            if (single24.isNotEmpty()) d24 = single24
        }
        for (a in spot) {
            val o24 = d24?.get(a.symbol)
            val price = last(o24)
            if (price.isNaN()) continue
            val c1h = pct(d1h?.get(a.symbol)).let { if (it.isNaN()) prefs.q1h(a.key) else it }
            val c7d = pct(d7d?.get(a.symbol)).let { if (it.isNaN()) prefs.q7d(a.key) else it }
            prefs.saveQuote(a.key, price, c1h, pct(o24), c7d)
            prefs.saveSourceUsed(a.key, Exchanges.BINANCE)
            if (a.gold) prefs.goldSpotSourceUsed = "binance"
            done.add(a.key)
        }
        for (a in spot) if (a.key in done) updateSpotCharts(prefs, a, forceCharts)
        return done
    }

    /** Bybit / OKX: тикер поштучно, 1ч — по 5-минутным свечам, 7д — по 4-часовым. */
    private fun refreshOtherSpot(prefs: Prefs, ex: String, spot: List<Asset>, forceCharts: Boolean): Set<String> {
        val done = HashSet<String>()
        for (a in spot) {
            val t = try { Exchanges.ticker(ex, a.symbol) } catch (_: Exception) { null } ?: continue
            var c1h = prefs.q1h(a.key)
            Exchanges.klines(ex, a.symbol, Exchanges.KlineKind.M5x13)?.let { k ->
                val v = ChangeMath.percent(t.price, k.firstOpen)
                if (!v.isNaN()) c1h = v
            }
            var c7d = prefs.q7d(a.key)
            Exchanges.klines(ex, a.symbol, Exchanges.KlineKind.H1x24)?.let {
                if (it.closes.size >= 2) prefs.saveQuoteCloses(a.key, false, it.closes)
            }
            val age = System.currentTimeMillis() - prefs.weekFetchedFor(a.key)
            if (forceCharts || prefs.quoteCloses(a.key, true).size < 2 || age >= WEEK_MIN_INTERVAL_MS || c7d.isNaN()) {
                Exchanges.klines(ex, a.symbol, Exchanges.KlineKind.H4x42)?.let {
                    if (it.closes.size >= 2) {
                        prefs.saveQuoteCloses(a.key, true, it.closes)
                        c7d = ChangeMath.sevenDayFromKlines(it.firstOpen, t.price)
                    }
                }
            }
            prefs.saveQuote(a.key, t.price, c1h, t.change24hPct, c7d)
            prefs.saveSourceUsed(a.key, ex)
            done.add(a.key)
        }
        return done
    }

    private fun updateSpotCharts(prefs: Prefs, a: Asset, force: Boolean) {
        try {
            val k24 = QuoteClient.spotKlines(a.symbol, "1h", 24)
            if (k24 != null && k24.closes.size >= 2) prefs.saveQuoteCloses(a.key, false, k24.closes)
        } catch (_: Exception) {
        }
        val age = System.currentTimeMillis() - prefs.weekFetchedFor(a.key)
        if (force || prefs.quoteCloses(a.key, true).size < 2 || age >= WEEK_MIN_INTERVAL_MS) {
            try {
                val k7 = QuoteClient.spotKlines(a.symbol, "4h", 42)
                if (k7 != null && k7.closes.size >= 2) {
                    prefs.saveQuoteCloses(a.key, true, k7.closes)
                    // если 7д % не пришёл из windowSize=7d — считаем по свечам
                    if (prefs.q7d(a.key).isNaN()) {
                        prefs.saveQuote(a.key, prefs.qPrice(a.key), prefs.q1h(a.key), prefs.q24h(a.key),
                            ChangeMath.sevenDayFromKlines(k7.firstOpen, k7.closes.last()))
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun goldFromCoinGecko(prefs: Prefs, a: Asset): Boolean {
        val p = QuoteClient.coinGeckoGoldPrice() ?: return false
        prefs.saveQuote(a.key, p.first, prefs.q1h(a.key), p.second, prefs.q7d(a.key))
        prefs.goldSpotSourceUsed = "coingecko"
        QuoteClient.coinGeckoGoldChart(1, 24)?.let { if (it.size >= 2) prefs.saveQuoteCloses(a.key, false, it) }
        val age = System.currentTimeMillis() - prefs.weekFetchedFor(a.key)
        if (prefs.quoteCloses(a.key, true).size < 2 || age >= WEEK_MIN_INTERVAL_MS) {
            QuoteClient.coinGeckoGoldChart(7, 42)?.let {
                if (it.size >= 2) {
                    prefs.saveQuoteCloses(a.key, true, it)
                    prefs.saveQuote(a.key, p.first, prefs.q1h(a.key), p.second, ChangeMath.percent(it.last(), it.first()))
                }
            }
        }
        return true
    }

    private fun updateFutures(prefs: Prefs, a: Asset): Boolean {
        val o = QuoteClient.futuresStats(a.symbol)
        val price = last(o)
        if (price.isNaN()) return false
        var c1h = prefs.q1h(a.key)
        QuoteClient.futuresKlines(a.symbol, "1m", 61)?.let {
            val v = QuoteClient.oneHourFromMinutes(it)
            if (!v.isNaN()) c1h = v
        }
        var c7d = prefs.q7d(a.key)
        val k24 = QuoteClient.futuresKlines(a.symbol, "1h", 24)
        if (k24 != null && k24.closes.size >= 2) prefs.saveQuoteCloses(a.key, false, k24.closes)
        val age = System.currentTimeMillis() - prefs.weekFetchedFor(a.key)
        if (prefs.quoteCloses(a.key, true).size < 2 || age >= WEEK_MIN_INTERVAL_MS) {
            QuoteClient.futuresKlines(a.symbol, "4h", 42)?.let {
                if (it.closes.size >= 2) {
                    prefs.saveQuoteCloses(a.key, true, it.closes)
                    c7d = ChangeMath.sevenDayFromKlines(it.firstOpen, it.closes.last())
                }
            }
        }
        prefs.saveQuote(a.key, price, c1h, pct(o), c7d)
        prefs.saveSourceUsed(a.key, "binance-futures")
        return true
    }
}
