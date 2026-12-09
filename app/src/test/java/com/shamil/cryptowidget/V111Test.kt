package com.shamil.cryptowidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V111Test {
    @Test
    fun bybitParsing() {
        val t = Exchanges.parseBybitTicker("""{"retCode":0,"retMsg":"OK","result":{"category":"spot","list":[{"symbol":"BTCUSDT","lastPrice":"48287.5","price24hPcnt":"0.0071"}]}}""")!!
        assertEquals(48287.5, t.price, 1e-9)
        assertEquals(0.71, t.change24hPct, 1e-9)
        assertNull(Exchanges.parseBybitTicker("""{"retCode":10001,"retMsg":"Not supported symbols","result":{}}"""))
        // свечи от новых к старым → разворачиваем
        val k = Exchanges.parseBybitKlines("""{"retCode":0,"result":{"list":[["3","30","0","0","31"],["2","20","0","0","21"],["1","10","0","0","11"]]}}""")!!
        assertEquals(listOf(11.0, 21.0, 31.0), k.closes)
        assertEquals(10.0, k.firstOpen, 1e-9)
    }

    @Test
    fun okxParsing() {
        val t = Exchanges.parseOkxTicker("""{"code":"0","data":[{"instId":"BTC-USDT","last":"48286.1","open24h":"47984.5"}],"msg":""}""")!!
        assertEquals(48286.1, t.price, 1e-9)
        assertEquals((48286.1 - 47984.5) / 47984.5 * 100, t.change24hPct, 1e-9)
        assertNull(Exchanges.parseOkxTicker("""{"code":"51001","data":[],"msg":"x"}"""))
        val k = Exchanges.parseOkxKlines("""{"code":"0","data":[["2","20","0","0","21","0"],["1","10","0","0","11","0"]]}""")!!
        assertEquals(listOf(11.0, 21.0), k.closes)
        assertEquals("BTC-USDT", Exchanges.okxInstId("BTCUSDT"))
    }

    @Test
    fun exchangeOrderFallback() {
        assertEquals(listOf("binance", "bybit", "okx"), Exchanges.order("binance"))
        assertEquals(listOf("okx", "binance", "bybit"), Exchanges.order("okx"))
        assertEquals(listOf("bybit", "binance", "okx"), Exchanges.order("bybit"))
        assertEquals("binance", Exchanges.normalize("kraken"))
    }

    private val btc = AssetCatalog.DEFAULT

    @Test
    fun alertOneShotAbove() {
        val a = PriceAlert(1, btc, above = true, price = 50000.0)
        val (a1, n1) = AlertEngine.evaluate(a, 49999.0, 1)
        assertFalse(n1); assertTrue(a1.enabled)
        val (a2, n2) = AlertEngine.evaluate(a1, 50001.0, 2)
        assertTrue(n2); assertFalse(a2.enabled)
        val (_, n3) = AlertEngine.evaluate(a2, 51000.0, 3)
        assertFalse(n3)
    }

    @Test
    fun alertRepeatBelowRearmsWithHysteresis() {
        var a = PriceAlert(2, btc, above = false, price = 100.0, repeat = true)
        var r = AlertEngine.evaluate(a, 99.0, 1); a = r.first; assertTrue(r.second); assertTrue(a.enabled)
        r = AlertEngine.evaluate(a, 98.0, 2); a = r.first; assertFalse(r.second) // ждёт возврата
        r = AlertEngine.evaluate(a, 100.05, 3); a = r.first; assertFalse(a.armed) // внутри гистерезиса
        r = AlertEngine.evaluate(a, 100.2, 4); a = r.first; assertTrue(a.armed)
        r = AlertEngine.evaluate(a, 99.5, 5); assertTrue(r.second)
    }

    @Test
    fun alertJsonRoundTrip() {
        val list = listOf(PriceAlert(5, AssetCatalog.GOLD_FUTURES, false, 3700.0, true), PriceAlert(6, btc, true, 60000.0))
        val back = AlertEngine.fromJson(AlertEngine.toJson(list))
        assertEquals(2, back.size)
        assertEquals(AssetCatalog.GOLD_FUTURES, back[0].asset)
        assertTrue(back[0].repeat)
        assertEquals(60000.0, back[1].price, 1e-9)
    }

    @Test
    fun pnlHistoryLogic() {
        val pts = PnlHistory.parse(listOf("1000,12.5,2", "bad", "2000,-3.0,1"))
        assertEquals(2, pts.size)
        assertEquals(-3.0, pts[1].usd, 1e-9)
        assertTrue(PnlHistory.shouldRecord(null, 0))
        assertFalse(PnlHistory.shouldRecord(PnlPoint(0, 1.0, 1), PnlHistory.MIN_STEP_MS - 1))
        assertTrue(PnlHistory.shouldRecord(PnlPoint(0, 1.0, 1), PnlHistory.MIN_STEP_MS))
        val now = PnlHistory.KEEP_MS + 10
        assertEquals(1, PnlHistory.prune(listOf(PnlPoint(0, 1.0, 1), PnlPoint(now, 2.0, 1)), now).size)
        assertEquals("1000,12.5,2", PnlHistory.format(pts[0]))
    }

    @Test
    fun favoritesQuickPicksPutFavouritesFirst() {
        val dot = Asset("DOTUSDT")
        val sol = AssetCatalog.TOP10[3]
        val picks = Favorites.quickPicks(listOf(dot, sol))
        assertEquals(listOf("DOT", "SOL", "BTC"), picks.take(3).map { it.ticker })
        assertEquals(12, picks.size) // топ-10 + золото + DOT, без повторов
        val back = Favorites.fromJson(Favorites.toJson(listOf(dot, AssetCatalog.GOLD_SPOT)))
        assertEquals(listOf(dot, AssetCatalog.GOLD_SPOT), back)
    }

    @Test
    fun pinnedFirstKeepsOrder() {
        val s = AssetCatalog.TOP10.take(4).mapIndexed { i, a -> Slot(a, pinned = i == 2 || i == 3) }
        assertEquals(listOf("SOL", "XRP", "BTC", "ETH").sorted(), s.pinnedFirst().map { it.asset.ticker }.sorted())
        assertEquals(listOf("XRP", "SOL", "BTC", "ETH"), s.pinnedFirst().map { it.asset.ticker })
    }

    @Test
    fun configJsonKeepsNewFields() {
        val c = WidgetConfig(
            slots = listOf(Slot(btc, pinned = true), Slot(AssetCatalog.TOP10[1])),
            font = "mono", textSize = "L", density = "airy",
        )
        val back = WidgetConfigJson.fromJson(WidgetConfigJson.toJson(c))!!
        assertEquals("mono", back.font); assertEquals("L", back.textSize); assertEquals("airy", back.density)
        assertTrue(back.slots[0].pinned); assertFalse(back.slots[1].pinned)
        // старый JSON v1.1 без новых полей
        val old = WidgetConfigJson.fromJson("""{"slots":[{"symbol":"ETHUSDT"}],"style":"neon"}""")!!
        assertEquals(WidgetFonts.STYLE_ID, old.font); assertEquals("M", old.textSize); assertEquals("normal", old.density)
        assertEquals("neon", old.style)
    }

    @Test
    fun textOptionsAndFitPixels() {
        assertEquals(1f, TextSizes.scale("M"), 0f)
        assertTrue(TextSizes.scale("S") < 1f && TextSizes.scale("L") > 1f)
        assertEquals("monospace", WidgetFonts.of("mono").family)
        assertNull(WidgetFonts.of("unknown").family)
        val (w, h) = CoinWidgetRenderer.fitPixels(700, 500, 100_000)
        assertTrue(w.toLong() * h <= 100_000)
        assertEquals(700.0 / 500, w.toDouble() / h, 0.02)
        assertEquals(1, RefreshEffects.direction(1.0, 2.0))
        assertEquals(-1, RefreshEffects.direction(2.0, 1.0))
        assertEquals(0, RefreshEffects.direction(Double.NaN, 1.0))
    }
}
