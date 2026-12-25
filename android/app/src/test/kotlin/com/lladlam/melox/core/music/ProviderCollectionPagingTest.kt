package com.lladlam.melox.core.music

import com.lladlam.melox.core.music.model.MusicPage
import com.lladlam.melox.core.music.model.MusicResourceId
import com.lladlam.melox.core.music.model.MusicSource
import com.lladlam.melox.core.music.model.MusicPlaylistSummary
import com.lladlam.melox.core.music.model.MusicPlaylistDetail
import com.lladlam.melox.core.music.model.MusicTrack
import com.lladlam.melox.core.music.model.ProviderTrackMetadata
import com.lladlam.melox.core.music.provider.PlaylistCapability
import com.lladlam.melox.core.music.provider.loadAllPlaylistTracks
import com.lladlam.melox.core.music.provider.loadAllMusicPages
import com.lladlam.melox.core.music.model.SourceId
import com.lladlam.melox.core.music.model.MusicAlbumSummary
import com.lladlam.melox.core.music.model.MusicAlbumDetail
import com.lladlam.melox.core.music.provider.AlbumCapability
import com.lladlam.melox.core.music.provider.loadAllAlbumTracks
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderCollectionPagingTest {
    @Test
    fun pluginPlaylistKeepsDistinctMembersOfTheSameTrackAcrossPages() = runBlocking {
        val source = requireNotNull(SourceId.parse("plugin:org.example.catalog"))
        val playlist = MusicPlaylistSummary(MusicResourceId(source, "list"), "Playlist")
        val track = MusicTrack(MusicResourceId(source, "same-track"), "Song", emptyList())
        val provider = object : PlaylistCapability {
            override suspend fun playlistDetail(playlist: MusicPlaylistSummary, page: Int, pageSize: Int): MusicPlaylistDetail {
                assertEquals(100, pageSize)
                return MusicPlaylistDetail(playlist, listOf(track, track), hasMore = page == 1,
                    memberIds = if (page == 1) listOf("first", "second") else listOf("second", "third"))
            }
        }
        val result = provider.loadAllPlaylistTracks(playlist)
        assertEquals(listOf(track, track, track), result.tracks)
        assertEquals(listOf("first", "second", "third"), result.memberIds)
    }

    @Test
    fun pluginAlbumKeepsFetchingShortPagesWithExplicitContinuation() = runBlocking {
        val source = requireNotNull(SourceId.parse("plugin:org.example.catalog"))
        val album = MusicAlbumSummary(MusicResourceId(source, "album"), "Album")
        val requests = mutableListOf<Pair<Int, Int>>()
        val provider = object : AlbumCapability {
            override suspend fun albumDetail(album: MusicAlbumSummary, page: Int, pageSize: Int): MusicAlbumDetail {
                requests += page to pageSize
                val track = MusicTrack(MusicResourceId(source, "track-$page"), "Song", emptyList())
                return MusicAlbumDetail(album, listOf(track), hasMore = page < 2)
            }
        }
        val result = provider.loadAllAlbumTracks(album)
        assertEquals(listOf(1 to 100, 2 to 100), requests)
        assertEquals(listOf("track-1", "track-2"), result.tracks.map { it.id.value })
    }

    @Test
    fun spotifyAlbumUsesConsistentWindowsAcrossTransports() = runBlocking {
        val album = MusicAlbumSummary(MusicResourceId(MusicSource.Spotify, "a".repeat(22)), "Album")
        val requests = mutableListOf<Pair<Int, Int>>()
        val provider = object : AlbumCapability {
            override suspend fun albumDetail(album: MusicAlbumSummary, page: Int, pageSize: Int): MusicAlbumDetail {
                requests += page to pageSize
                val offset = (page - 1) * pageSize
                val tracks = (offset until minOf(offset + pageSize, 51)).map { index ->
                    MusicTrack(MusicResourceId(MusicSource.Spotify, "track-$index"), "Song", emptyList())
                }
                return MusicAlbumDetail(album, tracks, totalTracks = 51)
            }
        }
        val result = provider.loadAllAlbumTracks(album)
        assertEquals(listOf(1 to 50, 2 to 50), requests)
        assertEquals((0..50).map { "track-$it" }, result.tracks.map { it.id.value })
    }

    @Test
    fun jellyfinAlbumContinuesAfterAFullServerPageWithoutATotal() = runBlocking {
        val album = MusicAlbumSummary(MusicResourceId(MusicSource.Jellyfin, "album"), "Album")
        val requests = mutableListOf<Pair<Int, Int>>()
        val provider = object : AlbumCapability {
            override suspend fun albumDetail(album: MusicAlbumSummary, page: Int, pageSize: Int): MusicAlbumDetail {
                requests += page to pageSize
                val count = if (page == 1) 100 else 1
                return MusicAlbumDetail(album, List(count) { index ->
                    MusicTrack(MusicResourceId(MusicSource.Jellyfin, "$page-$index"), "Song", emptyList())
                })
            }
        }
        assertEquals(101, provider.loadAllAlbumTracks(album).tracks.size)
        assertEquals(listOf(1 to 100, 2 to 100), requests)
    }

    @Test
    fun followsGrowingUnknownTotalAndPreservesDistinctPlaylistMemberships() = runBlocking {
        val playlist = MusicPlaylistSummary(MusicResourceId(MusicSource.YouTubeMusic, "playlist"), "playlist")
        val calls = mutableListOf<Int>()
        val provider = object : PlaylistCapability {
            override suspend fun playlistDetail(playlist: MusicPlaylistSummary, page: Int, pageSize: Int): MusicPlaylistDetail {
                calls += page
                val tracks = (1..2).map { index ->
                    MusicTrack(
                        id = MusicResourceId(MusicSource.YouTubeMusic, "same-video"),
                        title = "track", artists = emptyList(),
                        providerMetadata = ProviderTrackMetadata.YouTube("same-video", setVideoId = "member-$page-$index"),
                    )
                }
                return MusicPlaylistDetail(playlist, tracks, if (page < 4) page * 2L + 1 else 8L)
            }
        }
        val result = provider.loadAllPlaylistTracks(playlist, pageSize = 2)
        assertEquals(listOf(1, 2, 3, 4), calls)
        assertEquals(8, result.tracks.size)
        assertEquals(8L, result.total)
    }

    @Test
    fun followsExplicitContinuationEvenWhenPageIsShort() = runBlocking {
        val calls = mutableListOf<Int>()
        val result = loadAllMusicPages(key = { value: Int -> value }) { page ->
            calls += page
            MusicPage(listOf(page), page, 50, hasMore = page < 3)
        }
        assertEquals(listOf(1, 2, 3), calls)
        assertEquals(listOf(1, 2, 3), result)
    }

    @Test
    fun stopsWhenProviderRepeatsFirstPageDespiteClaimingMore() = runBlocking {
        val calls = mutableListOf<Int>()
        val result = loadAllMusicPages(key = { value: Int -> value }) { page ->
            calls += page
            MusicPage(listOf(1, 2), page, 2, hasMore = true)
        }
        assertEquals(listOf(1, 2), calls)
        assertEquals(listOf(1, 2), result)
    }

    @Test
    fun removesOverlapAndKeepsSourceQualifiedIds() = runBlocking {
        val qq = MusicResourceId(MusicSource.QQMusic, "123")
        val youtube = MusicResourceId(MusicSource.YouTubeMusic, "123")
        val result = loadAllMusicPages(key = { value: MusicResourceId -> value }) { page ->
            MusicPage(if (page == 1) listOf(qq) else listOf(qq, youtube), page, 2, hasMore = page == 1)
        }
        assertEquals(listOf(qq, youtube), result)
    }

    @Test
    fun filteredWritableListsCanContinuePastAnEmptyPage() = runBlocking {
        val calls = mutableListOf<Int>()
        val result = loadAllMusicPages(key = { value: Int -> value }, allowEmptyPages = true) { page ->
            calls += page
            MusicPage(if (page == 1) emptyList() else listOf(7), page, 50, hasMore = page == 1)
        }
        assertEquals(listOf(1, 2), calls)
        assertEquals(listOf(7), result)
    }

    @Test
    fun terminatesOnEmptyPageWithStaleTotal() = runBlocking {
        val calls = mutableListOf<Int>()
        val result = loadAllMusicPages(key = { value: Int -> value }) { page ->
            calls += page
            MusicPage(if (page == 1) listOf(1) else emptyList(), page, 1, total = 999)
        }
        assertEquals(listOf(1, 2), calls)
        assertEquals(listOf(1), result)
    }
}
