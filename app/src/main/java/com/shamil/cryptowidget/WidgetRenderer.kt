package com.shamil.cryptowidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews

object WidgetRenderer {
    // Пороги ширины виджета (dp): сначала прячем 7д, затем 24ч.
    private const val SHOW_7D_MIN_WIDTH = 320
    private const val SHOW_24H_MIN_WIDTH = 275

    fun updateAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, CryptoWidgetProvider::class.java))
        for (id in ids) update(context, mgr, id)
    }

    fun update(context: Context, mgr: AppWidgetManager, widgetId: Int) {
        val opts = mgr.getAppWidgetOptions(widgetId)
        val views = build(context, opts)
        mgr.updateAppWidget(widgetId, views)
    }

    fun build(context: Context, opts: Bundle?): RemoteViews {
        val prefs = Prefs(context)
        val views = RemoteViews(context.packageName, R.layout.widget_crypto)
        val dm = context.resources.displayMetrics
        val density = dm.density

        val (wDp, hDp) = sizeDp(opts, context.resources.configuration.orientation)
        val show7d = wDp >= SHOW_7D_MIN_WIDTH
        val show24h = wDp >= SHOW_24H_MIN_WIDTH

        views.setViewVisibility(R.id.label_7d, if (show7d) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.label_24h, if (show24h) View.VISIBLE else View.GONE)

        // Размер sparkline-битмапа: маленький, чтобы не превысить лимит RemoteViews.
        val chartCols = (if (show7d) 1 else 0) + (if (show24h) 1 else 0)
        val chartWdp = if (chartCols == 2) (wDp - 150) / 2f else (wDp - 150).toFloat()
        val bmpScale = density.coerceAtMost(1.5f)
        val bmpW = (chartWdp.coerceIn(50f, 170f) * bmpScale).toInt()
        val rowHdp = ((hDp - 44) / 4f).coerceIn(24f, 70f)
        val bmpH = ((rowHdp - 10f).coerceIn(18f, 44f) * bmpScale).toInt()

        for (c in Coin.ALL) {
            val ids = CoinIds.of(c)
            views.setTextViewText(ids.ticker, c.ticker)
            val price = prefs.price(c)
            views.setTextViewText(ids.price, Format.price(c, price))

            val chg = prefs.changePct(c)
            views.setTextViewText(ids.pct, Format.percent(chg))
            views.setInt(ids.pct, "setBackgroundResource", chipFor(chg))

            val pnl = PnlMath.compute(price, prefs.position(c))
            if (pnl != null) {
                views.setViewVisibility(ids.pnl, View.VISIBLE)
                views.setTextViewText(ids.pnl, Format.pnlLine(pnl))
                views.setTextColor(ids.pnl, softColor(pnl.usd))
            } else {
                views.setViewVisibility(ids.pnl, View.GONE)
            }

            bindSpark(views, ids.spark24h, show24h, prefs.closes(c, weekly = false), bmpW, bmpH, bmpScale)
            bindSpark(views, ids.spark7d, show7d, prefs.closes(c, weekly = true), bmpW, bmpH, bmpScale)
        }

        val total = PnlSummary.total(prefs)
        if (total.count > 0) {
            views.setViewVisibility(R.id.total_pnl, View.VISIBLE)
            views.setTextViewText(R.id.total_pnl, "Итого PNL " + Format.usdSigned(total.usd))
            views.setTextColor(R.id.total_pnl, softColor(total.usd))
        } else {
            views.setViewVisibility(R.id.total_pnl, View.GONE)
        }

        val time = Format.time(prefs.lastUpdateMs)
        val status = when {
            prefs.lastUpdateMs <= 0L && prefs.lastError -> "нет сети"
            prefs.lastUpdateMs <= 0L -> "загрузка…"
            prefs.lastError -> "нет сети · $time"
            else -> "обновлено $time"
        }
        views.setTextViewText(R.id.status_time, status)
        // Динамический цвет (Material You) — лёгкий оттенок стекла, Android 12+.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && prefs.dynamicColor) {
            val tint = context.getColor(android.R.color.system_accent1_200)
            val tinted = (tint and 0x00FFFFFF) or 0x40000000
            views.setColorStateList(R.id.widget_card, "setBackgroundTintList", ColorStateList.valueOf(tinted))
        }

        // Нажатие на виджет — принудительное обновление.
        val refresh = Intent(context, CryptoWidgetProvider::class.java).setAction(CryptoWidgetProvider.ACTION_REFRESH)
        val pi = PendingIntent.getBroadcast(
            context, 1, refresh,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, pi)
        return views
    }

    private fun bindSpark(views: RemoteViews, id: Int, show: Boolean, values: List<Double>, w: Int, h: Int, scale: Float) {
        if (!show) {
            views.setViewVisibility(id, View.GONE)
            return
        }
        views.setViewVisibility(id, View.VISIBLE)
        val bmp: Bitmap = SparklineRenderer.render(values, w, h, scale)
        views.setImageViewBitmap(id, bmp)
    }

    private fun chipFor(v: Double): Int = when {
        v.isNaN() -> R.drawable.chip_neutral
        v >= 0 -> R.drawable.chip_green
        else -> R.drawable.chip_red
    }

    fun softColor(v: Double): Int = if (v >= 0) 0xFF7BE3BB.toInt() else 0xFFFF9BAA.toInt()

    /** Оценка текущего размера виджета в dp по options. */
    private fun sizeDp(opts: Bundle?, orientation: Int): Pair<Int, Int> {
        if (opts == null) return 320 to 250
        val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        val portrait = orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE
        var w = if (portrait) minW else maxW
        var h = if (portrait) maxH else minH
        if (w <= 0) w = maxOf(minW, maxW)
        if (h <= 0) h = maxOf(minH, maxH)
        if (w <= 0) w = 320
        if (h <= 0) h = 250
        return w to h
    }
}
