package com.shamil.cryptowidget

import android.content.Context
import java.io.File

/** Точка истории PNL: время и суммарный PNL в USD. */
data class PnlPoint(val timeMs: Long, val usd: Double, val positions: Int)

/**
 * История суммарного PNL (только локально, файл pnl_history.csv).
 * Снимок сохраняется службой не чаще раза в 15 минут, хранится 90 дней.
 */
object PnlHistory {
    const val MIN_STEP_MS = 15 * 60_000L
    const val KEEP_MS = 90L * 24 * 3600_000L
    private const val FILE = "pnl_history.csv"
    private val lock = Any()

    private fun file(context: Context) = File(context.applicationContext.filesDir, FILE)

    fun load(context: Context): List<PnlPoint> = synchronized(lock) {
        val f = file(context)
        if (!f.exists()) return emptyList()
        parse(f.readLines())
    }

    internal fun parse(lines: List<String>): List<PnlPoint> = lines.mapNotNull { line ->
        val p = line.split(',')
        if (p.size < 2) null else {
            val t = p[0].toLongOrNull(); val v = p[1].toDoubleOrNull()
            if (t == null || v == null || v.isNaN()) null else PnlPoint(t, v, p.getOrNull(2)?.toIntOrNull() ?: 0)
        }
    }

    internal fun format(p: PnlPoint) = "${p.timeMs},${p.usd},${p.positions}"

    /** Нужно ли сохранять новый снимок. */
    internal fun shouldRecord(last: PnlPoint?, now: Long): Boolean = last == null || now - last.timeMs >= MIN_STEP_MS

    /** Оставляет точки за последние [KEEP_MS]. */
    internal fun prune(points: List<PnlPoint>, now: Long): List<PnlPoint> = points.filter { now - it.timeMs <= KEEP_MS }

    /** Сохраняет снимок, если есть открытые позиции и прошло ≥ 15 минут. */
    fun maybeRecord(context: Context, now: Long = System.currentTimeMillis()) = synchronized(lock) {
        val total = WidgetRegistry.totalPnl(context)
        if (total.positions <= 0 || total.usd.isNaN()) return@synchronized
        val pts = load(context)
        if (!shouldRecord(pts.lastOrNull(), now)) return@synchronized
        val all = prune(pts + PnlPoint(now, total.usd, total.positions), now)
        file(context).writeText(all.joinToString("\n", postfix = "\n") { format(it) })
    }

    fun clear(context: Context) = synchronized(lock) { file(context).delete() }

    /** Последнее значение за каждый день (для списка). */
    fun dailyLast(points: List<PnlPoint>, tz: java.util.TimeZone = java.util.TimeZone.getDefault()): List<PnlPoint> {
        val cal = java.util.Calendar.getInstance(tz)
        val byDay = LinkedHashMap<String, PnlPoint>()
        for (p in points.sortedBy { it.timeMs }) {
            cal.timeInMillis = p.timeMs
            val key = "${cal.get(java.util.Calendar.YEAR)}-${cal.get(java.util.Calendar.DAY_OF_YEAR)}"
            byDay[key] = p
        }
        return byDay.values.toList()
    }
}
