package com.shamil.cryptowidget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import android.util.Log

/**
 * Foreground-служба (тип dataSync), которая обновляет цены, PNL и графики
 * с выбранным интервалом (30 с … 10 мин). Видна в шторке уведомлений.
 */
class PriceRefreshService : Service() {

    private lateinit var thread: HandlerThread
    private lateinit var handler: Handler
    private var loopRunning = false
    private var nextTickAt = 0L

    private val tick = object : Runnable {
        override fun run() {
            val started = SystemClock.elapsedRealtime()
            try {
                val assets = WidgetRegistry.allAssets(this@PriceRefreshService)
                if (assets.isNotEmpty()) QuoteRepository.refresh(this@PriceRefreshService, assets)
            } catch (e: Exception) {
                Log.w(TAG, "refresh failed", e)
            }
            try {
                CoinWidgetRenderer.updateAll(this@PriceRefreshService)
                updateNotification()
            } catch (e: Exception) {
                Log.w(TAG, "widget update failed", e)
            }
            val intervalMs = Prefs(this@PriceRefreshService).intervalSec * 1000L
            val spent = SystemClock.elapsedRealtime() - started
            val delay = (intervalMs - spent).coerceAtLeast(1_000L)
            nextTickAt = SystemClock.elapsedRealtime() + delay
            handler.postDelayed(this, delay)
        }
    }

    override fun onCreate() {
        super.onCreate()
        thread = HandlerThread("crypto-refresh").also { it.start() }
        handler = Handler(thread.looper)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!startForegroundSafely()) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REFRESH_NOW -> {
                handler.removeCallbacks(tick)
                loopRunning = true
                handler.post(tick)
            }
            ACTION_RESCHEDULE -> {
                // новый интервал применяется сразу
                handler.removeCallbacks(tick)
                loopRunning = true
                val intervalMs = Prefs(this).intervalSec * 1000L
                // сразу перерисовываем виджет и уведомление (без лишнего запроса в сеть),
                // следующий сетевой тик — через новый интервал
                try {
                    CoinWidgetRenderer.updateAll(this@PriceRefreshService)
                    updateNotification()
                } catch (e: Exception) {
                    Log.w(TAG, "reschedule update failed", e)
                }
                nextTickAt = SystemClock.elapsedRealtime() + intervalMs
                handler.postDelayed(tick, intervalMs)
            }
            else -> {
                if (!hasWidgets(this)) {
                    // виджетов нет (например, перезапуск после удаления) — служба не нужна
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (!loopRunning) {
                    loopRunning = true
                    handler.post(tick)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        loopRunning = false
        handler.removeCallbacksAndMessages(null)
        thread.quitSafely()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafely(): Boolean {
        return try {
            val n = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIF_ID, n)
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "startForeground failed", e)
            false
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val ch = NotificationChannel(
                CHANNEL_ID, "Обновление цен", NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Постоянное уведомление фоновой службы, которая обновляет виджет"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val prefs = Prefs(this)
        val widgets = WidgetRegistry.widgetIds(this).size
        val total = WidgetRegistry.totalPnl(this)
        val text = buildString {
            append("Обновление каждые ").append(intervalLabel(prefs.intervalSec))
            if (prefs.lastUpdateMs > 0) append(" · ").append(Format.time(prefs.lastUpdateMs))
            if (prefs.lastError) append(" · нет сети")
            append(" · Виджетов: ").append(widgets)
            if (total.positions > 0) append(" · Итого PNL ").append(Format.usdSigned(total.usd))
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION") Notification.Builder(this)
        }
        b.setContentTitle("Крипто Виджет: обновление цен")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_chart)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            @Suppress("DEPRECATION") b.setPriority(Notification.PRIORITY_LOW)
        }
        return b.build()
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification())
    }

    companion object {
        private const val TAG = "PriceRefreshService"
        private const val CHANNEL_ID = "crypto_widget_refresh"
        private const val NOTIF_ID = 1001
        const val ACTION_REFRESH_NOW = "com.shamil.cryptowidget.service.REFRESH_NOW"
        const val ACTION_RESCHEDULE = "com.shamil.cryptowidget.service.RESCHEDULE"
        const val ACTION_STOP = "com.shamil.cryptowidget.service.STOP"

        fun intervalLabel(sec: Int): String = when (sec) {
            30 -> "30 сек"
            60 -> "1 мин"
            120 -> "2 мин"
            300 -> "5 мин"
            600 -> "10 мин"
            else -> "$sec с"
        }

        fun hasWidgets(context: Context): Boolean =
            AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, CryptoWidgetProvider::class.java)).isNotEmpty()

        /** Запускает службу, если на экране есть хотя бы один виджет. */
        fun start(context: Context) {
            if (!hasWidgets(context)) return
            send(context, null)
        }

        fun refreshNow(context: Context) = send(context, ACTION_REFRESH_NOW)
        fun reschedule(context: Context) {
            if (hasWidgets(context)) send(context, ACTION_RESCHEDULE)
        }

        /** Обновить текст уведомления / цикл сразу после изменения настроек. */
        fun rescheduleIfRunning(context: Context) {
            if (hasWidgets(context)) send(context, ACTION_RESCHEDULE)
        }

        private fun send(context: Context, action: String?) {
            val i = Intent(context, PriceRefreshService::class.java)
            if (action != null) i.action = action
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(i)
                } else {
                    context.startService(i)
                }
            } catch (e: Exception) {
                // Android 12+: запуск foreground-службы из фона может быть запрещён.
                Log.w(TAG, "cannot start service", e)
            }
        }
    }
}
