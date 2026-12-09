package com.shamil.cryptowidget

import android.content.Context
import android.content.SharedPreferences

/** Локальное хранилище: кэш цен, свечей, настройки и позиции. Ничего не отправляется в сеть. */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("crypto_widget", Context.MODE_PRIVATE)

    // ---------- Интервал ----------
    var intervalSec: Int
        get() = sp.getInt(KEY_INTERVAL, DEFAULT_INTERVAL_SEC).let { if (it in INTERVALS_SEC) it else DEFAULT_INTERVAL_SEC }
        set(v) = sp.edit().putInt(KEY_INTERVAL, v).apply()

    // ---------- Динамический цвет (Android 12+) ----------
    var dynamicColor: Boolean
        get() = sp.getBoolean(KEY_DYNAMIC, false)
        set(v) = sp.edit().putBoolean(KEY_DYNAMIC, v).apply()

    // ---------- Кэш цен ----------
    fun savePrice(c: Coin, price: Double, changePct: Double) {
        sp.edit()
            .putLong(priceKey(c), price.toRawBits())
            .putLong(changeKey(c), changePct.toRawBits())
            .apply()
    }

    fun price(c: Coin): Double = sp.getLong(priceKey(c), Double.NaN.toRawBits()).let(Double::fromBits)
    fun changePct(c: Coin): Double = sp.getLong(changeKey(c), Double.NaN.toRawBits()).let(Double::fromBits)

    var lastUpdateMs: Long
        get() = sp.getLong(KEY_LAST_UPDATE, 0L)
        set(v) = sp.edit().putLong(KEY_LAST_UPDATE, v).apply()

    var lastError: Boolean
        get() = sp.getBoolean(KEY_LAST_ERROR, false)
        set(v) = sp.edit().putBoolean(KEY_LAST_ERROR, v).apply()

    // ---------- Кэш свечей (цены закрытия) ----------
    fun saveCloses(c: Coin, weekly: Boolean, closes: List<Double>) {
        sp.edit().putString(closesKey(c, weekly), closes.joinToString(",")).apply()
        if (weekly) sp.edit().putLong(KEY_WEEK_FETCHED, System.currentTimeMillis()).apply()
    }

    fun closes(c: Coin, weekly: Boolean): List<Double> {
        val s = sp.getString(closesKey(c, weekly), null) ?: return emptyList()
        return s.split(',').mapNotNull { it.toDoubleOrNull() }
    }

    var weekFetchedMs: Long
        get() = sp.getLong(KEY_WEEK_FETCHED, 0L)
        set(v) = sp.edit().putLong(KEY_WEEK_FETCHED, v).apply()

    // ---------- Позиции ----------
    fun position(c: Coin): Position = Position(
        open = sp.getBoolean("pos_${c.name}_open", false),
        qty = Double.fromBits(sp.getLong("pos_${c.name}_qty", 0.0.toRawBits())),
        entry = Double.fromBits(sp.getLong("pos_${c.name}_entry", 0.0.toRawBits())),
        isLong = sp.getBoolean("pos_${c.name}_long", true),
    )

    fun savePosition(c: Coin, p: Position) {
        sp.edit()
            .putBoolean("pos_${c.name}_open", p.open)
            .putLong("pos_${c.name}_qty", p.qty.toRawBits())
            .putLong("pos_${c.name}_entry", p.entry.toRawBits())
            .putBoolean("pos_${c.name}_long", p.isLong)
            .apply()
    }

    private fun priceKey(c: Coin) = "price_${c.name}"
    private fun changeKey(c: Coin) = "chg_${c.name}"
    private fun closesKey(c: Coin, weekly: Boolean) = (if (weekly) "k7d_" else "k24h_") + c.name

    // ---------- v1.1: настройки виджетов по appWidgetId ----------
    fun widgetConfig(widgetId: Int): WidgetConfig? =
        WidgetConfigJson.fromJson(sp.getString("wc_$widgetId", null))

    fun saveWidgetConfig(widgetId: Int, c: WidgetConfig) {
        sp.edit().putString("wc_$widgetId", WidgetConfigJson.toJson(c)).apply()
    }

    fun deleteWidgetConfig(widgetId: Int) {
        sp.edit().remove("wc_$widgetId").apply()
    }

    // ---------- v1.1: котировки по ключу актива ----------
    private fun k(prefix: String, key: String) = "q_${prefix}_$key"

    fun saveQuote(key: String, price: Double, c1h: Double, c24h: Double, c7d: Double) {
        sp.edit()
            .putLong(k("p", key), price.toRawBits())
            .putLong(k("1h", key), c1h.toRawBits())
            .putLong(k("24h", key), c24h.toRawBits())
            .putLong(k("7d", key), c7d.toRawBits())
            .apply()
    }

    private fun d(name: String): Double = Double.fromBits(sp.getLong(name, Double.NaN.toRawBits()))

    fun qPrice(key: String) = d(k("p", key))
    fun q1h(key: String) = d(k("1h", key))
    fun q24h(key: String) = d(k("24h", key))
    fun q7d(key: String) = d(k("7d", key))

    fun saveQuoteCloses(key: String, weekly: Boolean, closes: List<Double>) {
        sp.edit().putString(k(if (weekly) "k7" else "k24", key), closes.joinToString(",")).apply()
        if (weekly) sp.edit().putLong(k("k7t", key), System.currentTimeMillis()).apply()
    }

    fun quoteCloses(key: String, weekly: Boolean): List<Double> {
        val s = sp.getString(k(if (weekly) "k7" else "k24", key), null) ?: return emptyList()
        return s.split(',').mapNotNull { it.toDoubleOrNull() }
    }

    fun weekFetchedFor(key: String): Long = sp.getLong(k("k7t", key), 0L)

    /** Источник золота, который реально ответил последним: binance / futures / coingecko. */
    var goldSpotSourceUsed: String
        get() = sp.getString("gold_src", "") ?: ""
        set(v) = sp.edit().putString("gold_src", v).apply()

    // ---------- v1.1: курсы валют ----------
    fun fxRate(f: Fiat): Double? {
        val v = d("fx_${f.code}")
        return if (v.isNaN() || v <= 0) null else v
    }

    fun saveFxRates(m: Map<Fiat, Double>) {
        val e = sp.edit()
        for ((f, v) in m) e.putLong("fx_${f.code}", v.toRawBits())
        e.putLong("fx_time", System.currentTimeMillis())
        e.apply()
    }

    val fxFetchedMs: Long get() = sp.getLong("fx_time", 0L)

    // ---------- v1.1.1: общие настройки ----------
    /** Биржа-источник спотовых цен: binance / bybit / okx. */
    var exchange: String
        get() = Exchanges.normalize(sp.getString("exchange", Exchanges.DEFAULT))
        set(v) = sp.edit().putString("exchange", Exchanges.normalize(v)).apply()

    /** Короткая подсветка цены при обновлении. */
    var refreshAnimation: Boolean
        get() = sp.getBoolean("refresh_anim", true)
        set(v) = sp.edit().putBoolean("refresh_anim", v).apply()

    /** Тихий звук при обновлении (по умолчанию выключен). */
    var refreshSound: Boolean
        get() = sp.getBoolean("refresh_sound", false)
        set(v) = sp.edit().putBoolean("refresh_sound", v).apply()

    /** Биржа, с которой реально пришла цена актива. */
    fun saveSourceUsed(key: String, exchangeId: String) { sp.edit().putString("q_src_$key", exchangeId).apply() }
    fun sourceUsed(key: String): String = sp.getString("q_src_$key", "") ?: ""

    /** Избранные активы (JSON-массив). */
    var favoritesJson: String
        get() = sp.getString("favorites", "[]") ?: "[]"
        set(v) = sp.edit().putString("favorites", v).apply()

    /** Алерты по цене (JSON-массив). */
    var alertsJson: String
        get() = sp.getString("alerts", "[]") ?: "[]"
        set(v) = sp.edit().putString("alerts", v).commit().let { }

    companion object {
        val INTERVALS_SEC = listOf(30, 60, 120, 300, 600)
        const val DEFAULT_INTERVAL_SEC = 60
        private const val KEY_INTERVAL = "interval_sec"
        private const val KEY_DYNAMIC = "dynamic_color"
        private const val KEY_LAST_UPDATE = "last_update"
        private const val KEY_LAST_ERROR = "last_error"
        private const val KEY_WEEK_FETCHED = "week_fetched"
    }
}
