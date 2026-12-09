package com.shamil.cryptowidget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Избранные активы (★) — показываются первыми при выборе актива. */
object Favorites {
    internal fun toJson(list: List<Asset>): String {
        val arr = JSONArray()
        for (a in list) arr.put(assetToJson(a))
        return arr.toString()
    }

    internal fun fromJson(s: String?): List<Asset> = try {
        val arr = JSONArray(s ?: "[]")
        (0 until arr.length()).mapNotNull { assetFromJson(arr.optJSONObject(it)) }.distinctBy { it.key }
    } catch (e: Exception) {
        emptyList()
    }

    fun list(context: Context): List<Asset> = fromJson(Prefs(context).favoritesJson)

    fun isFavorite(context: Context, a: Asset): Boolean = list(context).any { it.key == a.key }

    /** Переключает ★ и возвращает новое состояние. */
    fun toggle(context: Context, a: Asset): Boolean {
        val cur = list(context).toMutableList()
        val was = cur.removeAll { it.key == a.key }
        if (!was) cur.add(a)
        Prefs(context).favoritesJson = toJson(cur)
        return !was
    }

    fun assetToJson(a: Asset): JSONObject = JSONObject()
        .put("symbol", a.symbol).put("source", a.source.name).put("gold", a.gold)

    fun assetFromJson(o: JSONObject?): Asset? {
        if (o == null) return null
        val sym = o.optString("symbol", "")
        if (sym.isBlank()) return null
        return Asset(
            sym,
            runCatching { PriceSource.valueOf(o.optString("source", "SPOT")) }.getOrDefault(PriceSource.SPOT),
            o.optBoolean("gold", false),
        )
    }

    /** Варианты быстрого выбора: сначала избранное, затем топ-10 и золото (без повторов). */
    fun quickPicks(favs: List<Asset>): List<Asset> {
        val base = AssetCatalog.TOP10 + listOf(AssetCatalog.GOLD_SPOT)
        val favKeys = favs.map { if (it.gold) "GOLD" else it.key }.toSet()
        val ordered = favs +
            base.filter { (if (it.gold) "GOLD" else it.key) !in favKeys }
        return ordered.distinctBy { if (it.gold) "GOLD" else it.key }
    }
}
