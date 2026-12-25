package com.lladlam.melox.ui.player

import com.lladlam.melox.core.lyrics.LyricLine
import com.lladlam.melox.core.lyrics.LyricSource
import com.lladlam.melox.core.lyrics.LyricsDocument
import com.lladlam.melox.core.lyrics.MeloXLyricPreference
import com.lladlam.melox.core.lyrics.TtmlLyricsParser
import com.lladlam.melox.core.music.model.MusicResourceId
import com.lladlam.melox.core.music.model.MusicSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.Locale

class MeloXLyricLanguageRoutingTest {
    @Test
    fun changingTranslationLanguageCannotHitThePreviousLanguagesCache() {
        fun key(language: String) = lyricCacheKey(
            MusicResourceId(MusicSource.Netease, "123"), "Song", "Artist", 1000, true,
            preference = MeloXLyricPreference.fromSetting(language, Locale.ENGLISH),
        )
        assertNotEquals(key("en"), key("tr"))
        assertNotEquals(key("zh-Hans"), key("zh-Hant"))
        assertEquals(key("en"), key("en-US"))
    }

    @Test
    fun aChineseOnlyProviderDoesNotMasqueradeAsAnEnglishTranslation() {
        val line = LyricLine(0, text = "Original", translation = "中文翻译", romanization = "romanization")
        val result = applyLyricTranslationPreference(
            LyricsDocument(listOf(line), source = LyricSource.Netease),
            MeloXLyricPreference.fromSetting("en"),
        )
        assertEquals("Original", result.lines.single().text)
        assertEquals(null, result.lines.single().translation)
        assertEquals("romanization", result.lines.single().romanization)
    }

    @Test
    fun aSameLanguageTranslationIsDroppedInsteadOfDuplicatingTheLyric() {
        val document = LyricsDocument(listOf(LyricLine(0, text = "Original", translation = "Hello")), source = LyricSource.AmlL)
        val result = applyLyricTranslationPreference(document, MeloXLyricPreference.fromSetting("en"))
        // 2026-11-15: when the main lyric already is in the listener's language,
        // a translation would only repeat it, so it is not shown at all.
        assertEquals("Original", result.lines.single().text)
        assertEquals(null, result.lines.single().translation)
    }

    @Test
    fun amllInlineChineseTranslationsSurviveMixedLyricsAndSeparateVocals() {
        val preference = MeloXLyricPreference.fromSetting("zh-Hans")
        val parsed = TtmlLyricsParser.parse(
            """
            <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
              <body><div>
                <p begin="00:01.634" end="00:04.791">
                  <span begin="00:01.634" end="00:03.000">你的世界才不是</span><span begin="00:03.000" end="00:04.791">MONO</span>
                  <span ttm:role="x-translation" xml:lang="zh-CN">你的世界才不是单色的</span>
                </p>
                <p begin="00:11.346" end="00:13.043">
                  <span begin="00:11.346" end="00:13.043">If you don't wanna fall asleep</span>
                  <span ttm:role="x-translation" xml:lang="zh-CN">如果你不想入睡</span>
                </p>
                <p begin="00:14.000" end="00:17.000">
                  <span begin="00:14.000" end="00:16.000">中文原词</span>
                  <span ttm:role="x-translation" xml:lang="zh-CN">中文原词</span>
                  <span ttm:role="x-bg"><span begin="00:15.000" end="00:17.000">Welcome</span><span ttm:role="x-translation" xml:lang="zh-CN">欢迎</span></span>
                </p>
              </div></body>
            </tt>
            """.trimIndent(),
            preference,
        )
        val display = applyLyricTranslationPreference(parsed, preference)
        assertEquals(listOf("你的世界才不是单色的", "如果你不想入睡", null), display.lines.map { it.translation })
        assertEquals("欢迎", display.lines.last().accompaniment.single().translation)
        assertEquals(parsed.lines.map { it.syllables }, display.lines.map { it.syllables })
    }

}
