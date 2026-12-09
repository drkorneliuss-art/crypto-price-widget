package com.shamil.cryptowidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V11Test {
    private val eps = 1e-6

    @Test fun normalizeSymbols() {
        assertEquals("BTCUSDT", SymbolNormalizer.normalize("btc"))
        assertEquals("BTCUSDT", SymbolNormalizer.normalize("BTCUSDT"))
        assertEquals("BTCUSDT", SymbolNormalizer.normalize(" btc/usdt "))
        assertEquals("DOGEUSDT", SymbolNormalizer.normalize("doge-usdt"))
        assertEquals("PAXGUSDT", SymbolNormalizer.normalize("xau"))
        assertEquals("PAXGUSDT", SymbolNormalizer.normalize("Gold"))
        assertNull(SymbolNormalizer.normalize(""))
        assertNull(SymbolNormalizer.normalize("USDT"))
        assertNull(SymbolNormalizer.normalize("bt c!"))
        assertTrue(SymbolNormalizer.toAsset("xau")!!.gold)
    }

    @Test fun slotPrefillOrderAndSkipUsed() {
        val existing = listOf(Slot(Asset("ETHUSDT")), Slot(AssetCatalog.GOLD_SPOT))
        val five = SlotPrefill.resize(existing, 5)
        assertEquals(listOf("ETH", "XAU", "BTC", "XRP", "SOL"), five.map { it.asset.ticker })
        val ten = SlotPrefill.resize(five, 10)
        assertEquals(10, ten.size)
        assertEquals(listOf("ETH", "XAU", "BTC", "XRP", "SOL", "BNB", "DOGE", "ADA", "TRX", "LINK"), ten.map { it.asset.ticker })
        assertEquals(3, SlotPrefill.resize(ten, 3).size)
        assertEquals(1, SlotPrefill.resize(ten, 0).size)
    }

    @Test fun modeBQtyFromRubAmountLong() {
        // 83 000 RUB при курсе 83 RUB/USD = 1000 USD; цена входа 50 000 → 0.02 BTC
        val qty = PositionMath.qtyFromAmount(83_000.0, Fiat.RUB, 83.0, 50_000.0)
        assertEquals(0.02, qty, eps)
        // long, цена 55 000 → PNL = 100 USD
        val pnl = PnlMath.pnlUsd(55_000.0, 50_000.0, qty, isLong = true)
        assertEquals(100.0, pnl, eps)
        assertEquals(10.0, PnlMath.pnlPercent(pnl, 50_000.0, qty), eps)
    }

    @Test fun modeBQtyFromRubAmountShort() {
        val qty = PositionMath.qtyFromAmount(166_000.0, Fiat.RUB, 83.0, 2_000.0) // 2000 USD / 2000 = 1 ETH
        assertEquals(1.0, qty, eps)
        // short: цена упала до 1800 → прибыль 200 USD
        assertEquals(200.0, PnlMath.pnlUsd(1800.0, 2000.0, qty, isLong = false), eps)
        // short: цена выросла до 2200 → убыток 200 USD
        assertEquals(-200.0, PnlMath.pnlUsd(2200.0, 2000.0, qty, isLong = false), eps)
    }

    @Test fun modeBEurAndUsd() {
        // 920 EUR при курсе 0.92 EUR/USD = 1000 USD
        assertEquals(1000.0, PositionMath.amountUsd(920.0, Fiat.EUR, 0.92), eps)
        assertEquals(250.0, PositionMath.amountUsd(250.0, Fiat.USDT, 1.0), eps)
    }

    @Test fun slotPositionEffectiveQtyUsesMode() {
        val p = SlotPosition(enabled = true, mode = PositionMode.AMOUNT, amount = 83_000.0, fiat = Fiat.RUB, fxRate = 83.0, entry = 50_000.0)
        assertEquals(0.02, p.effectiveQty, eps)
        assertTrue(p.isActive)
        val q = SlotPosition(enabled = true, mode = PositionMode.QTY, qty = 0.5, entry = 100.0)
        assertEquals(0.5, q.effectiveQty, eps)
    }

    @Test fun sevenDayChangeFromKlines() {
        // первая свеча открылась на 100, последняя закрылась на 110 → +10%
        assertEquals(10.0, ChangeMath.sevenDayFromKlines(100.0, 110.0), eps)
        assertEquals(-20.0, ChangeMath.sevenDayFromKlines(50.0, 40.0), eps)
        assertTrue(ChangeMath.sevenDayFromKlines(0.0, 40.0).isNaN())
    }

    @Test fun configJsonRoundTrip() {
        val cfg = WidgetConfig(
            slots = listOf(
                Slot(AssetCatalog.GOLD_FUTURES, "золото", SlotPosition(enabled = true, mode = PositionMode.AMOUNT, amount = 5000.0, fiat = Fiat.TJS, fxRate = 9.3, entry = 3700.0, isLong = false)),
                Slot(Asset("ETHUSDT")),
            ),
            transparency = 35,
            colorPreset = "purple",
            style = "neon",
        )
        val back = WidgetConfigJson.fromJson(WidgetConfigJson.toJson(cfg))!!
        assertEquals(2, back.slots.size)
        assertEquals(PriceSource.FUTURES, back.slots[0].asset.source)
        assertTrue(back.slots[0].asset.gold)
        assertEquals(Fiat.TJS, back.slots[0].position.fiat)
        assertEquals(9.3, back.slots[0].position.fxRate, eps)
        assertEquals(35, back.transparency)
        assertEquals("neon", back.style)
        assertNull(WidgetConfigJson.fromJson("not json"))
    }

    @Test fun cbrParsing() {
        val body = """{"base":"RUB","rates":{"USD":0.0125,"EUR":0.0113636,"TJS":0.125}}"""
        val m = FxRates.parseCbr(body)!!
        assertEquals(80.0, m[Fiat.RUB]!!, 1e-6)
        assertEquals(0.909, m[Fiat.EUR]!!, 1e-3)
        assertEquals(10.0, m[Fiat.TJS]!!, 1e-6)
    }

    @Test fun downsampleKeepsEnds() {
        val v = (0 until 289).map { it.toDouble() }
        val d = QuoteClient.downsample(v, 24)
        assertEquals(24, d.size)
        assertEquals(0.0, d.first(), eps)
        assertEquals(288.0, d.last(), eps)
    }
}
