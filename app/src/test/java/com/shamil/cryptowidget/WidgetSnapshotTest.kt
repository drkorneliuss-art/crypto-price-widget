package com.shamil.cryptowidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Снимки настоящих разметок виджета (RemoteViews.apply + отрисовка в Bitmap) без устройства.
 * Запуск: ./gradlew testDebugUnitTest -Dsnapshots=… (см. README). По умолчанию пропускается.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "xxhdpi")
class WidgetSnapshotTest {
    @Test
    fun renderSnapshots() {
        val outDir = System.getenv("WIDGET_SNAPSHOT_DIR") ?: ""
        assumeTrue(outDir.isNotEmpty())
        val out = File(outDir).also { it.mkdirs() }
        val ctx: Context = RuntimeEnvironment.getApplication()
        val prefs = Prefs(ctx)
        val data = mapOf("BTCUSDT" to doubleArrayOf(47643.14, 0.30, 0.50, -20.67), "ETHUSDT" to doubleArrayOf(1421.17, -0.05, -1.88, -15.10),
            "XRPUSDT" to doubleArrayOf(0.7866, -0.29, -0.91, -17.10), "SOLUSDT" to doubleArrayOf(59.56, -0.05, -0.52, -17.90),
            "BNBUSDT" to doubleArrayOf(446.71, 0.38, -1.03, -21.34), "PAXGUSDT" to doubleArrayOf(3742.51, -0.57, -0.47, 4.04))
        val closes24 = (0 until 24).map { 47000 + Math.sin(it / 2.5) * 500 + it * 20.0 }
        val closes7 = (0 until 42).map { 52000 - it * 120 + Math.cos(it / 3.0) * 600 }
        for ((sym, v) in data) {
            prefs.saveQuote(sym, v[0], v[1], v[2], v[3])
            prefs.saveQuoteCloses(sym, false, closes24)
            prefs.saveQuoteCloses(sym, true, closes7)
        }
        prefs.lastUpdateMs = System.currentTimeMillis()
        val d = ctx.resources.displayMetrics.density

        fun shot(name: String, cfg: WidgetConfig, wDp: Int, hDp: Int) {
            val rv = CoinWidgetRenderer.build(ctx, cfg, WidgetSize(wDp, hDp), 1, images = true)
            val parent = FrameLayout(ctx)
            val v = rv.apply(ctx, parent)
            val w = (wDp * d).toInt(); val h = (hDp * d).toInt()
            v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            v.layout(0, 0, w, h)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bmp))
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }

        val btcLong = Slot(AssetCatalog.DEFAULT, position = SlotPosition(enabled = true, qty = 0.05, entry = 46000.0, isLong = true))
        for (st in VisualStyle.entries) shot("single_${st.id}", WidgetConfig(slots = listOf(btcLong), style = st.id), 330, 220)
        shot("single_small", WidgetConfig(slots = listOf(btcLong)), 160, 90)
        val five = listOf(
            btcLong, Slot(AssetCatalog.TOP10[1], position = SlotPosition(enabled = true, qty = 1.0, entry = 1500.0, isLong = false)),
            Slot(AssetCatalog.TOP10[2]), Slot(AssetCatalog.TOP10[3], pinned = true), Slot(AssetCatalog.GOLD_SPOT),
        )
        shot("rows5_pinned_glass", WidgetConfig(slots = five), 330, 250)
        for (f in listOf("serif", "mono", "condensed", "light"))
            shot("font_$f", WidgetConfig(slots = listOf(btcLong), font = f, style = "flat"), 330, 220)
        shot("size_L_airy", WidgetConfig(slots = listOf(btcLong), textSize = "L", density = "airy", style = "gradient"), 330, 220)
        shot("size_S_compact", WidgetConfig(slots = five, textSize = "S", density = "compact", style = "neon"), 330, 250)
        val ten = SlotPrefill.resize(listOf(btcLong), 10)
        for ((sym, v) in mapOf("DOGEUSDT" to 0.04831, "ADAUSDT" to 0.1275, "TRXUSDT" to 0.2686, "LINKUSDT" to 7.187, "AVAXUSDT" to 5.65))
            prefs.saveQuote(sym, v, 0.08, -1.3, -14.1)
        shot("rows10_full_outline", WidgetConfig(slots = ten, style = "outline", font = "condensed"), 400, 760)

        // экраны приложения
        PriceAlerts.save(ctx, listOf(
            PriceAlert(1, AssetCatalog.DEFAULT, true, 50000.0, repeat = true),
            PriceAlert(2, AssetCatalog.TOP10[1], false, 1350.0),
            PriceAlert(3, AssetCatalog.GOLD_SPOT, true, 3700.0, enabled = false, armed = false, lastFiredMs = System.currentTimeMillis() - 3_600_000, lastFiredPrice = 3701.2),
        ))
        Favorites.toggle(ctx, AssetCatalog.TOP10[3]); Favorites.toggle(ctx, Asset("DOTUSDT"))
        val now = System.currentTimeMillis()
        val pts = (0 until 7 * 96).map { i -> PnlPoint(now - (7 * 96 - i) * 15 * 60_000L, 60 + 90 * Math.sin(i / 70.0) + i * 0.12, 2) }
        java.io.File(ctx.filesDir, "pnl_history.csv").writeText(pts.joinToString("\n", postfix = "\n") { PnlHistory.format(it) })
        fun screen(name: String, cls: Class<out android.app.Activity>, hDp: Int) {
            val act = org.robolectric.Robolectric.buildActivity(cls).setup().get()
            val root = act.window.decorView
            val w = (400 * d).toInt(); val h = (hDp * d).toInt()
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bmp))
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        screen("app_alerts", AlertsActivity::class.java, 860)
        screen("app_pnl_history", PnlHistoryActivity::class.java, 860)
        screen("app_main", MainActivity::class.java, 1500)
    }
}
