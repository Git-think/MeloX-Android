package com.lladlam.melox.core.provider.spotify

import com.lladlam.melox.core.music.model.MusicAlbumRef
import com.lladlam.melox.core.music.model.MusicArtistRef
import com.lladlam.melox.core.music.model.MusicResourceId
import com.lladlam.melox.core.music.model.MusicSource
import com.lladlam.melox.core.music.model.MusicTrack
import com.lladlam.melox.core.music.model.ProviderTrackMetadata
import com.lladlam.melox.core.music.model.TrackAvailability
import org.junit.Assert.assertEquals
import org.junit.Test

class LegacySpotifySearchTest {
    @Test fun mapsSpotifyLinksAndPreservesRecordingCodeAndRestriction() {
        val source = LegacySpotifySearch.binding.source
        val trackId = "a".repeat(22)
        val artistId = "b".repeat(22)
        val albumId = "c".repeat(22)
        val track = MusicTrack(
            id = MusicResourceId(source, trackId),
            title = "Song",
            artists = listOf(MusicArtistRef(MusicResourceId(source, artistId), "Artist")),
            album = MusicAlbumRef(MusicResourceId(source, albumId), "Album"),
            isrc = "USABC2401234",
            availability = TrackAvailability.RegionRestricted,
        )
        val mapped = LegacySpotifySearch.legacyTrack(track)
        assertEquals(MusicResourceId(MusicSource.Spotify, trackId), mapped.id)
        assertEquals(MusicResourceId(MusicSource.Spotify, artistId), mapped.artists.single().id)
        assertEquals(MusicResourceId(MusicSource.Spotify, albumId), mapped.album?.id)
        assertEquals(ProviderTrackMetadata.Spotify(trackId, track.isrc), mapped.providerMetadata)
        assertEquals(TrackAvailability.RegionRestricted, mapped.availability)
    }
}
