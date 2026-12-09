package com.shamil.cryptowidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

/** Настройка виджета «Крипто: монета»: слоты, активы, позиции, стиль, прозрачность, цвет. */
class CoinConfigActivity : Activity() {

    companion object {
        const val EXTRA_EDIT = "edit_existing"
    }

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var isEdit = false
    private lateinit var prefs: Prefs
    private val ui = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()

    private var slots: MutableList<Slot> = mutableListOf(Slot())
    private var transparency = 0
    private var colorPreset = ColorPresets.DEFAULT_ID
    private var customColor: Int? = null
    private var style = VisualStyles.DEFAULT_ID
    private var font = WidgetFonts.STYLE_ID
    private var textSize = TextSizes.DEFAULT
    private var density = Densities.DEFAULT
    private val fontChips = LinkedHashMap<String, TextView>()
    private val editors = ArrayList<SlotEditor>()
    private var suppressPresetCallback = false

    private inner class SlotEditor(val view: View) {
        val title: TextView = view.findViewById(R.id.slot_title)
        val assets: LinearLayout = view.findViewById(R.id.slot_assets)
        val goldSource: RadioGroup = view.findViewById(R.id.slot_gold_source)
        val manual: EditText = view.findViewById(R.id.slot_manual)
        val check: Button = view.findViewById(R.id.slot_check)
        val status: TextView = view.findViewById(R.id.slot_asset_status)
        val label: EditText = view.findViewById(R.id.slot_label)
        val posOpen: Switch = view.findViewById(R.id.slot_pos_open)
        val posBlock: View = view.findViewById(R.id.slot_pos_block)
        val mode: RadioGroup = view.findViewById(R.id.slot_mode)
        val qtyRow: View = view.findViewById(R.id.slot_qty_row)
        val qty: EditText = view.findViewById(R.id.slot_qty)
        val entryQ: EditText = view.findViewById(R.id.slot_entry_q)
        val amountBlock: View = view.findViewById(R.id.slot_amount_block)
        val amount: EditText = view.findViewById(R.id.slot_amount)
        val entryA: EditText = view.findViewById(R.id.slot_entry_a)
        val fiat: RadioGroup = view.findViewById(R.id.slot_fiat)
        val fx: EditText = view.findViewById(R.id.slot_fx)
        val longBtn: RadioButton = view.findViewById(R.id.slot_long)
        val derived: TextView = view.findViewById(R.id.slot_derived)
        val pin: android.widget.CheckBox = view.findViewById(R.id.slot_pin)
        val fav: TextView = view.findViewById(R.id.slot_fav)
        var asset: Asset = AssetCatalog.DEFAULT
        val chips = LinkedHashMap<String, TextView>()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_coin_config)
        prefs = Prefs(this)
        GlassBlur.blurBackground(findViewById(R.id.bg_gradient), 20f)

        widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        isEdit = intent?.getBooleanExtra(EXTRA_EDIT, false) ?: false
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))

        val cfg = WidgetRegistry.config(this, widgetId)
        slots = cfg.slots.toMutableList()
        transparency = cfg.transparency
        colorPreset = cfg.colorPreset
        customColor = cfg.customColor
        style = cfg.style
        font = cfg.font
        textSize = cfg.textSize
        density = cfg.density

        setupSlotCount()
        rebuildSlotEditors()
        setupStyles()
        setupTextOptions()
        setupColors()
        setupTransparency()

        findViewById<Button>(R.id.cfg_save).setOnClickListener { save() }
        findViewById<Button>(R.id.cfg_cancel).setOnClickListener { finish() }
        updatePreview()
        // подгружаем свежие данные для предпросмотра
        io.execute {
            QuoteRepository.refresh(this, slots.map { it.asset })
            ui.post { updatePreview() }
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }

    // ---------------- Количество слотов ----------------

    private fun setupSlotCount() {
        val group = findViewById<RadioGroup>(R.id.cfg_slot_presets)
        group.setOnCheckedChangeListener { _, id ->
            if (suppressPresetCallback) return@setOnCheckedChangeListener
            val n = when (id) {
                R.id.slots_1 -> 1
                R.id.slots_3 -> 3
                R.id.slots_5 -> 5
                R.id.slots_10 -> 10
                else -> return@setOnCheckedChangeListener
            }
            setSlotCount(n)
        }
        findViewById<Button>(R.id.slots_minus).setOnClickListener { setSlotCount(slots.size - 1) }
        findViewById<Button>(R.id.slots_plus).setOnClickListener { setSlotCount(slots.size + 1) }
        updateSlotCountUi()
    }

    private fun setSlotCount(n: Int) {
        collectSlots()
        val target = n.coerceIn(1, 10)
        if (target == slots.size) return
        slots = SlotPrefill.resize(slots, target).toMutableList()
        rebuildSlotEditors()
        updateSlotCountUi()
        updatePreview()
    }

    private fun updateSlotCountUi() {
        findViewById<TextView>(R.id.slots_value).text = slots.size.toString()
        val group = findViewById<RadioGroup>(R.id.cfg_slot_presets)
        suppressPresetCallback = true
        val id = when (slots.size) {
            1 -> R.id.slots_1
            3 -> R.id.slots_3
            5 -> R.id.slots_5
            10 -> R.id.slots_10
            else -> -1
        }
        if (id == -1) group.clearCheck() else group.check(id)
        suppressPresetCallback = false
    }

    // ---------------- Редакторы слотов ----------------

    private fun rebuildSlotEditors() {
        val container = findViewById<LinearLayout>(R.id.cfg_slots)
        container.removeAllViews()
        editors.clear()
        val inflater = LayoutInflater.from(this)
        slots.forEachIndexed { index, slot ->
            val v = inflater.inflate(R.layout.slot_editor, container, false)
            val e = SlotEditor(v)
            e.asset = slot.asset
            e.title.text = "Слот ${index + 1}"
            e.pin.isChecked = slot.pinned
            e.pin.visibility = if (slots.size > 1) View.VISIBLE else View.GONE
            e.pin.setOnCheckedChangeListener { _, _ -> updatePreview() }
            e.fav.setOnClickListener {
                val now = Favorites.toggle(this, e.asset)
                Toast.makeText(this, if (now) "${e.asset.ticker} — в избранном" else "${e.asset.ticker} убран из избранного", Toast.LENGTH_SHORT).show()
                rebuildAllChips()
            }
            buildAssetChips(e)
            // золото
            e.goldSource.check(if (slot.asset.source == PriceSource.FUTURES) R.id.slot_gold_fut else R.id.slot_gold_spot)
            e.goldSource.setOnCheckedChangeListener { _, _ ->
                if (e.asset.gold) {
                    e.asset = if (e.goldSource.checkedRadioButtonId == R.id.slot_gold_fut) AssetCatalog.GOLD_FUTURES else AssetCatalog.GOLD_SPOT
                    updateAssetStatus(e)
                    updatePreview()
                }
            }
            e.check.setOnClickListener { checkManual(e) }
            e.label.setText(slot.label)
            // позиция
            val p = slot.position
            e.posOpen.isChecked = p.enabled
            e.posBlock.visibility = if (p.enabled) View.VISIBLE else View.GONE
            e.label.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { updatePreview() }
            })
            e.posOpen.setOnCheckedChangeListener { _, checked ->
                e.posBlock.visibility = if (checked) View.VISIBLE else View.GONE
                updateDerived(e)
                updatePreview()
            }
            e.mode.check(if (p.mode == PositionMode.AMOUNT) R.id.slot_mode_amount else R.id.slot_mode_qty)
            e.qtyRow.visibility = if (p.mode == PositionMode.AMOUNT) View.GONE else View.VISIBLE
            e.amountBlock.visibility = if (p.mode == PositionMode.AMOUNT) View.VISIBLE else View.GONE
            e.mode.setOnCheckedChangeListener { _, checkedId ->
                val amountMode = checkedId == R.id.slot_mode_amount
                e.qtyRow.visibility = if (amountMode) View.GONE else View.VISIBLE
                e.amountBlock.visibility = if (amountMode) View.VISIBLE else View.GONE
                updateDerived(e)
                updatePreview()
            }
            if (p.qty > 0) e.qty.setText(Format.qty(p.qty))
            if (p.entry > 0) {
                e.entryQ.setText(Format.qty(p.entry))
                e.entryA.setText(Format.qty(p.entry))
            }
            if (p.amount > 0) e.amount.setText(Format.qty(p.amount))
            e.fiat.check(
                when (p.fiat) {
                    Fiat.USD -> R.id.fiat_usd
                    Fiat.USDT -> R.id.fiat_usdt
                    Fiat.RUB -> R.id.fiat_rub
                    Fiat.EUR -> R.id.fiat_eur
                    Fiat.TJS -> R.id.fiat_tjs
                }
            )
            if (!p.fiat.isUsd && p.fxRate > 0) e.fx.setText(Format.qty(p.fxRate))
            e.fiat.setOnCheckedChangeListener { _, _ ->
                updateFxHint(e)
                updateDerived(e)
            }
            view_dir(v, p.isLong)
            val watcher = object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { updateDerived(e); updatePreview() }
            }
            listOf(e.qty, e.entryQ, e.amount, e.entryA, e.fx).forEach { it.addTextChangedListener(watcher) }
            updateFxHint(e)
            updateDerived(e)
            updateAssetStatus(e)
            editors.add(e)
            container.addView(v)
        }
    }

    private fun view_dir(v: View, isLong: Boolean) {
        v.findViewById<RadioButton>(if (isLong) R.id.slot_long else R.id.slot_short).isChecked = true
    }

    /** Перестраивает чипы во всех слотах (после изменения избранного). */
    private fun rebuildAllChips() {
        for (e in editors) {
            e.assets.removeAllViews()
            e.chips.clear()
            buildAssetChips(e)
        }
    }

    private fun chipKey(a: Asset) = if (a.gold) "GOLD" else a.key

    private fun buildAssetChips(e: SlotEditor) {
        val favs = Favorites.list(this)
        val favKeys = favs.map { chipKey(it) }.toSet()
        val options = Favorites.quickPicks(favs)
        for (a in options) {
            val star = if (chipKey(a) in favKeys) "★ " else ""
            val chip = TextView(this).apply {
                text = star + if (a.gold) "Золото (XAU)" else a.ticker
                textSize = 13f
                setTextColor(Color.WHITE)
                setPadding(dp(12), dp(7), dp(12), dp(7))
                setBackgroundResource(R.drawable.chip_choice)
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.rightMargin = dp(6)
            chip.layoutParams = lp
            chip.setOnClickListener {
                e.asset = if (a.gold) {
                    if (e.goldSource.checkedRadioButtonId == R.id.slot_gold_fut) AssetCatalog.GOLD_FUTURES else AssetCatalog.GOLD_SPOT
                } else a
                e.manual.setText("")
                highlightChips(e)
                updateAssetStatus(e)
                updatePreview()
            }
            e.chips[chipKey(a)] = chip
            e.assets.addView(chip)
        }
        highlightChips(e)
    }

    private fun highlightChips(e: SlotEditor) {
        val key = chipKey(e.asset)
        for ((k, chip) in e.chips) chip.isSelected = k == key
        e.goldSource.visibility = if (e.asset.gold) View.VISIBLE else View.GONE
        e.fav.text = if (Favorites.isFavorite(this, e.asset) ||
            (e.asset.gold && Favorites.list(this).any { it.gold })) "★" else "☆"
    }

    private fun updateAssetStatus(e: SlotEditor) {
        val a = e.asset
        e.status.text = "Актив: " + a.displayName + " · пара " + a.symbol +
            (if (a.source == PriceSource.FUTURES) " (фьючерс Binance)" else "")
        e.status.setTextColor(0xCCFFFFFF.toInt())
    }

    private fun checkManual(e: SlotEditor) {
        val raw = e.manual.text.toString()
        val asset = SymbolNormalizer.toAsset(raw)
        if (asset == null) {
            e.status.text = "Введите тикер, например DOT или DOTUSDT"
            e.status.setTextColor(0xFFFF9BAA.toInt())
            return
        }
        e.status.text = "Проверяем ${asset.symbol} на Binance…"
        e.check.isEnabled = false
        io.execute {
            val res = QuoteClient.checkSpotSymbol(asset.symbol)
            ui.post {
                e.check.isEnabled = true
                when (res) {
                    SymbolCheck.VALID -> {
                        e.asset = asset
                        highlightChips(e)
                        updateAssetStatus(e)
                        io.execute {
                            QuoteRepository.refresh(this, listOf(asset), forceCharts = true)
                            ui.post { updatePreview() }
                        }
                    }
                    SymbolCheck.NOT_FOUND -> {
                        e.status.text = "Пара ${asset.symbol} не найдена на Binance (спот)"
                        e.status.setTextColor(0xFFFF9BAA.toInt())
                    }
                    SymbolCheck.NETWORK_ERROR -> {
                        // не можем проверить — принимаем, если формат верный, но предупреждаем
                        e.asset = asset
                        highlightChips(e)
                        e.status.text = "Нет связи с Binance — пара ${asset.symbol} не проверена"
                        e.status.setTextColor(0xFFFFD166.toInt())
                        updatePreview()
                    }
                }
            }
        }
    }

    private fun selectedFiat(e: SlotEditor): Fiat = when (e.fiat.checkedRadioButtonId) {
        R.id.fiat_usdt -> Fiat.USDT
        R.id.fiat_rub -> Fiat.RUB
        R.id.fiat_eur -> Fiat.EUR
        R.id.fiat_tjs -> Fiat.TJS
        else -> Fiat.USD
    }

    private fun updateFxHint(e: SlotEditor) {
        val f = selectedFiat(e)
        e.fx.visibility = if (f.isUsd) View.GONE else View.VISIBLE
        if (!f.isUsd && e.fx.text.isNullOrBlank()) {
            val cached = FxRates.cachedRate(this, f)
            e.fx.hint = if (cached != null) "Курс ${f.code} за 1 USD (сейчас ≈ ${Format.qty(round2(cached))})"
            else "Курс ${f.code} за 1 USD (загрузится при сохранении)"
            if (cached == null) io.execute {
                val r = FxRates.rate(this, f)
                ui.post { if (r != null && e.fx.text.isNullOrBlank()) e.fx.hint = "Курс ${f.code} за 1 USD (сейчас ≈ ${Format.qty(round2(r))})" }
            }
        }
    }

    private fun updateDerived(e: SlotEditor) {
        if (!e.posOpen.isChecked) { e.derived.text = ""; return }
        val amountMode = e.mode.checkedRadioButtonId == R.id.slot_mode_amount
        if (!amountMode) {
            val q = PnlMath.parseDecimal(e.qty.text.toString())
            val en = PnlMath.parseDecimal(e.entryQ.text.toString())
            e.derived.text = if (q != null && en != null && q > 0 && en > 0)
                "Вложено ≈ " + Format.usdSigned(q * en).removePrefix("+") else ""
            return
        }
        val amount = PnlMath.parseDecimal(e.amount.text.toString())
        val entry = PnlMath.parseDecimal(e.entryA.text.toString())
        val fiat = selectedFiat(e)
        val fx = if (fiat.isUsd) 1.0 else (PnlMath.parseDecimal(e.fx.text.toString()) ?: FxRates.cachedRate(this, fiat))
        if (amount == null || entry == null || amount <= 0 || entry <= 0) { e.derived.text = ""; return }
        if (fx == null || fx <= 0) { e.derived.text = "Курс ${fiat.code} будет получен при сохранении"; return }
        val usd = PositionMath.amountUsd(amount, fiat, fx)
        val qty = PositionMath.qtyFromAmount(amount, fiat, fx, entry)
        e.derived.text = "≈ " + Format.usdSigned(usd).removePrefix("+") + " → количество " + Format.qty(round6(qty)) + " " + e.asset.ticker +
            (if (!fiat.isUsd) " (курс ${Format.qty(round2(fx))} ${fiat.code}/USD)" else "")
    }

    /** Собирает слоты из полей. Возвращает false при ошибке ввода. */
    private fun collectSlots(): Boolean {
        if (editors.isEmpty()) return true
        var ok = true
        val result = ArrayList<Slot>()
        for (e in editors) {
            val label = e.label.text.toString().trim()
            val enabled = e.posOpen.isChecked
            val amountMode = e.mode.checkedRadioButtonId == R.id.slot_mode_amount
            val isLong = e.longBtn.isChecked
            var pos = SlotPosition(enabled = enabled, isLong = isLong)
            if (!amountMode) {
                val q = PnlMath.parseDecimal(e.qty.text.toString())
                val en = PnlMath.parseDecimal(e.entryQ.text.toString())
                if (enabled && (q == null || q <= 0)) { e.qty.error = "Введите количество больше 0"; ok = false }
                if (enabled && (en == null || en <= 0)) { e.entryQ.error = "Введите цену входа больше 0"; ok = false }
                pos = pos.copy(mode = PositionMode.QTY, qty = q ?: 0.0, entry = en ?: 0.0)
            } else {
                val amount = PnlMath.parseDecimal(e.amount.text.toString())
                val en = PnlMath.parseDecimal(e.entryA.text.toString())
                val fiat = selectedFiat(e)
                var fx = if (fiat.isUsd) 1.0 else PnlMath.parseDecimal(e.fx.text.toString())
                if (fx == null && !fiat.isUsd) fx = FxRates.cachedRate(this, fiat)
                if (enabled && (amount == null || amount <= 0)) { e.amount.error = "Введите сумму больше 0"; ok = false }
                if (enabled && (en == null || en <= 0)) { e.entryA.error = "Введите цену входа больше 0"; ok = false }
                if (enabled && !fiat.isUsd && (fx == null || fx <= 0)) { e.fx.error = "Укажите курс"; ok = false }
                // 0 = курс ещё не известен (будет получен при сохранении)
                pos = pos.copy(mode = PositionMode.AMOUNT, amount = amount ?: 0.0, entry = en ?: 0.0, fiat = fiat, fxRate = fx ?: 0.0)
            }
            result.add(Slot(e.asset, label, pos, pinned = e.pin.isChecked && editors.size > 1))
        }
        slots = result
        return ok
    }

    // ---------------- Стили ----------------

    private val styleThumbs = HashMap<String, View>()

    private fun setupStyles() {
        val grid = findViewById<GridLayout>(R.id.cfg_styles)
        grid.removeAllViews()
        for (st in VisualStyle.entries) {
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            val thumb = FrameLayout(this)
            val iv = android.widget.ImageView(this).apply { scaleType = android.widget.ImageView.ScaleType.FIT_XY }
            thumb.addView(iv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            val sample = TextView(this).apply {
                text = "BTC\n$47 630"
                gravity = Gravity.CENTER
                textSize = 11f
                typeface = android.graphics.Typeface.create(st.fontFamily, android.graphics.Typeface.NORMAL)
            }
            thumb.addView(sample, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            cell.addView(thumb, LinearLayout.LayoutParams(dp(96), dp(60)))
            val name = TextView(this).apply {
                text = st.title
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
            }
            cell.addView(name)
            cell.setOnClickListener {
                style = st.id
                refreshStyleSelection()
                updatePreview()
            }
            cell.tag = st.id
            styleThumbs[st.id] = cell
            grid.addView(cell)
        }
        refreshStyleSelection()
    }

    private fun refreshStyleSelection() {
        for ((id, cell) in styleThumbs) {
            val st = VisualStyle.of(id)
            val thumb = (cell as LinearLayout).getChildAt(0) as FrameLayout
            val iv = thumb.getChildAt(0) as android.widget.ImageView
            val theme = StyleThemes.resolve(this, currentConfig().copy(style = id))
            iv.setImageBitmap(BackgroundRenderer.render(theme, 0, dp(96), dp(60), resources.displayMetrics.density))
            (thumb.getChildAt(1) as TextView).setTextColor(theme.textPrimary)
            cell.setBackgroundResource(if (id == style) R.drawable.thumb_selected else 0)
            st.title
        }
    }

    // ---------------- Шрифт, размер, отступы (v1.1.1) ----------------

    private fun setupTextOptions() {
        val row = findViewById<LinearLayout>(R.id.cfg_fonts)
        row.removeAllViews()
        fontChips.clear()
        for (f in WidgetFonts.ALL) {
            val chip = TextView(this).apply {
                text = f.title
                textSize = 13f
                setTextColor(Color.WHITE)
                setPadding(dp(12), dp(7), dp(12), dp(7))
                setBackgroundResource(R.drawable.chip_choice)
                if (f.family != null) typeface = android.graphics.Typeface.create(f.family, android.graphics.Typeface.NORMAL)
                setOnClickListener {
                    font = f.id
                    for ((k, c) in fontChips) c.isSelected = k == font
                    updatePreview()
                }
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.rightMargin = dp(6)
            row.addView(chip, lp)
            fontChips[f.id] = chip
        }
        for ((k, c) in fontChips) c.isSelected = k == font

        val ts = findViewById<RadioGroup>(R.id.cfg_text_size)
        ts.check(when (textSize) { "S" -> R.id.ts_s; "L" -> R.id.ts_l; else -> R.id.ts_m })
        ts.setOnCheckedChangeListener { _, id ->
            textSize = when (id) { R.id.ts_s -> "S"; R.id.ts_l -> "L"; else -> "M" }
            updatePreview()
        }
        val den = findViewById<RadioGroup>(R.id.cfg_density)
        den.check(when (density) { "compact" -> R.id.den_compact; "airy" -> R.id.den_airy; else -> R.id.den_normal })
        den.setOnCheckedChangeListener { _, id ->
            density = when (id) { R.id.den_compact -> "compact"; R.id.den_airy -> "airy"; else -> "normal" }
            updatePreview()
        }
    }

    // ---------------- Цвета ----------------

    private fun setupColors() {
        val grid = findViewById<GridLayout>(R.id.cfg_colors)
        grid.removeAllViews()
        val items = ArrayList<Pair<String, String>>()
        ColorPresets.ALL.forEach { items.add(it.id to it.title) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) items.add(ColorPresets.AUTO_ID to "Авто (Material You)")
        items.add(ColorPresets.CUSTOM_ID to "Свой цвет")
        for ((id, title) in items) {
            val tv = TextView(this).apply {
                text = title
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                val color = when (id) {
                    ColorPresets.CUSTOM_ID -> customColor ?: 0xFF888888.toInt()
                    ColorPresets.AUTO_ID -> if (Build.VERSION.SDK_INT >= 31) getColor(android.R.color.system_accent1_400) else 0xFF888888.toInt()
                    else -> ColorPresets.byId(id).tint
                }
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(StyleThemes.withAlpha(color or 0xFF000000.toInt(), 0.85f))
                    setStroke(dp(2), Color.TRANSPARENT)
                }
                tag = id
            }
            val lp = GridLayout.LayoutParams()
            lp.width = 0
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            lp.setMargins(dp(3), dp(3), dp(3), dp(3))
            tv.layoutParams = lp
            tv.setOnClickListener {
                colorPreset = id
                refreshColorSelection()
                updatePreview()
            }
            grid.addView(tv)
        }
        val listener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                if (!fromUser) return
                val h = findViewById<SeekBar>(R.id.cfg_hue).progress.toFloat()
                val s = findViewById<SeekBar>(R.id.cfg_sat).progress / 100f
                val v = findViewById<SeekBar>(R.id.cfg_val).progress / 100f
                customColor = Color.HSVToColor(floatArrayOf(h, s, v))
                colorPreset = ColorPresets.CUSTOM_ID
                findViewById<TextView>(R.id.cfg_custom_hex).text = String.format("#%06X", 0xFFFFFF and customColor!!)
                refreshColorSelection()
                updatePreview()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        }
        listOf(R.id.cfg_hue, R.id.cfg_sat, R.id.cfg_val).forEach { findViewById<SeekBar>(it).setOnSeekBarChangeListener(listener) }
        customColor?.let {
            val hsv = FloatArray(3)
            Color.colorToHSV(it, hsv)
            findViewById<SeekBar>(R.id.cfg_hue).progress = hsv[0].toInt()
            findViewById<SeekBar>(R.id.cfg_sat).progress = (hsv[1] * 100).toInt()
            findViewById<SeekBar>(R.id.cfg_val).progress = (hsv[2] * 100).toInt()
            findViewById<TextView>(R.id.cfg_custom_hex).text = String.format("#%06X", 0xFFFFFF and it)
        }
        refreshColorSelection()
    }

    private fun refreshColorSelection() {
        val grid = findViewById<GridLayout>(R.id.cfg_colors)
        for (i in 0 until grid.childCount) {
            val tv = grid.getChildAt(i)
            val selected = tv.tag == colorPreset
            (tv.background as? GradientDrawable)?.setStroke(dp(2), if (selected) Color.WHITE else Color.TRANSPARENT)
        }
        findViewById<View>(R.id.cfg_custom_block).visibility =
            if (colorPreset == ColorPresets.CUSTOM_ID) View.VISIBLE else View.GONE
    }

    // ---------------- Прозрачность ----------------

    private fun setupTransparency() {
        val sb = findViewById<SeekBar>(R.id.cfg_transparency)
        sb.progress = transparency
        findViewById<TextView>(R.id.cfg_transparency_value).text = "$transparency%"
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                transparency = p
                findViewById<TextView>(R.id.cfg_transparency_value).text = "$p%"
                updatePreview()
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
    }

    // ---------------- Предпросмотр ----------------

    /** Слоты с учётом текущих значений полей (без строгой проверки). */
    private fun snapshotSlots(): List<Slot> = editors.map { e ->
        val label = e.label.text.toString().trim()
        val enabled = e.posOpen.isChecked
        val amountMode = e.mode.checkedRadioButtonId == R.id.slot_mode_amount
        val isLong = e.longBtn.isChecked
        val fiat = selectedFiat(e)
        var fx = if (fiat.isUsd) 1.0 else (PnlMath.parseDecimal(e.fx.text.toString()) ?: FxRates.cachedRate(this, fiat) ?: 0.0)
        if (fiat.isUsd) fx = 1.0
        val pos = SlotPosition(
            enabled = enabled,
            mode = if (amountMode) PositionMode.AMOUNT else PositionMode.QTY,
            qty = PnlMath.parseDecimal(e.qty.text.toString()) ?: 0.0,
            entry = PnlMath.parseDecimal((if (amountMode) e.entryA else e.entryQ).text.toString()) ?: 0.0,
            isLong = isLong,
            amount = PnlMath.parseDecimal(e.amount.text.toString()) ?: 0.0,
            fiat = fiat,
            fxRate = fx,
        )
        Slot(e.asset, label, pos, pinned = e.pin.isChecked && editors.size > 1)
    }

    private fun currentConfig(): WidgetConfig = WidgetConfig(
        slots = if (editors.isEmpty()) slots.toList() else snapshotSlots(),
        transparency = transparency,
        colorPreset = colorPreset,
        customColor = customColor,
        style = style,
        font = font,
        textSize = textSize,
        density = density,
    )

    private fun updatePreview() {
        val container = findViewById<FrameLayout>(R.id.cfg_preview)
        val cfg = currentConfig()
        val layout = CoinWidgetRenderer.layoutFor(cfg)
        container.removeAllViews()
        val v = LayoutInflater.from(this).inflate(layout, container, false)
        container.addView(v)
        // размер предпросмотра в dp
        val wPx = if (container.width > 0) container.width else resources.displayMetrics.widthPixels - dp(52)
        val hPx = if (container.height > 0) container.height else dp(230)
        val d = resources.displayMetrics.density
        val size = WidgetSize((wPx / d).toInt(), (hPx / d).toInt())
        try {
            CoinWidgetRenderer.bind(this, ViewSink(v), cfg, size)
        } catch (e: Exception) {
            android.util.Log.w("CoinConfig", "preview failed", e)
        }
    }

    // ---------------- Сохранение ----------------

    private fun save() {
        if (!collectSlots()) {
            Toast.makeText(this, "Проверьте введённые значения", Toast.LENGTH_SHORT).show()
            return
        }
        // режим суммы без курса: получаем текущий курс
        val needFx = slots.any { it.position.mode == PositionMode.AMOUNT && !it.position.fiat.isUsd && it.position.fxRate <= 0 }
        if (needFx) {
            io.execute {
                val updated = slots.map { s ->
                    val p = s.position
                    if (p.mode == PositionMode.AMOUNT && !p.fiat.isUsd && p.fxRate <= 0) {
                        val r = FxRates.rate(this, p.fiat)
                        if (r != null) s.copy(position = p.copy(fxRate = r)) else s
                    } else s
                }
                ui.post {
                    slots = updated.toMutableList()
                    finishSave()
                }
            }
            return
        }
        // если курс не указан и есть кэш — фиксируем его
        finishSave()
    }

    private fun finishSave() {
        // слоты уже собраны и проверены в collectSlots(); currentConfig() читает поля заново
        // и потерял бы курс, полученный из сети
        prefs.saveWidgetConfig(widgetId, currentConfig().copy(slots = slots.toList()))
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        setResult(RESULT_OK, result)
        val app = applicationContext
        val assets = slots.map { it.asset }
        CoinWidgetRenderer.update(app, AppWidgetManager.getInstance(app), widgetId)
        Thread {
            QuoteRepository.refresh(app, assets)
            CoinWidgetRenderer.updateAll(app)
        }.start()
        PriceRefreshService.refreshNow(app)
        finish()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun round2(v: Double) = Math.round(v * 100) / 100.0
    private fun round6(v: Double) = Math.round(v * 1e6) / 1e6
}
