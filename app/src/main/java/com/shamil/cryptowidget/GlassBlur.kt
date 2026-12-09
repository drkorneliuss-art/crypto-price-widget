package com.shamil.cryptowidget

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.View

/** Настоящее размытие фона под стеклом на Android 12+ (API 31). Ниже — только полупрозрачность. */
object GlassBlur {
    fun blurBackground(background: View, radiusPx: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            background.setRenderEffect(
                RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
            )
        }
    }
}
