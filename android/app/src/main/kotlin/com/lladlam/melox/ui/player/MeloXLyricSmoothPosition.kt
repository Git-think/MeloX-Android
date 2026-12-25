package com.lladlam.melox.ui.player

import kotlin.math.abs

/**
 * 歌词位置的帧内插值器（对应 Sonify 的 `LyricPositionClock`）。
 *
 * 播放器回报的位置是**离散**的（回调间隔不定），逐字扫光直接吃它会在两次回调之间
 * 停住、下一次回调再跳一段 —— 120Hz 屏上看得见「一顿一顿」。
 *
 * 这里按两次绘制之间的真实时间差线性推进显示位置，再用 25% 的软校正贴回播放器
 * 位置；只有偏差超过 240ms（seek / 换曲 / 拖动进度条）才直接对齐，避免画面乱跳。
 */
internal class MeloXLyricSmoothPosition {
    private var lastNanos = 0L
    private var displayedMs = 0L

    fun read(realMs: Long, playing: Boolean, speed: Float): Long {
        val now = System.nanoTime()
        if (!playing || speed <= 0f || lastNanos == 0L) {
            lastNanos = now
            displayedMs = realMs
            return realMs
        }
        val deltaMs = ((now - lastNanos) / 1_000_000L).coerceIn(0L, 40L)
        lastNanos = now
        displayedMs += (deltaMs * speed).toLong()
        val error = realMs - displayedMs
        displayedMs = when {
            abs(error) > 240L -> realMs
            else -> displayedMs + (error * 0.25f).toLong()
        }
        return displayedMs
    }
}
