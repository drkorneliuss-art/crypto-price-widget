package com.shamil.cryptowidget

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private val ui = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private var configureWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    private class PreviewRow(
        val coin: Coin,
        val price: TextView,
        val pnl: TextView,
        val pct: TextView,
        val spark24: SparklineView,
        val spark7: SparklineView,
        val priceAnim: AnimatedNumber,
    )

    private class PositionEditor(
        val coin: Coin,
        val open: Switch,
        val qty: EditText,
        val entry: EditText,
        val longBtn: RadioButton,
        val pnl: TextView,
    )

    private val previewRows = ArrayList<PreviewRow>()
    private val editors = ArrayList<PositionEditor>()

    private val uiTicker = object : Runnable {
        override fun run() {
            renderPreview(animate = true)
            ui.postDelayed(this, 5_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        GlassBlur.blurBackground(findViewById(R.id.bg_gradient), 60f * resources.displayMetrics.density / 3f)

        setupConfigureMode()
        setupPreview()
        setupInterval()
        setupPositions()
        setupLook()
        setupBattery()

        findViewById<Button>(R.id.btn_refresh).setOnClickListener {
            it.isEnabled = false
            io.execute {
                MarketData.refresh(this, forceCharts = true)
                WidgetRenderer.updateAll(this)
                ui.post {
                    it.isEnabled = true
                    renderPreview(animate = true)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // если виджет уже добавлен — убеждаемся, что фоновая служба работает
        // (на Android 12+ запуск из фона может быть запрещён, а из открытого приложения разрешён)
        PriceRefreshService.start(this)
        renderPreview(animate = false)
        ui.postDelayed(uiTicker, 5_000)
        // если данных ещё нет — загрузим сразу
        if (prefs.lastUpdateMs == 0L) {
            io.execute {
                MarketData.refresh(this, forceCharts = true)
                WidgetRenderer.updateAll(this)
                ui.post { renderPreview(animate = true) }
            }
        }
    }

    override fun onPause() {
        ui.removeCallbacks(uiTicker)
        super.onPause()
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }

    // ---------------- Виджет-конфигуратор ----------------

    private fun setupConfigureMode() {
        configureWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (configureWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, configureWidgetId))
            val done = findViewById<Button>(R.id.btn_done)
            done.visibility = View.VISIBLE
            done.setOnClickListener {
                savePositions(showToast = false)
                WidgetRenderer.updateAll(this)
                PriceRefreshService.start(this)
                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, configureWidgetId))
                finish()
            }
        }
    }

    // ---------------- Предпросмотр ----------------

    private fun setupPreview() {
        for (c in Coin.ALL) {
            val s = c.name.lowercase()
            val ids = when (c) {
                Coin.BTC -> intArrayOf(R.id.prev_price_btc, R.id.prev_pnl_btc, R.id.prev_pct_btc, R.id.prev_spark_24h_btc, R.id.prev_spark_7d_btc)
                Coin.ETH -> intArrayOf(R.id.prev_price_eth, R.id.prev_pnl_eth, R.id.prev_pct_eth, R.id.prev_spark_24h_eth, R.id.prev_spark_7d_eth)
                Coin.XRP -> intArrayOf(R.id.prev_price_xrp, R.id.prev_pnl_xrp, R.id.prev_pct_xrp, R.id.prev_spark_24h_xrp, R.id.prev_spark_7d_xrp)
                Coin.SOL -> intArrayOf(R.id.prev_price_sol, R.id.prev_pnl_sol, R.id.prev_pct_sol, R.id.prev_spark_24h_sol, R.id.prev_spark_7d_sol)
            }
            val price = findViewById<TextView>(ids[0])
            previewRows.add(
                PreviewRow(
                    c, price,
                    findViewById(ids[1]),
                    findViewById(ids[2]),
                    findViewById(ids[3]),
                    findViewById(ids[4]),
                    AnimatedNumber(price) { v -> Format.price(c, v) },
                )
            )
        }
    }

    private fun renderPreview(animate: Boolean) {
        for (r in previewRows) {
            val c = r.coin
            r.priceAnim.set(prefs.price(c), animate)
            val chg = prefs.changePct(c)
            r.pct.text = Format.percent(chg)
            r.pct.setBackgroundResource(
                when {
                    chg.isNaN() -> R.drawable.chip_neutral
                    chg >= 0 -> R.drawable.chip_green
                    else -> R.drawable.chip_red
                }
            )
            val pnl = PnlMath.compute(prefs.price(c), prefs.position(c))
            if (pnl != null) {
                r.pnl.visibility = View.VISIBLE
                r.pnl.text = Format.pnlLine(pnl)
                r.pnl.setTextColor(WidgetRenderer.softColor(pnl.usd))
            } else {
                r.pnl.visibility = View.GONE
            }
            r.spark24.setValues(prefs.closes(c, weekly = false))
            r.spark7.setValues(prefs.closes(c, weekly = true))
        }
        val total = PnlSummary.total(prefs)
        val totalView = findViewById<TextView>(R.id.prev_total)
        if (total.count > 0) {
            totalView.visibility = View.VISIBLE
            totalView.text = "Итого PNL " + Format.usdSigned(total.usd)
            totalView.setTextColor(WidgetRenderer.softColor(total.usd))
        } else {
            totalView.visibility = View.GONE
        }
        val time = Format.time(prefs.lastUpdateMs)
        findViewById<TextView>(R.id.prev_status).text = when {
            prefs.lastUpdateMs <= 0L && prefs.lastError -> "нет сети"
            prefs.lastUpdateMs <= 0L -> "загрузка…"
            prefs.lastError -> "нет сети · $time"
            else -> "обновлено $time"
        }
        for (e in editors) {
            val pnl = PnlMath.compute(prefs.price(e.coin), readEditor(e, quiet = true) ?: Position())
            e.pnl.text = if (pnl != null) Format.pnlLine(pnl) else ""
            if (pnl != null) e.pnl.setTextColor(WidgetRenderer.softColor(pnl.usd))
        }
    }

    // ---------------- Интервал ----------------

    private fun setupInterval() {
        val group = findViewById<RadioGroup>(R.id.interval_group)
        val map = mapOf(
            30 to R.id.interval_30, 60 to R.id.interval_60, 120 to R.id.interval_120,
            300 to R.id.interval_300, 600 to R.id.interval_600,
        )
        group.check(map[prefs.intervalSec] ?: R.id.interval_60)
        updateIntervalNote()
        group.setOnCheckedChangeListener { _, checkedId ->
            val sec = map.entries.firstOrNull { it.value == checkedId }?.key ?: return@setOnCheckedChangeListener
            if (sec != prefs.intervalSec) {
                prefs.intervalSec = sec
                PriceRefreshService.reschedule(this)
                updateIntervalNote()
            }
        }
    }

    private fun updateIntervalNote() {
        val sec = prefs.intervalSec
        val note = findViewById<TextView>(R.id.interval_note)
        note.text = if (sec == 30) {
            "Сейчас: каждые 30 сек. Графики 24ч обновляются на каждом тике, 7д — не чаще раза в 5 минут. " +
                "При 30 сек расход батареи и трафика выше (примерно 20–55 МБ в сутки)."
        } else {
            "Сейчас: каждые ${PriceRefreshService.intervalLabel(sec)}. Графики 24ч обновляются на каждом тике, 7д — не чаще раза в 5 минут."
        }
    }

    // ---------------- Позиции (PNL) ----------------

    private fun setupPositions() {
        val container = findViewById<LinearLayout>(R.id.positions_container)
        val inflater = LayoutInflater.from(this)
        for (c in Coin.ALL) {
            val v = inflater.inflate(R.layout.position_card, container, false)
            val e = PositionEditor(
                c,
                v.findViewById(R.id.pos_open),
                v.findViewById(R.id.pos_qty),
                v.findViewById(R.id.pos_entry),
                v.findViewById(R.id.pos_long),
                v.findViewById(R.id.pos_pnl),
            )
            v.findViewById<TextView>(R.id.pos_ticker).text = c.ticker
            val p = prefs.position(c)
            e.open.isChecked = p.open
            if (p.qty > 0) e.qty.setText(Format.qty(p.qty))
            if (p.entry > 0) e.entry.setText(Format.qty(p.entry))
            v.findViewById<RadioButton>(if (p.isLong) R.id.pos_long else R.id.pos_short).isChecked = true
            editors.add(e)
            container.addView(v)
        }
        findViewById<Button>(R.id.btn_save_positions).setOnClickListener { savePositions(showToast = true) }
    }

    /** Читает и проверяет поля позиции. null — ошибка ввода. */
    private fun readEditor(e: PositionEditor, quiet: Boolean): Position? {
        val open = e.open.isChecked
        val qtyRaw = e.qty.text.toString()
        val entryRaw = e.entry.text.toString()
        val qty = PnlMath.parseDecimal(qtyRaw)
        val entry = PnlMath.parseDecimal(entryRaw)
        if (open) {
            if (qty == null || qty <= 0.0) {
                if (!quiet) e.qty.error = "Введите количество больше 0"
                return null
            }
            if (entry == null || entry <= 0.0) {
                if (!quiet) e.entry.error = "Введите цену входа больше 0"
                return null
            }
        } else {
            if (qtyRaw.isNotBlank() && (qty == null || qty < 0)) {
                if (!quiet) e.qty.error = "Неверное число"
                return null
            }
            if (entryRaw.isNotBlank() && (entry == null || entry < 0)) {
                if (!quiet) e.entry.error = "Неверное число"
                return null
            }
        }
        return Position(open = open, qty = qty ?: 0.0, entry = entry ?: 0.0, isLong = e.longBtn.isChecked)
    }

    private fun savePositions(showToast: Boolean) {
        val parsed = ArrayList<Pair<Coin, Position>>()
        var ok = true
        for (e in editors) {
            val p = readEditor(e, quiet = false)
            if (p == null) ok = false else parsed.add(e.coin to p)
        }
        if (!ok) {
            if (showToast) Toast.makeText(this, "Проверьте введённые значения", Toast.LENGTH_SHORT).show()
            return
        }
        for ((c, p) in parsed) prefs.savePosition(c, p)
        WidgetRenderer.updateAll(this)
        PriceRefreshService.rescheduleIfRunning(this)
        renderPreview(animate = false)
        if (showToast) Toast.makeText(this, "Позиции сохранены", Toast.LENGTH_SHORT).show()
    }

    // ---------------- Вид ----------------

    private fun setupLook() {
        val sw = findViewById<Switch>(R.id.switch_dynamic)
        sw.isChecked = prefs.dynamicColor
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            sw.isEnabled = false
            sw.alpha = 0.5f
        }
        sw.setOnCheckedChangeListener { _, checked ->
            prefs.dynamicColor = checked
            WidgetRenderer.updateAll(this)
        }
    }

    // ---------------- Батарея и уведомления ----------------

    @SuppressLint("BatteryLife")
    private fun setupBattery() {
        findViewById<Button>(R.id.btn_battery).setOnClickListener {
            val pm = getSystemService(PowerManager::class.java)
            if (pm.isIgnoringBatteryOptimizations(packageName)) {
                Toast.makeText(this, "Оптимизация батареи уже отключена для приложения", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            try {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        .setData(Uri.parse("package:$packageName"))
                )
            } catch (e: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                } catch (_: Exception) {
                    Toast.makeText(this, "Откройте настройки батареи вручную", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val notifBtn = findViewById<Button>(R.id.btn_notifications)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            notifBtn.visibility = View.GONE
        } else {
            notifBtn.setOnClickListener {
                if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
                } else {
                    Toast.makeText(this, "Уведомления уже разрешены", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
