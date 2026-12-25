package com.lladlam.melox.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.LinearGradient
import android.graphics.Shader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.platform.LocalView

/**
 * 歌词页的真 HDR 高光（对照 Sonify 的 `LyricHdr`）。
 *
 * 思路一致但实现更小：
 * - API 34+ 把窗口切到 `COLOR_MODE_HDR`，已唱的字用**线性光**提亮后经 shader 画进画布
 *   （Compose 的 `drawText(color=)` 会把颜色截到 8 位，画不出超出 SDR 白的高光）；
 * - 峰值保守取 2.2× SDR 白，避免面板 tone-mapper 把彩色漂白；
 * - 不支持 / 开关关闭 / 切窗失败时 `boost` 恒为 1、shader 为 null，整条链路退回 SDR。
 */
object MeloXLyricHdr {
    /** 峰值倍数。Sonify 用 2.4，我们保守一点，先看真机表现再决定是否上调。 */
    private const val MaxBoost = 2.2f

    /** 窗口是否真的处在 HDR 颜色模式（由 [MeloXLyricHdrWindow] 维护）。 */
    var windowActive by mutableStateOf(false)
        internal set

    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= 34

    /** 0..1 强度 → 实际提亮倍数；未生效时恰好是 1。 */
    fun boost(strength: Float): Float {
        if (!windowActive) return 1f
        val s = strength.coerceIn(0f, 1f)
        return if (s <= 0.001f) 1f else 1f + (MaxBoost - 1f) * s
    }

    /**
     * 给 `android.graphics.Paint` 用的恒定渐变 shader：颜色在线性光里放大 [boost] 倍。
     * Compose 的颜色对象到不了扩展范围，必须经 `android.graphics.Color.pack` 带
     * `LINEAR_EXTENDED_SRGB` 色彩空间。
     */
    fun shader(argb: Int, boost: Float): Shader? {
        if (boost <= 1.001f || Build.VERSION.SDK_INT < 29) return null
        val lifted = lift(Color(argb), boost)
        val space = android.graphics.ColorSpace.get(
            android.graphics.ColorSpace.Named.LINEAR_EXTENDED_SRGB,
        )
        val packed = android.graphics.Color.pack(
            lifted.red,
            lifted.green,
            lifted.blue,
            lifted.alpha,
            space,
        )
        return LinearGradient(0f, 0f, 1f, 0f, longArrayOf(packed, packed), null, Shader.TileMode.CLAMP)
    }

    /** 线性光等比放大，保持色度不变；接近白/灰时整体放大。 */
    private fun lift(color: Color, gain: Float): Color {
        val linear = color.convert(ColorSpaces.LinearExtendedSrgb)
        val g = gain.coerceIn(1f, 7f)
        return Color(
            red = (linear.red * g).coerceIn(-0.5f, 7.4f),
            green = (linear.green * g).coerceIn(-0.5f, 7.4f),
            blue = (linear.blue * g).coerceIn(-0.5f, 7.4f),
            alpha = linear.alpha,
            colorSpace = ColorSpaces.LinearExtendedSrgb,
        )
    }
}

/**
 * 需要 HDR 时把当前 Activity 的窗口切到 HDR 颜色模式，离开时还原。
 * 只有 API 34+ 才动窗口；低版本什么都不做。
 */
@Composable
fun MeloXLyricHdrWindow(enabled: Boolean) {
    if (Build.VERSION.SDK_INT < 34) {
        MeloXLyricHdr.windowActive = false
        return
    }
    val view = LocalView.current
    val window = remember(view) { view.context.findActivity()?.window }
    DisposableEffect(window, enabled) {
        if (window == null) {
            MeloXLyricHdr.windowActive = false
            return@DisposableEffect onDispose { }
        }
        val previousMode = window.attributes?.colorMode ?: ActivityInfo.COLOR_MODE_DEFAULT
        if (enabled) {
            window.attributes = window.attributes.apply { colorMode = ActivityInfo.COLOR_MODE_HDR }
            MeloXLyricHdr.windowActive = true
        } else {
            MeloXLyricHdr.windowActive = false
        }
        onDispose {
            window.attributes = window.attributes.apply { colorMode = previousMode }
            MeloXLyricHdr.windowActive = false
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
