package com.lladlam.melox.core.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcLyricsParserTest {
    @Test
    fun providerLrcFallbackDoesNotBecomeSyntheticWordTiming() {
        val document = LrcLyricsParser.parse(
            lrc = "[00:01.00]第一句歌词\n[00:04.00]第二句歌词",
        )

        assertFalse(document.pseudoTimingAllowed)
        assertTrue(document.lines.isNotEmpty())
        assertTrue(document.withPseudoTiming().lines.all { it.syllables.isEmpty() })
    }

    @Test
    fun nativeNeteaseLineLyricsKeepExistingPseudoTimingBehavior() {
        val document = NeteaseLyricParser.parse(
            yrc = "",
            lrc = "[00:01.00]第一句歌词\n[00:04.00]第二句歌词",
        )

        assertTrue(document.pseudoTimingAllowed)
        assertTrue(document.withPseudoTiming().lines.first().syllables.isNotEmpty())
    }

    @Test
    fun romanizationUsesMonotonicPairingAndCorrectsGlobalOffset() {
        val document = NeteaseLyricParser.parse(
            yrc = "",
            lrc = "[00:01.00]第一句\n[00:04.00]第二句\n[00:07.00]第三句",
            romanizedLrc = "[00:02.00]di yi ju\n[00:05.00]di er ju\n[00:08.00]di san ju",
        )

        assertTrue(document.lines.map { it.romanization } == listOf("di yi ju", "di er ju", "di san ju"))
    }

    @Test
    fun untranslatedHeaderLinesDoNotShiftFollowingTranslations() {
        // NetEase returns the translator's blank placeholders for the credit
        // header ("作词"/"作曲"), but parseLrc drops blank lines. Those two
        // unmatched primary lines must not push the whole translation track one
        // or more positions ahead.
        val document = NeteaseLyricParser.parse(
            yrc = "",
            lrc = "[00:00.000]作词 : Freddie Mercury\n" +
                "[00:01.078]作曲 : Freddie Mercury\n" +
                "[00:02.842]she keeps her moet et chandon\n" +
                "[00:05.786]in her pretty cabinet",
            translatedLrc = "[00:00.000]\n" +
                "[00:01.078]\n" +
                "[00:02.842]在她的漂亮橱柜里\n" +
                "[00:05.786]摆放着酩悦香槟",
        )

        assertEquals(
            listOf(null, null, "在她的漂亮橱柜里", "摆放着酩悦香槟"),
            document.lines.map { it.translation },
        )
    }

    @Test
    fun lrcFormattedWordTimelineAnnotationsUseYrcTiming() {
        val document = NeteaseLyricParser.parse(
            yrc = "[11850,3240](11850,3240,0)君を見てると\n[35090,2770](35090,2770,0)二人の距離",
            lrc = "[00:05.44]君を見てると\n[00:33.38]二人の距離",
            translatedYrc = "[00:11.850]每当看到你\n[00:35.090]两个人的距离",
            translatedLrc = "[00:05.44]每当看到你\n[00:33.38]两个人的距离",
            romanizedYrc = "[00:11.850]kimi o miteru to",
        )
        val filtered = LyricTranslationPolicy.filterTranslations(document, MeloXLyricPreference.fromSetting("zh-Hans"))

        assertEquals(listOf("每当看到你", "两个人的距离"), filtered.lines.map { it.translation })
        assertEquals(listOf(11_850L, 35_090L), filtered.lines.map { it.timeMs })
        assertEquals("kimi o miteru to", filtered.lines.first().romanization)
        assertTrue(filtered.lines.all { it.syllables.isNotEmpty() })
    }

    @Test
    fun exactTranslationsDoNotShiftOntoNearbyCreditsOrPreviousLyrics() {
        val doc = NeteaseLyricParser.parse(
            yrc = "",
            lrc = "[00:06.00]（CV:出演者）】\n[00:07.41]Chatting Now\n[00:07.86]ガチでカシマシ",
            translatedLrc = "[00:06.00]\n[00:07.41]现在谈谈\n[00:07.86]总是吵闹的",
        )
        assertEquals(listOf(null, "现在谈谈", "总是吵闹的"), doc.lines.map { it.translation })
    }

    @Test
    fun ordinaryTranslationFillsMissingWordTimelineLineOnly() {
        val starts = listOf(10_000, 20_000, 25_000, 31_070, 38_660)
        val originals = listOf("First", "Second", "Third", "At times", "Last")
        val doc = NeteaseLyricParser.parse(
            yrc = starts.zip(originals).joinToString("\n") { (ms, text) -> "[$ms,1000]($ms,1000,0)$text" },
            lrc = "[00:10.00]First\n[00:20.00]Second\n[00:25.00]Third\n[00:30.888]At time\n[00:38.264]Last",
            translatedYrc = "[00:10.00]第一句\n[00:20.00]第二句\n[00:25.00]第三句\n[00:38.660]末句",
            translatedLrc = "[00:30.888]有时候\n[00:38.264]不要覆盖",
        )
        assertEquals(listOf("第一句", "第二句", "第三句", "有时候", "末句"), doc.lines.map { it.translation })
        assertEquals(starts.map(Int::toLong), doc.lines.map { it.timeMs })
    }

}
