package com.shamil.cryptowidget

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

/** Алерты по цене: выше/ниже уровня, разовые или с повтором. Проверяются службой обновления. */
class AlertsActivity : Activity() {
    private lateinit var kit: UiKit
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var priceInput: android.widget.EditText
    private lateinit var manual: android.widget.EditText
    private val chips = LinkedHashMap<String, TextView>()
    private var asset: Asset = AssetCatalog.DEFAULT
    private var above = true
    private var repeat = false
    private val ui = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        kit = UiKit(this)
        val (root, col) = kit.screen()
        setContentView(root)

        col.addView(kit.title("Алерты по цене"))
        col.addView(kit.body("Уведомление, когда цена станет выше или ниже уровня. Проверка — при каждом обновлении цен " +
            "(интервал задаётся на главном экране). Служба работает, пока есть виджет или активный алерт."))

        // ---- форма ----
        val form = kit.card()
        form.addView(kit.section("Новый алерт"))
        val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        scroll.addView(row)
        form.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).also { it.topMargin = kit.dp(8) })
        val favs = Favorites.list(this)
        for (a in Favorites.quickPicks(favs)) {
            val fav = favs.any { it.key == a.key }
            val c = kit.chip((if (fav) "★ " else "") + (if (a.gold) "Золото" else a.ticker)) {
                asset = a
                manual.setText("")
                refreshChips()
                updatePriceHint()
            }
            chips[a.key] = c
            row.addView(c)
        }
        manual = kit.input("Другая пара, например DOT")
        form.addView(manual)
        form.addView(kit.segment(listOf("Выше", "Ниже"), 0) { above = it == 0 })
        priceInput = kit.input("Цена, $", numeric = true)
        form.addView(priceInput)
        val rep = Switch(this).apply {
            text = "Повторять (срабатывать при каждом пересечении)"
            setTextColor(Color.WHITE)
            textSize = 14f
            setOnCheckedChangeListener { _, v -> repeat = v }
        }
        form.addView(rep, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).also { it.topMargin = kit.dp(10) })
        status = kit.body("", 12f)
        form.addView(status)
        form.addView(kit.button("Добавить алерт", accent = true) { add() })
        col.addView(form)

        // ---- список ----
        val listCard = kit.card()
        listCard.addView(kit.section("Мои алерты"))
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listCard.addView(list)
        col.addView(listCard)

        refreshChips()
        updatePriceHint()
        renderList()
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }

    private fun refreshChips() {
        for ((k, c) in chips) c.isSelected = manual.text.isNullOrBlank() && k == asset.key
    }

    private fun updatePriceHint() {
        val p = Prefs(this).qPrice(asset.key)
        priceInput.hint = if (p.isNaN()) "Цена ${asset.ticker}, $" else "Цена ${asset.ticker}, $ (сейчас ${Format.priceFor(asset, p)})"
    }

    private fun add() {
        val price = PnlMath.parseDecimal(priceInput.text.toString())
        if (price == null || price <= 0) { priceInput.error = "Введите цену больше 0"; return }
        val raw = manual.text.toString()
        if (raw.isBlank()) { save(asset, price); return }
        val a = SymbolNormalizer.toAsset(raw)
        if (a == null) { manual.error = "Неверный тикер"; return }
        status.text = "Проверяем ${a.symbol}…"
        io.execute {
            val res = QuoteClient.checkSpotSymbol(a.symbol)
            ui.post {
                when (res) {
                    SymbolCheck.NOT_FOUND -> status.text = "Пара ${a.symbol} не найдена на Binance"
                    else -> save(a, price)
                }
            }
        }
    }

    private fun save(a: Asset, price: Double) {
        PriceAlerts.add(this, PriceAlert(System.currentTimeMillis(), a, above, price, repeat))
        status.text = "Алерт добавлен"
        priceInput.setText("")
        renderList()
        PriceRefreshService.start(this)
        PriceRefreshService.refreshNow(this)
        Toast.makeText(this, "${a.ticker} ${if (above) "выше" else "ниже"} ${Format.priceFor(a, price)}", Toast.LENGTH_SHORT).show()
    }

    private fun renderList() {
        list.removeAllViews()
        val alerts = PriceAlerts.list(this)
        if (alerts.isEmpty()) {
            list.addView(kit.body("Алертов пока нет.", 13f, 0xAA))
            return
        }
        val prefs = Prefs(this)
        for (a in alerts) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, kit.dp(8), 0, kit.dp(8))
            }
            val cur = prefs.qPrice(a.asset.key)
            val state = when {
                !a.enabled && a.lastFiredMs > 0 -> "сработал " + Format.time(a.lastFiredMs) + " при " + Format.priceFor(a.asset, a.lastFiredPrice)
                !a.enabled -> "выключен"
                !a.armed -> "сработал, ждёт возврата цены"
                else -> "ждёт" + (if (!cur.isNaN()) " · сейчас " + Format.priceFor(a.asset, cur) else "")
            }
            val t = kit.body("${a.asset.ticker} ${if (a.above) "выше" else "ниже"} ${Format.priceFor(a.asset, a.price)}" +
                (if (a.repeat) " · повтор" else "") + "\n" + state, 14f, 0xFF)
            row.addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val sw = Switch(this).apply {
                isChecked = a.enabled
                setOnCheckedChangeListener { _, v ->
                    PriceAlerts.update(this@AlertsActivity, a.copy(enabled = v, armed = true))
                    if (v) PriceRefreshService.start(this@AlertsActivity)
                    renderList()
                }
            }
            row.addView(sw)
            val del = TextView(this).apply {
                text = "✕"
                textSize = 18f
                setTextColor(0xCCFFFFFF.toInt())
                setPadding(kit.dp(14), kit.dp(4), kit.dp(4), kit.dp(4))
                setOnClickListener {
                    PriceAlerts.remove(this@AlertsActivity, a.id)
                    renderList()
                }
            }
            row.addView(del)
            list.addView(row)
        }
    }
}
