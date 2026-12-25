package com.lladlam.melox.ui.sonify.library

import com.lladlam.melox.core.model.SearchSong
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 回归测试：Sonify「我喜欢的音乐」默认按歌名排序，看起来和网易云原歌单顺序不一致。
 * 默认必须保留调用方给的顺序（网易云收藏顺序，最近喜欢的在最前）。
 */
class SonifyNormalMusicOrderTest {
    private fun song(id: Long, name: String, artist: String, duration: Long = 0L) =
        SearchSong(id = id, name = name, artists = artist, album = "", artworkUrl = null, durationMs = duration)

    private val liked = listOf(
        song(1, "Zebra", "Bob", 300),
        song(2, "Apple", "Carol", 100),
        song(3, "Mango", "Alice", 200),
    )

    private fun ids(sort: SonifyLibrarySort?, ordinal: Int = sort!!.ordinal, descending: Boolean = false) =
        sonifyNormalMusicOrder(liked, ordinal, descending, isSearching = false).sortedItems.map { it.id }

    @Test
    fun defaultKeepsOriginalOrder() {
        assertEquals(listOf(1L, 2L, 3L), ids(SonifyLibrarySort.Default))
        assertEquals(listOf(3L, 2L, 1L), ids(SonifyLibrarySort.Default, descending = true))
    }

    @Test
    fun menuOrdinalsMatchSongSort() {
        assertEquals(SonifyLibrarySort.Default.ordinal, SonifySongSort.Default.ordinal)
        assertEquals(SonifyLibrarySort.Name.ordinal, SonifySongSort.Name.ordinal)
    }

    @Test
    fun nameSortStillWorks() {
        assertEquals(listOf(2L, 3L, 1L), ids(SonifyLibrarySort.Name))
    }

    @Test
    fun artistAndDurationSorts() {
        assertEquals(listOf(3L, 1L, 2L), ids(null, SonifySongSort.Artist.ordinal))
        assertEquals(listOf(2L, 3L, 1L), ids(null, SonifySongSort.Duration.ordinal))
    }
}
