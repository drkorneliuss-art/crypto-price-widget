package com.shamil.cryptowidget

/** Монеты, которые показывает виджет. */
enum class Coin(
    val ticker: String,
    val symbol: String,
    val priceDecimals: Int,
) {
    BTC("BTC", "BTCUSDT", 2),
    ETH("ETH", "ETHUSDT", 2),
    XRP("XRP", "XRPUSDT", 4),
    SOL("SOL", "SOLUSDT", 2);

    companion object {
        val ALL: List<Coin> = entries.toList()
    }
}
