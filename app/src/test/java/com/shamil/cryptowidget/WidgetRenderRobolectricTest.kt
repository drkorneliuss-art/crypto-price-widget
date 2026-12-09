package com.shamil.cryptowidget

import android.content.Context
import android.widget.FrameLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Собирает RemoteViews виджета для всех стилей, количества слотов и размеров и применяет их
 * через RemoteViews.apply() — тем же механизмом (фильтр разрешённых классов + действия), что и лаунчер.
 * Именно здесь падал одиночный слот v1.1: обычный <View> в разметке ws_single_*.
 */
@RunWith(RobolectricTestRunner::class)
class WidgetRenderRobolectricTest {
    private lateinit var ctx: Context

    @Before
    fun setUp() {
        ctx = RuntimeEnvironment.getApplication()
        val prefs = Prefs(ctx)
        val closes = (0 until 42).map { 100.0 + Math.sin(it / 3.0) * 5 }
        for (a in AssetCatalog.TOP10 + listOf(AssetCatalog.GOLD_SPOT, AssetCatalog.GOLD_FUTURES)) {
            prefs.saveQuote(a.key, 47643.14, 0.3, -1.2, 4.5)
            prefs.saveQuoteCloses(a.key, false, closes.take(24))
            prefs.saveQuoteCloses(a.key, true, closes)
        }
        prefs.lastUpdateMs = System.currentTimeMillis()
    }

    private fun cfg(style: String, n: Int, font: String = WidgetFonts.STYLE_ID, size: String = "M", density: String = "normal"): WidgetConfig {
        val slots = SlotPrefill.resize(listOf(Slot()), n).mapIndexed { i, s ->
            if (i % 2 == 0) s.copy(position = SlotPosition(enabled = true, qty = 0.05, entry = 46000.0, isLong = i % 4 == 0), pinned = i == 2)
            else s.copy(label = "метка")
        }
        return WidgetConfig(slots = slots, style = style, transparency = 30, font = font, textSize = size, density = density)
    }

    private val sizes = listOf(WidgetSize(110, 60), WidgetSize(250, 110), WidgetSize(320, 220), WidgetSize(400, 800), WidgetSize(1000, 1000))

    @Test
    fun allStylesSlotsAndSizesApplyLikeLauncher() {
        var count = 0
        for (st in VisualStyle.entries) for (n in listOf(1, 2, 3, 5, 10)) for (sz in sizes) {
            val rv = CoinWidgetRenderer.build(ctx, cfg(st.id, n), sz, 42, images = true)
            val v = rv.apply(ctx, FrameLayout(ctx)) // бросит исключение, если разметка или действие недопустимы
            assertTrue(v != null)
            count++
        }
        assertEquals(6 * 5 * sizes.size, count)
    }

    @Test
    fun singleSlotShowsPriceBadgeAndPnl() {
        for (st in VisualStyle.entries) {
            val rv = CoinWidgetRenderer.build(ctx, cfg(st.id, 1), WidgetSize(320, 220), 7, images = true)
            val root = rv.apply(ctx, FrameLayout(ctx))
            val price = root.findViewById<android.widget.TextView>(R.id.s_price).text.toString()
            assertTrue("price in ${st.id}: $price", price.contains("47") && price.startsWith("$"))
            val badge = root.findViewById<android.widget.TextView>(R.id.s_badge)
            assertEquals(android.view.View.VISIBLE, badge.visibility)
            assertTrue(badge.text.toString().contains("LONG"))
            val pnl = root.findViewById<android.widget.TextView>(R.id.s_pnl)
            assertTrue("pnl in ${st.id}: ${pnl.text}", pnl.text.toString().contains("$"))
            assertTrue(root.findViewById<android.widget.TextView>(R.id.s_c24h).text.toString().contains("24ч"))
            assertTrue(root.findViewById<android.widget.TextView>(R.id.s_c7d).text.toString().contains("7д"))
        }
    }

    @Test
    fun fontsSizesAndDensitiesApply() {
        for (f in WidgetFonts.ALL) for (ts in listOf("S", "M", "L")) for (d in listOf("compact", "normal", "airy")) {
            CoinWidgetRenderer.build(ctx, cfg("glass", 1, f.id, ts, d), WidgetSize(320, 220), 3, images = true).apply(ctx, FrameLayout(ctx))
            CoinWidgetRenderer.build(ctx, cfg("terminal", 5, f.id, ts, d), WidgetSize(320, 220), 3, images = true).apply(ctx, FrameLayout(ctx))
        }
    }

    @Test
    fun pinnedSlotIsFirstRow() {
        val rv = CoinWidgetRenderer.build(ctx, cfg("flat", 5), WidgetSize(330, 250), 9, images = true)
        val root = rv.apply(ctx, FrameLayout(ctx))
        // в cfg(): слот с индексом 2 (XRP) закреплён
        assertEquals("XRP", root.findViewById<android.widget.TextView>(R.id.r0_ticker).text.toString())
    }

    @Test
    fun bitmapsStayWithinBudget() {
        for (st in VisualStyle.entries) for (sz in sizes) {
            val rv = android.widget.RemoteViews(ctx.packageName, CoinWidgetRenderer.layoutFor(cfg(st.id, 1)))
            val sink = RemoteViewsSink(rv)
            CoinWidgetRenderer.bind(ctx, sink, cfg(st.id, 1), sz)
            assertTrue("${st.id} $sz: ${sink.bitmapBytes}", sink.bitmapBytes <= CoinWidgetRenderer.BITMAP_BUDGET_BYTES + 50_000)
        }
    }

    @Test
    fun fallbackLayoutApplies() {
        val rv = CoinWidgetRenderer.buildFallback(ctx, cfg("glass", 3), 5)
        val root = rv.apply(ctx, FrameLayout(ctx))
        assertTrue(root.findViewById<android.widget.TextView>(R.id.fb_body).text.toString().contains("$"))
    }
}

@RunWith(RobolectricTestRunner::class)
class WidgetUpdateRobolectricTest {
    @Test
    fun updateThroughAppWidgetManagerForOneSlot() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        val mgr = android.appwidget.AppWidgetManager.getInstance(ctx)
        val shadow = org.robolectric.Shadows.shadowOf(mgr)
        val id = shadow.createWidget(CryptoWidgetProvider::class.java, R.layout.ws_single_glass)
        Prefs(ctx).saveWidgetConfig(id, WidgetConfig(slots = listOf(Slot(AssetCatalog.DEFAULT,
            position = SlotPosition(enabled = true, qty = 0.1, entry = 40000.0, isLong = false))), style = "neon"))
        Prefs(ctx).saveQuote(AssetCatalog.DEFAULT.key, 47000.0, 0.1, 0.2, 0.3)
        CoinWidgetRenderer.update(ctx, mgr, id)
        val view = shadow.getViewFor(id)
        val badge = view.findViewById<android.widget.TextView>(R.id.s_badge)
        assertTrue("badge: ${badge?.text}", badge != null && badge.text.toString().contains("SHORT"))
        val pnl = view.findViewById<android.widget.TextView>(R.id.s_pnl).text.toString()
        assertTrue(pnl, pnl.contains("−$700") || pnl.contains("-$700"))
    }
}
