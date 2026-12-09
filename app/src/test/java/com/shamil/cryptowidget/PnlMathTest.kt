package com.shamil.cryptowidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PnlMathTest {
    private val eps = 1e-9

    @Test fun longProfit() {
        val usd = PnlMath.pnlUsd(current = 110.0, entry = 100.0, qty = 2.0, isLong = true)
        assertEquals(20.0, usd, eps)
        assertEquals(10.0, PnlMath.pnlPercent(usd, 100.0, 2.0), eps)
    }

    @Test fun longLoss() {
        val usd = PnlMath.pnlUsd(current = 90.0, entry = 100.0, qty = 0.5, isLong = true)
        assertEquals(-5.0, usd, eps)
        assertEquals(-10.0, PnlMath.pnlPercent(usd, 100.0, 0.5), eps)
    }

    @Test fun shortProfit() {
        val usd = PnlMath.pnlUsd(current = 90.0, entry = 100.0, qty = 3.0, isLong = false)
        assertEquals(30.0, usd, eps)
        assertEquals(10.0, PnlMath.pnlPercent(usd, 100.0, 3.0), eps)
    }

    @Test fun shortLoss() {
        val usd = PnlMath.pnlUsd(current = 120.0, entry = 100.0, qty = 1.5, isLong = false)
        assertEquals(-30.0, usd, eps)
        assertEquals(-20.0, PnlMath.pnlPercent(usd, 100.0, 1.5), eps)
    }

    @Test fun computeSkipsClosedOrInvalidPositions() {
        assertNull(PnlMath.compute(100.0, Position(open = false, qty = 1.0, entry = 90.0)))
        assertNull(PnlMath.compute(100.0, Position(open = true, qty = 0.0, entry = 90.0)))
        assertNull(PnlMath.compute(100.0, Position(open = true, qty = 1.0, entry = 0.0)))
        val r = PnlMath.compute(47500.0, Position(open = true, qty = 0.01, entry = 47000.0, isLong = true))!!
        assertEquals(5.0, r.usd, eps)
    }

    @Test fun parseDecimalAcceptsCommaAndDot() {
        assertEquals(1.5, PnlMath.parseDecimal("1,5")!!, eps)
        assertEquals(1.5, PnlMath.parseDecimal("1.5")!!, eps)
        assertEquals(47456.79, PnlMath.parseDecimal(" 47 456,79 ")!!, eps)
        assertEquals(0.025, PnlMath.parseDecimal("0,025")!!, eps)
        assertNull(PnlMath.parseDecimal(""))
        assertNull(PnlMath.parseDecimal("abc"))
        assertNull(PnlMath.parseDecimal("1.2.3"))
        assertNull(PnlMath.parseDecimal(null))
    }
}
