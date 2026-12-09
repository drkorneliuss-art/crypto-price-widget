package com.shamil.cryptowidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

class CryptoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) WidgetRenderer.update(context, appWidgetManager, id)
        PriceRefreshService.start(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        WidgetRenderer.update(context, appWidgetManager, appWidgetId)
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
