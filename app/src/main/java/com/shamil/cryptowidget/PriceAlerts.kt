package com.shamil.cryptowidget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

/**
 * Алерт по цене: «выше» или «ниже» заданной цены.
 * Разовый — после срабатывания выключается. С повтором — срабатывает снова,
 * когда цена вернётся за уровень (с небольшим гистерезисом) и опять его пересечёт.
 */
data class PriceAlert(
    val id: Long,
    val asset: Asset,
    val above: Boolean,
    val price: Double,
    val repeat: Boolean = false,
    val enabled: Boolean = true,
    /** Готов сработать (false — уже сработал и ждёт возврата цены). */
    val armed: Boolean = true,
    val lastFiredMs: Long = 0L,
    val lastFiredPrice: Double = Double.NaN,
)

object AlertEngine {
    /** Гистерезис для повторных алертов: 0,1 % от уровня. */
    const val HYSTERESIS = 0.001

    /** Возвращает обновлённый алерт и признак «надо уведомить». */
    fun evaluate(a: PriceAlert, price: Double, now: Long): Pair<PriceAlert, Boolean> {
        if (!a.enabled || price.isNaN() || price <= 0 || a.price <= 0) return a to false
        val hit = if (a.above) price >= a.price else price <= a.price
        if (a.armed && hit) {
            val fired = a.copy(armed = false, lastFiredMs = now, lastFiredPrice = price, enabled = a.repeat)
            return fired to true
        }
        if (!a.armed && a.repeat) {
            val back = if (a.above) price < a.price * (1 - HYSTERESIS) else price > a.price * (1 + HYSTERESIS)
            if (back) return a.copy(armed = true) to false
        }
        return a to false
    }

    fun toJson(list: List<PriceAlert>): String {
        val arr = JSONArray()
        for (a in list) arr.put(
            JSONObject()
                .put("id", a.id)
                .put("asset", Favorites.assetToJson(a.asset))
                .put("above", a.above)
                .put("price", a.price)
                .put("repeat", a.repeat)
                .put("enabled", a.enabled)
                .put("armed", a.armed)
                .put("lastFired", a.lastFiredMs)
                .put("lastPrice", if (a.lastFiredPrice.isNaN()) 0.0 else a.lastFiredPrice)
        )
        return arr.toString()
    }

    fun fromJson(s: String?): List<PriceAlert> = try {
        val arr = JSONArray(s ?: "[]")
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val asset = Favorites.assetFromJson(o.optJSONObject("asset")) ?: return@mapNotNull null
            PriceAlert(
                id = o.optLong("id", i.toLong()),
                asset = asset,
                above = o.optBoolean("above", true),
                price = o.optDouble("price", 0.0),
                repeat = o.optBoolean("repeat", false),
                enabled = o.optBoolean("enabled", true),
                armed = o.optBoolean("armed", true),
                lastFiredMs = o.optLong("lastFired", 0L),
                lastFiredPrice = o.optDouble("lastPrice", 0.0).let { if (it <= 0) Double.NaN else it },
            )
        }
    } catch (e: Exception) {
        emptyList()
    }
}

/** Хранение и проверка алертов (вызывается службой обновления после каждого тика). */
object PriceAlerts {
    private const val CHANNEL_ID = "price_alerts"
    private val lock = Any()

    fun list(context: Context): List<PriceAlert> = AlertEngine.fromJson(Prefs(context).alertsJson)

    fun save(context: Context, list: List<PriceAlert>) = synchronized(lock) {
        Prefs(context).alertsJson = AlertEngine.toJson(list)
    }

    fun add(context: Context, a: PriceAlert) = synchronized(lock) { save(context, list(context) + a) }

    fun remove(context: Context, id: Long) = synchronized(lock) { save(context, list(context).filter { it.id != id }) }

    fun update(context: Context, a: PriceAlert) = synchronized(lock) {
        save(context, list(context).map { if (it.id == a.id) a else it })
    }

    fun activeAssets(context: Context): List<Asset> = list(context).filter { it.enabled }.map { it.asset }

    fun hasActive(context: Context): Boolean = list(context).any { it.enabled }

    /** Проверяет все алерты по кэшу цен, шлёт уведомления. */
    fun check(context: Context) = synchronized(lock) {
        val prefs = Prefs(context)
        val now = System.currentTimeMillis()
        val cur = list(context)
        if (cur.isEmpty()) return@synchronized
        var changed = false
        val out = cur.map { a ->
            val (n, notify) = AlertEngine.evaluate(a, prefs.qPrice(a.asset.key), now)
            if (n != a) changed = true
            if (notify) notify(context, n)
            n
        }
        if (changed) save(context, out)
    }

    private fun notify(context: Context, a: PriceAlert) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "Алерты по цене", NotificationManager.IMPORTANCE_HIGH)
            ch.description = "Уведомления, когда цена пересекает заданный уровень"
            nm.createNotificationChannel(ch)
        }
        val open = PendingIntent.getActivity(
            context, 2, Intent(context, AlertsActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dir = if (a.above) "выше" else "ниже"
        val title = "${a.asset.ticker}: цена $dir ${Format.priceFor(a.asset, a.price)}"
        val text = "Сейчас " + Format.priceFor(a.asset, a.lastFiredPrice) +
            (if (a.repeat) " · алерт сработает снова при следующем пересечении" else " · алерт выключен")
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(context, CHANNEL_ID)
        else @Suppress("DEPRECATION") Notification.Builder(context).setPriority(Notification.PRIORITY_HIGH)
        b.setSmallIcon(R.drawable.ic_stat_chart)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(open)
        try {
            nm.notify((3000 + (a.id % 100000)).toInt(), b.build())
        } catch (e: SecurityException) {
            // нет разрешения на уведомления (Android 13+)
        }
    }
}
