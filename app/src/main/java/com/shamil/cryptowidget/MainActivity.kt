package com.shamil.cryptowidget

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private val ui = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()

    private val uiTicker = object : Runnable {
        override fun run() {
            renderPreview()
            ui.postDelayed(this, 5_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)
        GlassBlur.blurBackground(findViewById(R.id.bg_gradient), 20f)

        setupInterval()
        setupSource()
        setupBattery()
        findViewById<Button>(R.id.btn_alerts).setOnClickListener { startActivity(Intent(this, AlertsActivity::class.java)) }
        findViewById<Button>(R.id.btn_pnl_history).setOnClickListener { startActivity(Intent(this, PnlHistoryActivity::class.java)) }

        findViewById<Button>(R.id.btn_refresh).setOnClickListener {
            it.isEnabled = false
            val assets = WidgetRegistry.allAssets(this).ifEmpty { listOf(AssetCatalog.DEFAULT) }
            io.execute {
                QuoteRepository.refresh(this, assets, forceCharts = true)
                CoinWidgetRenderer.updateAll(this)
                ui.post {
                    it.isEnabled = true
                    renderPreview()
                    renderWidgetList()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        PriceRefreshService.start(this)
        renderWidgetList()
        renderPreview()
        ui.postDelayed(uiTicker, 5_000)
        val assets = WidgetRegistry.allAssets(this).ifEmpty { listOf(AssetCatalog.DEFAULT) }
        if (assets.any { prefs.qPrice(it.key).isNaN() }) {
            io.execute {
                QuoteRepository.refresh(this, assets)
                CoinWidgetRenderer.updateAll(this)
                ui.post { renderPreview(); renderWidgetList() }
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

    // ---------------- Предпросмотр ----------------

    private fun renderPreview() {
        val container = findViewById<FrameLayout>(R.id.main_preview)
        val ids = WidgetRegistry.widgetIds(this)
        val cfg = if (ids.isNotEmpty()) WidgetRegistry.config(this, ids[0]) else WidgetConfig()
        container.removeAllViews()
        val v = LayoutInflater.from(this).inflate(CoinWidgetRenderer.layoutFor(cfg), container, false)
        container.addView(v)
        val d = resources.displayMetrics.density
        val wPx = if (container.width > 0) container.width else resources.displayMetrics.widthPixels - dp(52)
        val hPx = if (container.height > 0) container.height else dp(210)
        try {
            CoinWidgetRenderer.bind(this, ViewSink(v), cfg, WidgetSize((wPx / d).toInt(), (hPx / d).toInt()))
        } catch (e: Exception) {
            android.util.Log.w("MainActivity", "preview failed", e)
        }
    }

    // ---------------- Список виджетов ----------------

    private fun renderWidgetList() {
        val container = findViewById<LinearLayout>(R.id.widgets_container)
        container.removeAllViews()
        val ids = WidgetRegistry.widgetIds(this)
        findViewById<View>(R.id.widgets_empty).visibility = if (ids.isEmpty()) View.VISIBLE else View.GONE
        ids.forEachIndexed { index, id ->
            val cfg = WidgetRegistry.config(this, id)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.row_pill_bg)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(8)
            row.layoutParams = lp

            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val names = cfg.slots.joinToString(", ") { s ->
                s.asset.ticker + (if (s.position.isActive) (if (s.position.isLong) " (L)" else " (S)") else "")
            }
            info.addView(TextView(this).apply {
                text = "Виджет ${index + 1} · ${cfg.slots.size} " + plural(cfg.slots.size)
                setTextColor(Color.WHITE)
                textSize = 15f
            })
            info.addView(TextView(this).apply {
                text = names + " · " + VisualStyle.of(cfg.style).title
                setTextColor(0xCCFFFFFF.toInt())
                textSize = 12f
            })
            val pnl = WidgetRegistry.widgetPnl(this, cfg)
            if (pnl.positions > 0) {
                info.addView(TextView(this).apply {
                    text = "PNL " + Format.usdSigned(pnl.usd)
                    setTextColor(if (pnl.usd >= 0) 0xFF7BE3BB.toInt() else 0xFFFF9BAA.toInt())
                    textSize = 12f
                })
            }
            row.addView(info, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val edit = Button(this).apply {
                text = "Изменить"
                isAllCaps = false
                setTextColor(Color.WHITE)
                setBackgroundResource(R.drawable.button_glass)
                setOnClickListener {
                    startActivity(
                        Intent(this@MainActivity, CoinConfigActivity::class.java)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                            .putExtra(CoinConfigActivity.EXTRA_EDIT, true)
                    )
                }
            }
            row.addView(edit, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42)))
            container.addView(row)
        }
    }

    private fun plural(n: Int) = when {
        n % 10 == 1 && n % 100 != 11 -> "актив"
        n % 10 in 2..4 && n % 100 !in 12..14 -> "актива"
        else -> "активов"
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

    // ---------------- Биржа и эффекты (v1.1.1) ----------------

    private fun setupSource() {
        val group = findViewById<RadioGroup>(R.id.exchange_group)
        val map = mapOf(Exchanges.BINANCE to R.id.ex_binance, Exchanges.BYBIT to R.id.ex_bybit, Exchanges.OKX to R.id.ex_okx)
        group.check(map[prefs.exchange] ?: R.id.ex_binance)
        group.setOnCheckedChangeListener { _, checkedId ->
            val ex = map.entries.firstOrNull { it.value == checkedId }?.key ?: return@setOnCheckedChangeListener
            if (ex != prefs.exchange) {
                prefs.exchange = ex
                PriceRefreshService.refreshNow(this)
                Toast.makeText(this, "Источник: ${Exchanges.title(ex)}", Toast.LENGTH_SHORT).show()
            }
        }
        val anim = findViewById<android.widget.Switch>(R.id.sw_anim)
        anim.isChecked = prefs.refreshAnimation
        anim.setOnCheckedChangeListener { _, v -> prefs.refreshAnimation = v }
        val sound = findViewById<android.widget.Switch>(R.id.sw_sound)
        sound.isChecked = prefs.refreshSound
        sound.setOnCheckedChangeListener { _, v ->
            prefs.refreshSound = v
            if (v) RefreshEffects.beep()
        }
    }

    private fun updateIntervalNote() {
        val sec = prefs.intervalSec
        findViewById<TextView>(R.id.interval_note).text =
            "Сейчас: каждые ${PriceRefreshService.intervalLabel(sec)}. Цены, 1ч/24ч/7д %, PNL и графики 24ч обновляются на каждом тике, графики 7д — не чаще раза в 5 минут." +
                if (sec == 30) " При 30 сек расход батареи и трафика выше." else ""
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

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
