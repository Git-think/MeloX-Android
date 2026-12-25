package com.lladlam.melox.core.provider.netease

import com.lladlam.melox.core.music.model.MusicAlbumRef
import com.lladlam.melox.core.music.model.MusicArtistRef
import com.lladlam.melox.core.music.model.MusicResourceId
import com.lladlam.melox.core.music.model.MusicSource
import com.lladlam.melox.core.music.model.MusicTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class LegacyNeteaseSearchTest {
    private fun pluginId(value: String) = MusicResourceId(LegacyNeteaseSearch.binding.source, value)

    @Test fun preservesNumericIdsForLegacyQueueAndLibraryActions() {
        val track = MusicTrack(pluginId("123"), "Song", listOf(MusicArtistRef(pluginId("456"), "Artist")),
            MusicAlbumRef(pluginId("789"), "Album"), durationMs = 1_234)
        val song = LegacyNeteaseSearch.legacySong(track)
        assertEquals(123L, song.id)
        assertEquals(456L, song.artistId)
        assertEquals(789L, song.albumId)
        assertEquals(1_234L, song.durationMs)
        assertNull(song.providerTrack)
    }

    @Test fun rejectsOtherSourcesAndOutOfRangeIds() {
        val track = MusicTrack(pluginId("9223372036854775808"), "Song", emptyList())
        assertThrows(IllegalArgumentException::class.java) { LegacyNeteaseSearch.legacySong(track) }
        assertThrows(IllegalArgumentException::class.java) {
            LegacyNeteaseSearch.legacySong(track.copy(id = MusicResourceId(MusicSource.Netease, "123")))
        }
    }
}
