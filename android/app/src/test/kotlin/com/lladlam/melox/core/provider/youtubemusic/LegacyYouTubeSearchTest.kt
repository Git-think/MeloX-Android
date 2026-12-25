package com.lladlam.melox.core.provider.youtubemusic

import com.lladlam.melox.core.music.model.*
import org.junit.Assert.*
import org.junit.Test

class LegacyYouTubeSearchTest {
    private val source = LegacyYouTubeSearch.binding.source
    private val track = MusicTrack(
        MusicResourceId(source, "aaaaaaaaaaa"), "Song",
        listOf(MusicArtistRef(MusicResourceId(source, "UCexample"), "Artist")),
        MusicAlbumRef(MusicResourceId(source, "MPREexample"), "Album"),
    )

    @Test fun keepsLegacyPlaybackAndCatalogLinks() {
        val mapped = LegacyYouTubeSearch.legacyTrack(track)
        assertEquals(MusicResourceId(MusicSource.YouTubeMusic, track.id.value), mapped.id)
        assertEquals(MusicResourceId(MusicSource.YouTubeMusic, "UCexample"), mapped.artists.single().id)
        assertEquals(MusicResourceId(MusicSource.YouTubeMusic, "MPREexample"), mapped.album?.id)
        assertEquals(ProviderTrackMetadata.YouTube(videoId = track.id.value), mapped.providerMetadata)
    }

    @Test fun rejectsForeignTracksAndInvalidVideoIds() {
        assertThrows(IllegalArgumentException::class.java) {
            LegacyYouTubeSearch.legacyTrack(track.copy(id = MusicResourceId(MusicSource.YouTubeMusic, track.id.value)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            LegacyYouTubeSearch.legacyTrack(track.copy(id = MusicResourceId(source, "short")))
        }
    }
}
