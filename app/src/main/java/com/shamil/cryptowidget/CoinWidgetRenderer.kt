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

    /**
     * Подсветка цен после обновления (v1.1.1): ключ актива → направление (+1 рост, −1 падение, 0 без изменений).
     * Задаётся службой на ~0,7 с, затем виджет перерисовывается без подсветки.
     */
    @Volatile var flash: Map<String, Int> = emptyMap()

    /** Разметки, которые уже успешно применились в нашем процессе (проверка RemoteViews.apply). */
    private val validated = java.util.Collections.synchronizedSet(HashSet<Int>())

    /** Лимит на все битмапы одного обновления (фон + графики), байт. Держим заметно ниже 1 МБ. */
    const val BITMAP_BUDGET_BYTES = 900_000L

    fun update(context: Context, mgr: AppWidgetManager, widgetId: Int) {
        val cfg = try { WidgetRegistry.config(context, widgetId) } catch (e: Exception) { WidgetConfig() }
        val size = try { sizeOf(context, mgr.getAppWidgetOptions(widgetId)) } catch (e: Exception) { WidgetSize(250, 110) }
        // 1) полный вид; 2) без картинок; 3) упрощённая разметка — чтобы не было «Не удалось загрузить виджет»
        val attempts = listOf<() -> RemoteViews>(
            { build(context, cfg, size, widgetId, images = true) },
            { build(context, cfg, size, widgetId, images = false) },
            { buildFallback(context, cfg, widgetId) },
        )
        for ((i, make) in attempts.withIndex()) {
            try {
                val rv = make()
                mgr.updateAppWidget(widgetId, rv)
                if (i > 0) android.util.Log.w(TAG, "widget $widgetId: использован запасной вариант #$i")
                return
            } catch (e: Throwable) {
                android.util.Log.w(TAG, "update attempt #$i failed for widget $widgetId", e)
            }
        }
    }

    private const val TAG = "CoinWidgetRenderer"

    /** Собирает RemoteViews; при первой встрече разметки проверяет её через apply() в нашем процессе. */
    internal fun build(context: Context, cfg: WidgetConfig, size: WidgetSize, widgetId: Int, images: Boolean): RemoteViews {
        val layout = layoutFor(cfg)
        val rv = RemoteViews(context.packageName, layout)
        val sink = RemoteViewsSink(rv)
        bind(context, if (images) sink else NoImageSink(sink), cfg, size)
        if (sink.bitmapBytes > BITMAP_BUDGET_BYTES * 2) error("bitmaps too large: ${sink.bitmapBytes}")
        attachClicks(context, rv, widgetId)
        if (layout !in validated) {
            validate(context, rv)
            validated.add(layout)
        }
        return rv
    }

    /**
     * Проверка: применяем RemoteViews к временному контейнеру так же, как это делает лаунчер
     * (тот же фильтр разрешённых классов и те же действия). Ошибка → запасной вариант.
     */
    private fun validate(context: Context, rv: RemoteViews) {
        if (android.os.Looper.myLooper() == null) return
        val parent = android.widget.FrameLayout(context.applicationContext)
        rv.apply(context.applicationContext, parent)
    }

    /** Простейший вид: только текст, без картинок и сложной разметки. */
    internal fun buildFallback(context: Context, cfg: WidgetConfig, widgetId: Int): RemoteViews {
        val prefs = Prefs(context)
        val rv = RemoteViews(context.packageName, R.layout.ws_fallback)
        val lines = cfg.slots.pinnedFirst().take(10).joinToString("\n") { s ->
            val a = s.asset
            a.ticker + "  " + Format.priceFor(a, prefs.qPrice(a.key)) + "  " + Format.percent(prefs.q24h(a.key))
        }
        rv.setTextViewText(WIds.fb_title, if (cfg.slots.size <= 1) cfg.slots.firstOrNull()?.asset?.displayName ?: "Крипто: монета" else "Крипто · ${cfg.slots.size}")
        rv.setTextViewText(WIds.fb_body, lines)
        rv.setTextViewText(WIds.status_time, if (prefs.lastUpdateMs > 0) "обновлено " + Format.time(prefs.lastUpdateMs) else "загрузка…")
        attachClicks(context, rv, widgetId, withEdit = false)
        return rv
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

    private fun attachClicks(context: Context, rv: RemoteViews, widgetId: Int, withEdit: Boolean = true) {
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
        if (withEdit) rv.setOnClickPendingIntent(WIds.btn_edit, pi)
    }

    /** Заполняет любой sink (виджет или предпросмотр). */
    fun bind(context: Context, rawSink: WidgetSink, cfg: WidgetConfig, size: WidgetSize) {
        val prefs = Prefs(context)
        val theme = StyleThemes.resolve(context, cfg)
        val density = context.resources.displayMetrics.density
        // шрифт и размер текста — через span'ы (RemoteViews не умеет менять Typeface)
        val sink: WidgetSink = StyledSink(rawSink, WidgetFonts.of(cfg.font).family, TextSizes.scale(cfg.textSize), WIds.autoSizeIds)
        // отступы
        val pad = Densities.paddingDp(cfg.density, cfg.slots.size <= 1)
        sink.padding(WIds.content, (pad[0] * density).toInt(), (pad[1] * density).toInt(), (pad[2] * density).toInt(), (pad[3] * density).toInt())

        // фон
        // фон — гладкие градиенты, поэтому маленький битмап, растянутый fitXY, экономит память RemoteViews
        val scale = 0.5f
        val bw = (size.wDp * scale).toInt().coerceIn(60, 360)
        val bh = (size.hDp * scale).toInt().coerceIn(40, 360)
        val bg = BackgroundRenderer.render(theme, cfg.transparency, bw, bh, scale)
        sink.image(WIds.bg_image, bg)
        chartBudget = (BITMAP_BUDGET_BYTES - bg.byteCount).coerceAtLeast(120_000L)

        if (cfg.slots.size <= 1) bindSingle(context, sink, cfg, size, theme)
        else bindRows(context, sink, cfg, size, theme)

        val time = Format.time(prefs.lastUpdateMs)
        val status = when {
            prefs.lastUpdateMs <= 0L && prefs.lastError -> "нет сети"
            prefs.lastUpdateMs <= 0L -> "загрузка…"
            prefs.lastError -> "нет сети · $time"
            else -> "обновлено $time"
        }
        val statusFull = if (cfg.slots.size <= 1 && hide24hChip(size)) {
            val a = cfg.slots.firstOrNull()?.asset ?: AssetCatalog.DEFAULT
            "24ч " + Format.percent(prefs.q24h(a.key)) + " · " + (if (prefs.lastUpdateMs > 0) time else status)
        } else status
        sink.text(WIds.status_time, if (theme.style == VisualStyle.TERMINAL) "[$statusFull]" else statusFull)
        sink.textColor(WIds.status_time, theme.textSecondary)
        sink.textColor(WIds.btn_edit, theme.textSecondary)
    }

    private fun pctText(prefix: String, v: Double, terminal: Boolean): String {
        val p = Format.percent(v)
        return if (prefix.isEmpty()) p else "$prefix $p"
    }

    /** На очень узком одиночном виджете чип 24ч убирается, а 24ч % показывается в строке статуса. */
    internal fun hide24hChip(size: WidgetSize) = size.wDp < 200

    /** Средняя ширина цифры в долях кегля для системных семейств. */
    internal fun charWidthFactor(family: String?): Float = when (family) {
        "monospace" -> 0.62f
        "sans-serif-condensed" -> 0.47f
        "sans-serif-light" -> 0.53f
        "serif" -> 0.56f
        else -> 0.57f
    }

    /** Кегль цены: не больше [maxSp] и такой, чтобы текст влез в [availDp] (с учётом множителя размера текста). */
    internal fun fitPriceSp(text: String, availDp: Int, maxSp: Float, family: String?, scale: Float): Float {
        val chars = text.length.coerceAtLeast(1)
        val fit = availDp / (chars * charWidthFactor(family) * scale)
        return minOf(maxSp, fit).coerceIn(11f, 44f)
    }

    /** Цвет подсветки цены сразу после обновления (если включена анимация). */
    private fun flashColor(key: String, theme: StyleTheme): Int? {
        val d = flash[key] ?: return null
        return when {
            d > 0 -> theme.up
            d < 0 -> theme.down
            else -> theme.accent
        }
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
        sink.textColor(WIds.s_price, flashColor(a.key, theme) ?: theme.textPrimary)
        // размер цены: по уровню размера, но так, чтобы цена влезла рядом с чипами (без «…»)
        val show1h = size.wDp >= 230 && tier != SizeTier.SMALL
        val chip24 = !hide24hChip(size)
        val chipsDp = when { show1h -> 150; chip24 -> 80; else -> 0 }
        val tierSp = when {
            tier == SizeTier.FULL -> 40f
            tier == SizeTier.SMALL -> 22f
            else -> 28f
        }
        val family = WidgetFonts.of(cfg.font).family ?: VisualStyle.of(cfg.style).fontFamily
        sink.textSizeSp(WIds.s_price, fitPriceSp(Format.priceFor(a, price), size.wDp - 26 - chipsDp, tierSp, family, TextSizes.scale(cfg.textSize)))

        val c1h = prefs.q1h(a.key); val c24 = prefs.q24h(a.key); val c7 = prefs.q7d(a.key)
        sink.visible(WIds.s_c1h, show1h)
        sink.visible(WIds.s_c24h, chip24)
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
            val entryText = Format.priceFor(a, pos.entry).let { if (pos.entry >= 1000) it.substringBefore(',') else it }
            val meta = "вход " + entryText + " · " + Format.qty(roundQty(qty)) + " " + a.ticker +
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
            var cw = ((size.wDp - 32) / charts * bmpScale).toInt().coerceIn(40, 700)
            var ch = ((size.hDp - 110).coerceIn(24, 400) * bmpScale).toInt().coerceIn(20, 500)
            // лимит памяти: все графики вместе не больше остатка бюджета (ARGB_8888 = 4 байта/пиксель)
            val fitted = fitPixels(cw, ch, chartBudget / 4 / charts)
            cw = fitted.first; ch = fitted.second
            sink.image(WIds.s_spark24, spark(prefs.quoteCloses(a.key, false), cw, ch, bmpScale, theme))
            if (show7dChart) sink.image(WIds.s_spark7, spark(prefs.quoteCloses(a.key, true), cw, ch, bmpScale, theme))
        }
    }

    // ---------------- Несколько слотов ----------------

    private fun bindRows(context: Context, sink: WidgetSink, cfg: WidgetConfig, size: WidgetSize, theme: StyleTheme) {
        val prefs = Prefs(context)
        // закреплённые слоты — вверху
        val slots = cfg.slots.take(10).pinnedFirst()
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
            sink.textColor(r.price, flashColor(a.key, theme) ?: theme.textPrimary)
            // размер подбирает autoSize в разметке (цена не должна налезать на соседние колонки)

            sink.visible(r.h1, show1h)
            val c1 = prefs.q1h(a.key)
            sink.text(r.h1, Format.percent(c1))
            sink.textColor(r.h1, pctColor(c1, theme))
            // 1ч/24ч/7д подгоняет autoSize в разметке

            val c24 = prefs.q24h(a.key)
            sink.text(r.h24, Format.percent(c24))
            sink.textColor(r.h24, pctColor(c24, theme))


            sink.visible(r.d7, show7d)
            val c7 = prefs.q7d(a.key)
            sink.text(r.d7, Format.percent(c7))
            sink.textColor(r.d7, pctColor(c7, theme))


            val pnl = WidgetRegistry.slotPnl(prefs, slot)
            if (pnl == null) {
                sink.text(r.pnl, "—")
                sink.textColor(r.pnl, theme.textSecondary)
            } else {
                val withPct = size.wDp >= (if (inlineSpark) 480 else 400)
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

    @Volatile private var chartBudget = BITMAP_BUDGET_BYTES / 2

    /** Уменьшает w×h с сохранением пропорций, чтобы w*h ≤ maxPixels. */
    internal fun fitPixels(w: Int, h: Int, maxPixels: Long): Pair<Int, Int> {
        val px = w.toLong() * h
        if (px <= maxPixels || px <= 0) return w to h
        val k = Math.sqrt(maxPixels.toDouble() / px)
        return (w * k).toInt().coerceAtLeast(8) to (h * k).toInt().coerceAtLeast(8)
    }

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
