package com.lladlam.melox.ui.discovery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

/** Picks a time-aware greeting for the Home header so the giant title feels alive. */
internal fun selectHomeGreeting(
    hourOfDay: Int,
    isChinese: Boolean,
    seed: Int,
): String {
    val hour = hourOfDay.coerceIn(0, 23)
    val candidates = if (isChinese) {
        when (hour) {
            in 5..8 -> listOf("早上好", "早安", "你好", "欢迎回来")
            in 9..11 -> listOf("上午好", "你好", "欢迎回来", "今天听点什么")
            in 12..13 -> listOf("中午好", "午安", "欢迎回来", "你好")
            in 14..17 -> listOf("下午好", "你好", "欢迎回来", "午后时光")
            in 18..22 -> listOf("晚上好", "你好", "欢迎回来", "夜晚好时光")
            else -> listOf("夜深了", "晚安", "欢迎回来", "夜色温柔")
        }
    } else {
        when (hour) {
            in 5..11 -> listOf("Good morning", "Welcome back", "Hello")
            in 12..17 -> listOf("Good afternoon", "Welcome back", "Hello")
            in 18..22 -> listOf("Good evening", "Welcome back", "Hello")
            else -> listOf("Late night", "Welcome back", "Good night")
        }
    }
    return candidates[(abs(seed.toLong()) % candidates.size).toInt()]
}

@Composable
internal fun rememberHomeGreeting(): String {
    val seed by rememberSaveable { mutableIntStateOf(Random.nextInt(0, 10_000)) }
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val isChinese = Locale.getDefault().language.startsWith("zh", ignoreCase = true)
    return selectHomeGreeting(hourOfDay = hour, isChinese = isChinese, seed = seed)
}
