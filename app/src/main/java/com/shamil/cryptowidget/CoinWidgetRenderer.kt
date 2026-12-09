package com.shamil.cryptowidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.RemoteViews

/** Уровни размера виджета. */
enum class SizeTier { SMALL, MEDIUM, LARGE, FULL }

data class WidgetSize(val wDp: Int, val hDp: Int) {
    val tier: SizeTier
        get() = when {
            wDp >= 330 && hDp >= 420 -> SizeTier.FULL
            wDp >= 280 && hDp >= 170 -> SizeTier.LARGE
            wDp >= 200 || hDp >= 140 -> SizeTier.MEDIUM
            else -> SizeTier.SMALL
        }
}

/** Отрисовка виджета «Крипто: монета» (1–10 слотов) во всех визуальных стилях. */
object CoinWidgetRenderer {

    fun updateAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        for (id in WidgetRegistry.widgetIds(context)) update(context, mgr, id)
    }

    fun update(context: Context, mgr: AppWidgetManager, widgetId: Int) {
        try {
            val cfg = WidgetRegistry.config(context, widgetId)
            val size = sizeOf(context, mgr.getAppWidgetOptions(widgetId))
            val style = VisualStyle.of(cfg.style)
            val layout = if (cfg.slots.size <= 1) style.singleLayout else style.rowsLayout
            val rv = RemoteViews(context.packageName, layout)
            bind(context, RemoteViewsSink(rv), cfg, size)
            attachClicks(context, rv, widgetId)
            mgr.updateAppWidget(widgetId, rv)
        } catch (e: Exception) {
            android.util.Log.w("CoinWidgetRenderer", "update failed", e)
        }
    }

    fun layoutFor(cfg: WidgetConfig): Int {
        val style = VisualStyle.of(cfg.style)
        return if (cfg.slots.size <= 1) style.singleLayout else style.rowsLayout
    }

    fun sizeOf(context: Context, opts: Bundle?): WidgetSize {
        if (opts == null) return WidgetSize(250, 110)
        val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        val portrait = context.resources.configuration.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE
        var w = if (portrait) minW else maxW
        var h = if (portrait) maxH else minH
        if (w <= 0) w = maxOf(minW, maxW)
        if (h <= 0) h = maxOf(minH, maxH)
        if (w <= 0) w = 250
        if (h <= 0) h = 110
        return WidgetSize(w, h)
    }

    private fun attachClicks(context: Context, rv: RemoteViews, widgetId: Int) {
        val edit = Intent(context, CoinConfigActivity::class.java)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .putExtra(CoinConfigActivity.EXTRA_EDIT, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(
            context, 10_000 + widgetId, edit,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        rv.setOnClickPendingIntent(WIds.widget_root, pi)
        rv.setOnClickPendingIntent(WIds.btn_edit, pi)
    }

    /** Заполняет любой sink (виджет или предпросмотр). */
    fun bind(context: Context, sink: WidgetSink, cfg: WidgetConfig, size: WidgetSize) {
        val prefs = Prefs(context)
        val theme = StyleThemes.resolve(context, cfg)
        val density = context.resources.displayMetrics.density

        // фон
        // фон — гладкие градиенты, поэтому маленький битмап, растянутый fitXY, экономит память RemoteViews
        val scale = 0.6f
        val bw = (size.wDp * scale).toInt().coerceIn(60, 420)
        val bh = (size.hDp * scale).toInt().coerceIn(40, 420)
        sink.image(WIds.bg_image, BackgroundRenderer.render(theme, cfg.transparency, bw, bh, scale))

        if (cfg.slots.size <= 1) bindSingle(context, sink, cfg, size, theme)
        else bindRows(context, sink, cfg, size, theme)

        val time = Format.time(prefs.lastUpdateMs)
        val status = when {
            prefs.lastUpdateMs <= 0L && prefs.lastError -> "нет сети"
            prefs.lastUpdateMs <= 0L -> "загрузка…"
            prefs.lastError -> "нет сети · $time"
            else -> "обновлено $time"
        }
        sink.text(WIds.status_time, if (theme.style == VisualStyle.TERMINAL) "[$status]" else status)
        sink.textColor(WIds.status_time, theme.textSecondary)
        sink.textColor(WIds.btn_edit, theme.textSecondary)
    }

    private fun pctText(prefix: String, v: Double, terminal: Boolean): String {
        val p = Format.percent(v)
        return if (prefix.isEmpty()) p else "$prefix $p"
    }

    private fun pctColor(v: Double, theme: StyleTheme): Int = when {
        v.isNaN() -> theme.textSecondary
        v >= 0 -> theme.up
        else -> theme.down
    }

    // ---------------- Одиночный слот ----------------

    private fun bindSingle(context: Context, sink: WidgetSink, cfg: WidgetConfig, size: WidgetSize, theme: StyleTheme) {
        val prefs = Prefs(context)
        val slot = cfg.slots.firstOrNull() ?: Slot()
        val a = slot.asset
        val tier = size.tier

        val tickerText = if (a.gold) (if (size.wDp < 220) "XAU" else a.displayName) else a.ticker
        sink.text(WIds.s_ticker, if (theme.style == VisualStyle.TERMINAL) "> $tickerText" else tickerText)
        sink.textColor(WIds.s_ticker, if (theme.style == VisualStyle.TERMINAL) theme.textPrimary else theme.textPrimary)

        if (slot.label.isNotBlank() && tier != SizeTier.SMALL) {
            sink.visible(WIds.s_label, true)
            sink.text(WIds.s_label, slot.label)
            sink.textColor(WIds.s_label, theme.textSecondary)
        } else sink.visible(WIds.s_label, false)

        val pos = slot.position
        if (pos.enabled && tier != SizeTier.SMALL) {
            sink.visible(WIds.s_badge, true)
            val b = if (pos.isLong) "LONG" else "SHORT"
            sink.text(WIds.s_badge, if (theme.style == VisualStyle.TERMINAL) "[$b]" else b)
            sink.textColor(WIds.s_badge, theme.accent)
            sink.background(WIds.s_badge, badgeBg(theme))
        } else sink.visible(WIds.s_badge, false)

        val price = prefs.qPrice(a.key)
        sink.text(WIds.s_price, Format.priceFor(a, price))
        sink.textColor(WIds.s_price, theme.textPrimary)
        sink.textSizeSp(WIds.s_price, when {
            size.wDp < 160 -> 18f
            tier == SizeTier.FULL -> 40f
            else -> 28f
        })

        val c1h = prefs.q1h(a.key); val c24 = prefs.q24h(a.key); val c7 = prefs.q7d(a.key)
        val show1h = size.wDp >= 230 && tier != SizeTier.SMALL
        sink.visible(WIds.s_c1h, show1h)
        sink.text(WIds.s_c1h, "1ч " + Format.percent(c1h))
        sink.textColor(WIds.s_c1h, pctColor(c1h, theme))
        sink.text(WIds.s_c24h, "24ч " + Format.percent(c24))
        sink.textColor(WIds.s_c24h, if (theme.chipFilled) theme.textPrimary else pctColor(c24, theme))
        sink.background(WIds.s_c24h, chipBg(theme, c24))
        val show7 = size.wDp >= 180 && size.hDp >= 100
        sink.visible(WIds.s_c7d, show7)
        sink.text(WIds.s_c7d, "7д " + Format.percent(c7))
        sink.textColor(WIds.s_c7d, pctColor(c7, theme))

        // PNL
        val pnl = WidgetRegistry.slotPnl(prefs, slot)
        val showPnl = pnl != null && tier != SizeTier.SMALL
        sink.visible(WIds.s_pnl_block, showPnl)
        if (pnl != null) {
            sink.text(WIds.s_pnl, Format.pnlLine(pnl))
            sink.textColor(WIds.s_pnl, if (pnl.usd >= 0) theme.up else theme.down)
            val qty = pos.effectiveQty
            val meta = "вход " + Format.priceFor(a, pos.entry) + " · " + Format.qty(roundQty(qty)) + " " + a.ticker +
                (if (pos.mode == PositionMode.AMOUNT) " · " + Format.qty(pos.amount) + " " + pos.fiat.code else "")
            sink.text(WIds.s_meta, meta)
            sink.textColor(WIds.s_meta, theme.textSecondary)
        }

        // Графики: small — нет; medium — 24ч; large/full — 24ч + 7д
        val show24 = tier != SizeTier.SMALL
        val show7dChart = tier == SizeTier.LARGE || tier == SizeTier.FULL
        sink.visible(WIds.s_charts, show24)
        sink.visible(WIds.s_chart24_box, show24)
        sink.visible(WIds.s_chart7_box, show7dChart)
        if (show24) {
            val bmpScale = densityScale(context)
            val charts = (if (show7dChart) 2 else 1)
            val cw = ((size.wDp - 32) / charts * bmpScale).toInt().coerceIn(40, 700)
            val ch = ((size.hDp - 110).coerceIn(24, 400) * bmpScale).toInt().coerceIn(20, 500)
            sink.image(WIds.s_spark24, spark(prefs.quoteCloses(a.key, false), cw, ch, bmpScale, theme))
            if (show7dChart) sink.image(WIds.s_spark7, spark(prefs.quoteCloses(a.key, true), cw, ch, bmpScale, theme))
        }
    }

    // ---------------- Несколько слотов ----------------

    private fun bindRows(context: Context, sink: WidgetSink, cfg: WidgetConfig, size: WidgetSize, theme: StyleTheme) {
        val prefs = Prefs(context)
        val slots = cfg.slots.take(10)
        val n = slots.size
        val tier = size.tier
        val terminal = theme.style == VisualStyle.TERMINAL

        // Колонки: на узких сначала прячем 1ч, затем 7д
        val show1h = size.wDp >= 270
        val show7d = size.wDp >= 215
        val inlineSpark = tier == SizeTier.FULL && size.wDp >= 360
        sink.visible(WIds.col_header, n >= 3)
        sink.visible(WIds.h_1h, show1h)
        sink.visible(WIds.h_7d, show7d)
        sink.visible(WIds.h_spark, inlineSpark)

        // Размер шрифта строк по высоте
        val rowH = (size.hDp - 34f) / n
        val base = when {
            tier == SizeTier.FULL -> 18f
            rowH >= 34 -> 14f
            rowH >= 26 -> 12f
            rowH >= 20 -> 11f
            else -> 9.5f
        }
        val bmpScale = densityScale(context)

        for (i in 0 until 10) {
            val r = WIds.rows[i]
            if (i >= n) {
                sink.visible(r.container, false)
                continue
            }
            sink.visible(r.container, true)
            val slot = slots[i]
            val a = slot.asset
            var tick = a.ticker
            if (terminal) tick = "| $tick"
            sink.text(r.ticker, tick)
            sink.textColor(r.ticker, theme.textPrimary)
            sink.textSizeSp(r.ticker, base)
            if (slot.label.isNotBlank() && (tier == SizeTier.LARGE || tier == SizeTier.FULL) && rowH >= 30) {
                sink.visible(r.sub, true)
                sink.text(r.sub, slot.label)
                sink.textColor(r.sub, theme.textSecondary)
            } else sink.visible(r.sub, false)

            sink.text(r.price, Format.priceFor(a, prefs.qPrice(a.key)))
            sink.textColor(r.price, theme.textPrimary)
            // размер подбирает autoSize в разметке (цена не должна налезать на соседние колонки)

            sink.visible(r.h1, show1h)
            val c1 = prefs.q1h(a.key)
            sink.text(r.h1, Format.percent(c1))
            sink.textColor(r.h1, pctColor(c1, theme))
            sink.textSizeSp(r.h1, base - 1f)

            val c24 = prefs.q24h(a.key)
            sink.text(r.h24, Format.percent(c24))
            sink.textColor(r.h24, pctColor(c24, theme))
            sink.textSizeSp(r.h24, base - 1f)

            sink.visible(r.d7, show7d)
            val c7 = prefs.q7d(a.key)
            sink.text(r.d7, Format.percent(c7))
            sink.textColor(r.d7, pctColor(c7, theme))
            sink.textSizeSp(r.d7, base - 1f)

            val pnl = WidgetRegistry.slotPnl(prefs, slot)
            if (pnl == null) {
                sink.text(r.pnl, "—")
                sink.textColor(r.pnl, theme.textSecondary)
            } else {
                val withPct = size.wDp >= 330
                sink.text(r.pnl, Format.usdSigned(pnl.usd) + if (withPct) " (" + Format.percent(pnl.percent) + ")" else "")
                sink.textColor(r.pnl, if (pnl.usd >= 0) theme.up else theme.down)
            }
            // размер PNL подбирает autoSize в разметке

            sink.visible(r.spark, inlineSpark)
            if (inlineSpark) {
                val sw = (44 * bmpScale).toInt()
                val sh = (rowH.coerceIn(14f, 60f) * bmpScale).toInt()
                sink.image(r.spark, spark(prefs.quoteCloses(a.key, false), sw, sh, bmpScale, theme))
            }
        }

        // Итоговый PNL
        val total = WidgetRegistry.widgetPnl(context, cfg)
        val title = if (terminal) "== КРИПТО [${n}] ==" else "Крипто · $n"
        if (total.positions > 0) {
            sink.text(WIds.total_pnl, (if (tier == SizeTier.FULL || n >= 3) "Итого PNL " else "PNL ") + Format.usdSigned(total.usd))
            sink.textColor(WIds.total_pnl, if (total.usd >= 0) theme.up else theme.down)
        } else {
            sink.text(WIds.total_pnl, title)
            sink.textColor(WIds.total_pnl, theme.textSecondary)
        }
    }

    // ---------------- helpers ----------------

    private fun densityScale(context: Context) = context.resources.displayMetrics.density.coerceAtMost(1.5f)

    private fun spark(values: List<Double>, w: Int, h: Int, scale: Float, theme: StyleTheme): Bitmap =
        SparklineRenderer.render(values, w, h, scale, theme.up, theme.down, theme.style == VisualStyle.NEON)

    private fun chipBg(theme: StyleTheme, v: Double): Int = when {
        !theme.chipFilled -> if (theme.style == VisualStyle.OUTLINE || theme.style == VisualStyle.NEON) R.drawable.chip_outline else 0
        v.isNaN() -> R.drawable.chip_neutral
        v >= 0 -> R.drawable.chip_green
        else -> R.drawable.chip_red
    }

    private fun badgeBg(theme: StyleTheme): Int = when (theme.style) {
        VisualStyle.TERMINAL -> 0
        VisualStyle.OUTLINE, VisualStyle.NEON -> R.drawable.chip_outline
        else -> R.drawable.chip_neutral
    }

    private fun roundQty(q: Double): Double = Math.round(q * 1e6) / 1e6
}
