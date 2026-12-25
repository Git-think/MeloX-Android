package com.lladlam.melox.core.provider.qishui

import com.lladlam.melox.core.music.model.MusicPlaylistDetail
import com.lladlam.melox.core.music.model.MusicPlaylistSummary
import com.lladlam.melox.core.music.model.MusicResourceId
import com.lladlam.melox.core.music.model.MusicSource
import com.lladlam.melox.core.music.model.MusicTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LegacyQishuiPlaylistTest {
    private val pluginSource = LegacyQishuiPlaylist.binding.source
    private val old = MusicPlaylistSummary(
        MusicResourceId(MusicSource.Qishui, "7079108541549643812"),
        "歌单",
        artworkUrl = "https://example.com/cover.jpg",
        trackCount = 50,
    )

    @Test fun mapsPlaylistAndTrackIdentityAndPreservesContinuationAndMetadata() {
        val summary = MusicPlaylistSummary(MusicResourceId(pluginSource, old.id.value), "歌单")
        val track = MusicTrack(MusicResourceId(pluginSource, "7079108541549643813"), "歌曲", emptyList())
        val restored = LegacyQishuiPlaylist.legacyDetail(old, MusicPlaylistDetail(summary, listOf(track), hasMore = true))
        assertEquals(old.id, restored.summary.id)
        assertEquals(old.artworkUrl, restored.summary.artworkUrl)
        assertEquals(old.trackCount, restored.summary.trackCount)
        assertEquals(true, restored.hasMore)
        assertEquals(MusicResourceId(MusicSource.Qishui, track.id.value), restored.tracks.single().id)
    }

    @Test fun rejectsMismatchedPlaylistIdentity() {
        val different = old.copy(id = MusicResourceId(pluginSource, "5"))
        assertThrows(IllegalArgumentException::class.java) {
            LegacyQishuiPlaylist.legacyDetail(old, MusicPlaylistDetail(different, emptyList()))
        }
    }
}
