package com.lladlam.melox.ui.account

import com.lladlam.melox.core.model.SearchSong
import com.lladlam.melox.core.network.MeloXUserPlayRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeloXAccountListeningSummaryTest {
    private fun song(
        id: Long,
        name: String,
        artists: String,
        album: String,
        albumId: Long? = null,
        artistId: Long? = null,
    ) = SearchSong(
        id = id,
        name = name,
        artists = artists,
        album = album,
        albumId = albumId,
        artistId = artistId,
        artworkUrl = "https://example.com/$id.jpg",
        durationMs = 200_000L,
    )

    @Test
    fun emptyRecordsProduceEmptyOverview() {
        val overview = buildAccountListeningOverview(emptyList())
        assertTrue(overview.isEmpty)
        assertEquals(0, overview.totalTracks)
        assertEquals(0, overview.totalPlays)
    }

    @Test
    fun aggregatesArtistsAlbumsAndTopTracksByPlayCount() {
        val records = listOf(
            MeloXUserPlayRecord(song(1L, "Track A", "Jay / Mayday", "Fantasy", albumId = 10L, artistId = 100L), score = 100, playCount = 25),
            MeloXUserPlayRecord(song(2L, "Track B", "Jay", "Fantasy", albumId = 10L, artistId = 100L), score = 90, playCount = 15),
            MeloXUserPlayRecord(song(3L, "Track C", "Eason", "U87", albumId = 20L, artistId = 200L), score = 80, playCount = 30),
        )
        val overview = buildAccountListeningOverview(records)

        assertEquals(3, overview.totalTracks)
        assertEquals(70, overview.totalPlays)

        assertEquals(listOf(3L, 1L, 2L), overview.topTracks.map { it.song.id })

        assertEquals("Jay", overview.topArtists.first().name)
        assertEquals(40, overview.topArtists.first().playCount)
        assertEquals(2, overview.topArtists.first().trackCount)
        assertEquals("Eason", overview.topArtists[1].name)

        assertEquals("Fantasy", overview.topAlbums.first().name)
        assertEquals(40, overview.topAlbums.first().playCount)
        assertEquals(2, overview.topAlbums.first().trackCount)
        assertEquals("U87", overview.topAlbums[1].name)
    }
}
