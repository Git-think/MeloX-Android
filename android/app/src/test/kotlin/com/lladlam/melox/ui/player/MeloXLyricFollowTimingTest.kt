package com.lladlam.melox.ui.player

import com.lladlam.melox.core.lyrics.LyricLine
import com.lladlam.melox.core.lyrics.LyricTimelineProcessor
import com.lladlam.melox.core.lyrics.LyricsDocument
import org.junit.Assert.assertEquals
import org.junit.Test

class MeloXLyricFollowTimingTest {
    @Test
    fun overlappingCueDoesNotCutOffTheScrollToTheStillActiveLine() {
        val document = LyricsDocument(listOf(
            LyricLine(1_000L, 2_000L, "A"),
            LyricLine(2_000L, 2_000L, "B"),
            LyricLine(3_010L, 2_000L, "C"),
        ))
        fun focusAt(positionMs: Long) = LyricTimelineProcessor.activeTimedLineIndexes(document, positionMs).minOrNull()

        assertEquals(0, focusAt(2_999L))
        assertEquals(1, focusAt(3_000L))
        assertEquals(260f, lyricFollowDurationMs(740f, 10f, 260f), 0f)
        assertEquals(1, focusAt(3_010L))
        assertEquals(2, focusAt(4_000L))
    }

    @Test
    fun automaticScrollingKeepsItsMinimumEvenWhenNextCueAlreadyStarted() {
        assertEquals(260f, lyricFollowDurationMs(740f, 0f, 260f), 0f)
        assertEquals(420f, lyricFollowDurationMs(740f, 420f, 260f), 0f)
        assertEquals(740f, lyricFollowDurationMs(740f, null, 260f), 0f)
        assertEquals(200f, lyricFollowDurationMs(200f, 10f, 500f), 0f)
    }
}
