package com.lladlam.melox.ui.discovery

import org.junit.Assert.assertTrue
import org.junit.Test

class MeloXHomeGreetingTest {
    @Test
    fun selectsTimeAppropriateChineseGreetings() {
        val morning = selectHomeGreeting(hourOfDay = 7, isChinese = true, seed = 0)
        assertTrue(morning in setOf("早上好", "早安", "你好", "欢迎回来"))

        val noon = selectHomeGreeting(hourOfDay = 12, isChinese = true, seed = 0)
        assertTrue(noon in setOf("中午好", "午安", "欢迎回来", "你好"))

        val afternoon = selectHomeGreeting(hourOfDay = 15, isChinese = true, seed = 0)
        assertTrue(afternoon in setOf("下午好", "你好", "欢迎回来", "午后时光"))

        val evening = selectHomeGreeting(hourOfDay = 20, isChinese = true, seed = 0)
        assertTrue(evening in setOf("晚上好", "你好", "欢迎回来", "夜晚好时光"))

        val lateNight = selectHomeGreeting(hourOfDay = 2, isChinese = true, seed = 0)
        assertTrue(lateNight in setOf("夜深了", "晚安", "欢迎回来", "夜色温柔"))
    }

    @Test
    fun selectsEnglishGreetingsAndClampsOutOfRangeHours() {
        val am = selectHomeGreeting(hourOfDay = -5, isChinese = false, seed = 42)
        assertTrue(am in setOf("Late night", "Welcome back", "Good night"))

        val pm = selectHomeGreeting(hourOfDay = 16, isChinese = false, seed = Int.MIN_VALUE)
        assertTrue(pm in setOf("Good afternoon", "Welcome back", "Hello"))
    }
}
