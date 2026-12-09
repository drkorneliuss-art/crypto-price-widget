package com.shamil.cryptowidget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

/** Список установленных виджетов «Крипто: монета» и их настройки. */
object WidgetRegistry {
    fun widgetIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, CryptoWidgetProvider::class.java))

    /**
     * Настройки виджета. Для виджетов, установленных в v1.0 (блока из 4 монет), настроек нет —
     * они получают один слот BTC, а если в v1.0 были открыты позиции, слоты этих монет с позициями.
     */
    fun config(context: Context, widgetId: Int): WidgetConfig {
        val prefs = Prefs(context)
        prefs.widgetConfig(widgetId)?.let { return it }
        val migrated = migrateFromV10(prefs)
        prefs.saveWidgetConfig(widgetId, migrated)
        return migrated
    }

    private fun migrateFromV10(prefs: Prefs): WidgetConfig {
        val slots = ArrayList<Slot>()
        for (c in Coin.ALL) {
            val p = prefs.position(c)
            if (p.isActive) {
                slots.add(
                    Slot(
                        asset = Asset(c.symbol),
                        position = SlotPosition(enabled = true, qty = p.qty, entry = p.entry, isLong = p.isLong),
                    )
                )
            }
        }
        if (slots.isEmpty()) slots.add(Slot(AssetCatalog.DEFAULT))
        return WidgetConfig(slots = slots)
    }

    fun allAssets(context: Context): List<Asset> {
        val out = ArrayList<Asset>()
        for (id in widgetIds(context)) out.addAll(config(context, id).slots.map { it.asset })
        return out.distinctBy { it.key }
    }

    data class WidgetPnl(val usd: Double, val positions: Int)

    /** PNL всех позиций слота/виджета в USD. */
    fun slotPnl(prefs: Prefs, slot: Slot): PnlResult? {
        val p = slot.position
        if (!p.isActive) return null
        val price = prefs.qPrice(slot.asset.key)
        if (price.isNaN() || price <= 0) return null
        val qty = p.effectiveQty
        val usd = PnlMath.pnlUsd(price, p.entry, qty, p.isLong)
        return PnlResult(usd, PnlMath.pnlPercent(usd, p.entry, qty))
    }

    fun widgetPnl(context: Context, cfg: WidgetConfig): WidgetPnl {
        val prefs = Prefs(context)
        var sum = 0.0
        var n = 0
        for (s in cfg.slots) {
            val r = slotPnl(prefs, s) ?: continue
            sum += r.usd
            n++
        }
        return WidgetPnl(sum, n)
    }

    fun totalPnl(context: Context): WidgetPnl {
        var sum = 0.0
        var n = 0
        for (id in widgetIds(context)) {
            val w = widgetPnl(context, config(context, id))
            sum += w.usd
            n += w.positions
        }
        return WidgetPnl(sum, n)
    }
}
