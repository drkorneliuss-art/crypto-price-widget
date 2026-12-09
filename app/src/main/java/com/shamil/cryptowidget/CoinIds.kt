package com.shamil.cryptowidget

/** Идентификаторы view строки каждой монеты в разметке виджета. */
class CoinIds(
    val ticker: Int,
    val price: Int,
    val pnl: Int,
    val pct: Int,
    val spark24h: Int,
    val spark7d: Int,
) {
    companion object {
        fun of(c: Coin): CoinIds = when (c) {
            Coin.BTC -> CoinIds(R.id.row_ticker_btc, R.id.row_price_btc, R.id.row_pnl_btc, R.id.row_pct_btc, R.id.row_spark_24h_btc, R.id.row_spark_7d_btc)
            Coin.ETH -> CoinIds(R.id.row_ticker_eth, R.id.row_price_eth, R.id.row_pnl_eth, R.id.row_pct_eth, R.id.row_spark_24h_eth, R.id.row_spark_7d_eth)
            Coin.XRP -> CoinIds(R.id.row_ticker_xrp, R.id.row_price_xrp, R.id.row_pnl_xrp, R.id.row_pct_xrp, R.id.row_spark_24h_xrp, R.id.row_spark_7d_xrp)
            Coin.SOL -> CoinIds(R.id.row_ticker_sol, R.id.row_price_sol, R.id.row_pnl_sol, R.id.row_pct_sol, R.id.row_spark_24h_sol, R.id.row_spark_7d_sol)
        }
    }
}

data class TotalPnl(val usd: Double, val count: Int)

object PnlSummary {
    /** Сумма PNL в $ по всем открытым позициям. */
    fun total(prefs: Prefs): TotalPnl {
        var sum = 0.0
        var n = 0
        for (c in Coin.ALL) {
            val r = PnlMath.compute(prefs.price(c), prefs.position(c)) ?: continue
            sum += r.usd
            n++
        }
        return TotalPnl(sum, n)
    }
}
