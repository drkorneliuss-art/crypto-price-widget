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
