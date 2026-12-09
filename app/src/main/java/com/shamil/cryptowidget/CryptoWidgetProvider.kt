package com.shamil.cryptowidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

/** Провайдер виджета «Крипто: монета» (1–10 слотов). Тот же компонент, что и виджет v1.0. */
class CryptoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) CoinWidgetRenderer.update(context, appWidgetManager, id)
        PriceRefreshService.start(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        CoinWidgetRenderer.update(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = Prefs(context)
        for (id in appWidgetIds) prefs.deleteWidgetConfig(id)
    }

    override fun onEnabled(context: Context) {
        PriceRefreshService.start(context)
    }

    override fun onDisabled(context: Context) {
        context.stopService(Intent(context, PriceRefreshService::class.java))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            PriceRefreshService.refreshNow(context)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.shamil.cryptowidget.REFRESH"
    }
}
