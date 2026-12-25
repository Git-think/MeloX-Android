package com.lladlam.melox.core.provider.kugou

import com.lladlam.melox.core.music.model.MusicAlbumRef
import com.lladlam.melox.core.music.model.MusicPage
import com.lladlam.melox.core.music.model.MusicResourceId
import kotlinx.coroutines.runBlocking
import com.lladlam.melox.core.music.model.MusicTrack
import com.lladlam.melox.core.music.model.ProviderTrackMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class LegacyKugouSearchTest {
    @Test fun eachEditionKeepsTheExactLegacyFileAndAlbumTrackIds() {
        val hash = "A".repeat(32)
        for (route in listOf(LegacyKugouSearch.standard, LegacyKugouSearch.lite)) {
            val track = MusicTrack(
                MusicResourceId(route.source, hash), "Song", emptyList(),
                album = MusicAlbumRef(MusicResourceId(route.source, "42"), "Album"),
                albumTrackId = "9007199254740993",
            )
            val legacy = LegacyKugouSearch.legacyTrack(route, track)
            assertEquals(MusicResourceId(route.legacy, hash), legacy.id)
            assertEquals(MusicResourceId(route.legacy, "42"), legacy.album?.id)
            assertEquals(ProviderTrackMetadata.Kugou(hash, 9007199254740993L, "42"), legacy.providerMetadata)
            assertThrows(IllegalArgumentException::class.java) {
                LegacyKugouSearch.legacyTrack(route, track.copy(albumTrackId = null))
            }
        }
    }

    @Test fun legacySearchRequiresReleasesThatPreserveGroupedVersions() {
        assertFalse(LegacyKugouSearch.standard.isTrusted(LegacyKugouSearch.STANDARD_DIGEST))
        assertFalse(LegacyKugouSearch.lite.isTrusted(LegacyKugouSearch.LITE_DIGEST))
        assertTrue(LegacyKugouSearch.standard.isTrusted(LegacyKugouSearch.STANDARD_GROUPED_DIGEST))
        assertTrue(LegacyKugouSearch.lite.isTrusted(LegacyKugouSearch.LITE_GROUPED_DIGEST))
        assertFalse(LegacyKugouSearch.lite.isTrusted(LegacyKugouSearch.STANDARD_GROUPED_DIGEST))
    }

    @Test fun liteSearchPreservesTheSecondLegacyPageOffset() = runBlocking {
        val calls = mutableListOf<Pair<Int, Int>>()
        val result = requireNotNull(LegacyKugouSearch.loadLitePage(2, 50) { page, size ->
            calls += page to size
            val track = MusicTrack(MusicResourceId(LegacyKugouSearch.lite.source, "$page"), "Song", emptyList())
            MusicPage(listOf(track), page, size, 78, hasMore = page < 8)
        })
        assertEquals(listOf(6 to 10, 7 to 10, 8 to 10), calls)
        assertEquals(listOf("6", "7", "8"), result.items.map { it.id.value })
        assertEquals(50, result.pageSize)
        assertFalse(result.hasMore)
    }

}
