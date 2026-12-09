package com.shamil.cryptowidget

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/** История суммарного PNL (USD) по снимкам, которые сохраняет служба обновления. */
class PnlHistoryActivity : Activity() {
    private lateinit var kit: UiKit
    private lateinit var chart: PnlChartView
    private lateinit var stats: TextView
    private lateinit var days: LinearLayout
    private var rangeIdx = 1

    private val ranges = listOf("24ч" to 24L * 3600_000, "7д" to 7L * 24 * 3600_000, "30д" to 30L * 24 * 3600_000, "Всё" to Long.MAX_VALUE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        kit = UiKit(this)
        val (root, col) = kit.screen()
        setContentView(root)
        col.addView(kit.title("История PNL"))
        col.addView(kit.body("Суммарный PNL всех позиций в виджетах, в долларах США. Снимок сохраняется не чаще раза в 15 минут, " +
            "пока работает служба обновления и есть открытые позиции. Хранится 90 дней, только на телефоне."))

        val card = kit.card()
        card.addView(kit.segment(ranges.map { it.first }, rangeIdx) { rangeIdx = it; render() })
        chart = PnlChartView(this)
        card.addView(chart, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, kit.dp(200)).also { it.topMargin = kit.dp(10) })
        stats = kit.body("", 13f, 0xFF)
        card.addView(stats)
        col.addView(card)

        val dayCard = kit.card()
        dayCard.addView(kit.section("По дням (последнее значение)"))
        days = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        dayCard.addView(days)
        col.addView(dayCard)

        col.addView(kit.button("Очистить историю") {
            AlertDialog.Builder(this)
                .setMessage("Удалить всю историю PNL?")
                .setPositiveButton("Удалить") { _, _ -> PnlHistory.clear(this); render() }
                .setNegativeButton("Отмена", null)
                .show()
        })
        render()
    }

    private fun render() {
        val all = PnlHistory.load(this)
        val now = System.currentTimeMillis()
        val span = ranges[rangeIdx].second
        val pts = if (span == Long.MAX_VALUE) all else all.filter { now - it.timeMs <= span }
        chart.points = pts
        stats.text = if (pts.isEmpty()) "Снимков за период нет." else {
            val first = pts.first(); val last = pts.last()
            "Сейчас: ${Format.usdSigned(last.usd)} · изменение за период: ${Format.usdSigned(last.usd - first.usd)}\n" +
                "Мин: ${Format.usdSigned(pts.minOf { it.usd })} · Макс: ${Format.usdSigned(pts.maxOf { it.usd })} · снимков: ${pts.size}"
        }
        days.removeAllViews()
        val daily = PnlHistory.dailyLast(all).takeLast(14).reversed()
        if (daily.isEmpty()) days.addView(kit.body("Пока пусто.", 13f, 0xAA))
        val fmt = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale("ru"))
        for (p in daily) {
            val t = kit.body(fmt.format(java.util.Date(p.timeMs)) + "   " + Format.usdSigned(p.usd), 14f, 0xFF)
            t.setTextColor(if (p.usd >= 0) 0xFF7BE3BB.toInt() else 0xFFFF9BAA.toInt())
            t.setPadding(0, kit.dp(4), 0, kit.dp(4))
            days.addView(t)
        }
    }
}
