package com.shamil.cryptowidget

import android.media.AudioManager
import android.media.ToneGenerator

/** Эффекты обновления: подсветка направления цены и тихий звук. */
object RefreshEffects {
    /** Направление изменения цены для каждого актива: +1, −1 или 0. */
    fun directions(before: Map<String, Double>, now: (String) -> Double): Map<String, Int> =
        before.mapValues { (k, old) -> direction(old, now(k)) }

    internal fun direction(old: Double, new: Double): Int = when {
        old.isNaN() || new.isNaN() -> 0
        new > old -> 1
        new < old -> -1
        else -> 0
    }

    /** Короткий негромкий сигнал в потоке уведомлений (учитывает беззвучный режим). */
    fun beep() {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35)
            tg.startTone(ToneGenerator.TONE_PROP_ACK, 120)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tg.release() }, 400)
        } catch (e: Exception) {
            // нет аудио — ничего страшного
        }
    }
}
