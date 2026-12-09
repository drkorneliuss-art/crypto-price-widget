package com.shamil.cryptowidget

/** Откуда брать цены актива. */
enum class PriceSource { SPOT, FUTURES }

/**
 * Актив слота виджета.
 * [symbol] — торговая пара Binance (BTCUSDT, PAXGUSDT …; для фьючерса XAUUSDT).
 * [gold] — золото (отображается как «Золото · XAU/USD (PAXG)»).
 */
data class Asset(
    val symbol: String,
    val source: PriceSource = PriceSource.SPOT,
    val gold: Boolean = false,
) {
    /** Ключ кэша: у спота и фьючерса золота разные цены. */
    val key: String get() = if (source == PriceSource.FUTURES) "F:$symbol" else symbol

    /** Короткий тикер для строки: BTC, XAU … */
    val ticker: String
        get() = when {
            gold -> "XAU"
            symbol.endsWith("USDT") -> symbol.removeSuffix("USDT")
            else -> symbol
        }

    /** Полное имя для одиночного виджета. */
    val displayName: String
        get() = when {
            gold && source == PriceSource.FUTURES -> "Золото · XAU/USD (фьючерс)"
            gold -> "Золото · XAU/USD (PAXG)"
            else -> ticker
        }

    val isGold: Boolean get() = gold
}

object AssetCatalog {
    /** Топ-10 без стейблкоинов — быстрый выбор. */
    val TOP10: List<Asset> = listOf("BTC", "ETH", "XRP", "SOL", "BNB", "DOGE", "ADA", "TRX", "LINK", "AVAX")
        .map { Asset(it + "USDT") }

    val GOLD_SPOT = Asset("PAXGUSDT", PriceSource.SPOT, gold = true)
    val GOLD_FUTURES = Asset("XAUUSDT", PriceSource.FUTURES, gold = true)

    val DEFAULT = TOP10[0]
}

/** Разбор введённого тикера: «btc», «BTCUSDT», «btc/usdt» → BTCUSDT. */
object SymbolNormalizer {
    private val ALLOWED = Regex("^[A-Z0-9]{1,20}$")

    /**
     * Возвращает пару вида XXXUSDT в верхнем регистре или null, если ввод пустой/недопустимый.
     * XAU и GOLD считаются золотом (спот PAXGUSDT).
     */
    fun normalize(raw: String?): String? {
        if (raw == null) return null
        var s = raw.trim().uppercase(java.util.Locale.US)
            .replace(" ", "").replace("/", "").replace("-", "").replace("_", "")
        if (s.isEmpty()) return null
        if (s == "XAU" || s == "GOLD" || s == "XAUUSD" || s == "PAXG") return "PAXGUSDT"
        if (!s.endsWith("USDT")) s += "USDT"
        val base = s.removeSuffix("USDT")
        if (base.isEmpty()) return null
        if (!ALLOWED.matches(base)) return null
        return s
    }

    /** Актив по вводу пользователя (ручной ввод). */
    fun toAsset(raw: String?): Asset? {
        val sym = normalize(raw) ?: return null
        return if (sym == "PAXGUSDT") AssetCatalog.GOLD_SPOT else Asset(sym)
    }
}

object SlotPrefill {
    /**
     * Доводит список слотов до [count]: новые слоты заполняются из топ-10 по порядку,
     * пропуская уже использованные активы. Лишние слоты в конце отбрасываются.
     */
    fun resize(existing: List<Slot>, count: Int): List<Slot> {
        val n = count.coerceIn(1, 10)
        if (existing.size >= n) return existing.take(n)
        val out = existing.toMutableList()
        val used = existing.map { it.asset.key }.toMutableSet()
        for (a in AssetCatalog.TOP10) {
            if (out.size >= n) break
            if (a.key in used) continue
            out.add(Slot(asset = a))
            used.add(a.key)
        }
        // на случай, если топ-10 закончился (например, все заняты золотом) — повторяем BTC
        while (out.size < n) out.add(Slot(asset = AssetCatalog.DEFAULT))
        return out
    }
}
