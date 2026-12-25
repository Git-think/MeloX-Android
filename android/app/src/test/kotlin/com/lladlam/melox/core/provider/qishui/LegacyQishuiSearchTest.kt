package com.lladlam.melox.core.provider.qishui

import com.lladlam.melox.core.music.model.*
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class LegacyQishuiSearchTest {
    private val pluginSource = LegacyQishuiSearch.binding.source
    private val track = MusicTrack(
        MusicResourceId(pluginSource, "7079108541549643812"), "歌曲",
        listOf(MusicArtistRef(MusicResourceId(pluginSource, "7079108541549643813"), "歌手")),
        MusicAlbumRef(MusicResourceId(pluginSource, "7079108541549643814"), "专辑"),
    )
    private val instance = Any()
    private var plugin: Any? = instance
    private var session = QishuiSession()
    private val pluginPages = mutableListOf<Int>()
    private var nativeCalls = 0
    private var pluginReply: (Int) -> MusicPage<MusicTrack> = { page -> MusicPage(listOf(track), page, 30, hasMore = true) }
    private var nativeReply: () -> Unit = {}

    private val router = LegacyQishuiSearch({ session }, { plugin }) { selected, query, page, size, current ->
        assertSame(instance, selected)
        assertEquals("汽水", query)
        assertEquals(30, size)
        assertTrue(current())
        pluginPages += page
        pluginReply(page)
    }

    private suspend fun search(page: Int, query: String = "汽水") = router.search(query, page, 30) { snapshot ->
        assertEquals(session, snapshot)
        nativeCalls++
        nativeReply()
        MusicPage(emptyList(), page, 30)
    }

    private fun restartRequired(block: suspend () -> Unit) {
        val failure = assertThrows(IOException::class.java) { runBlocking { block() } }
        assertTrue(failure.message.orEmpty().contains("从第一页重新搜索"))
    }

    @Test fun pluginPagesUseNormalizedQueryAndPreserveExactLegacyIds() = runBlocking {
        val first = search(1, " 汽水 ")
        val next = search(2)
        val restored = first.items.single()
        assertEquals(MusicResourceId(MusicSource.Qishui, track.id.value), restored.id)
        assertEquals(MusicResourceId(MusicSource.Qishui, track.artists.single().id!!.value), restored.artists.single().id)
        assertEquals(MusicResourceId(MusicSource.Qishui, track.album!!.id!!.value), restored.album!!.id)
        assertEquals(first.items, next.items)
        assertEquals(listOf(1, 2), pluginPages)
        assertEquals(0, nativeCalls)
    }

    @Test fun nativeFallbackStaysNativeAcrossPages() = runBlocking {
        pluginReply = { throw IOException("NETWORK_REQUEST_FAILED") }
        search(1)
        pluginReply = { error("Native continuation must avoid plugin cursor") }
        search(2)
        assertEquals(listOf(1), pluginPages)
        assertEquals(2, nativeCalls)
    }

    @Test fun disablingOrReplacingPluginRequiresRestart() = runBlocking {
        search(1)
        plugin = null
        restartRequired { search(2) }
        plugin = Any()
        restartRequired { search(2) }
        assertEquals(listOf(1), pluginPages)
        assertEquals(0, nativeCalls)
    }

    @Test fun accountChangesInvalidateNativeAndPluginPages() = runBlocking {
        search(1)
        session = QishuiSession(sessionId = "signed-in")
        restartRequired { search(2) }
        search(1)
        session = QishuiSession(sessionId = "other-account")
        restartRequired { search(2) }
        assertEquals(listOf(1), pluginPages)
        assertEquals(1, nativeCalls)
    }

    @Test fun discardsRepliesAfterAccountChangesDuringFetch() = runBlocking {
        pluginReply = { page ->
            session = QishuiSession(sessionId = "signed-in")
            MusicPage(listOf(track), page, 30)
        }
        restartRequired { search(1) }
        assertEquals(0, nativeCalls)
        nativeReply = { session = QishuiSession(sessionId = "other-account") }
        restartRequired { search(1) }
        assertEquals(1, nativeCalls)
    }

    @Test fun missingPluginCursorDoesNotFallBackMidSearch() = runBlocking {
        search(1)
        pluginReply = { error("NOT_FOUND") }
        restartRequired { search(2) }
        assertEquals(0, nativeCalls)
    }

    @Test fun longQueriesStayNative() = runBlocking {
        val long = "汽".repeat(1025)
        search(1, long)
        search(2, long)
        assertTrue(pluginPages.isEmpty())
        assertEquals(2, nativeCalls)
    }
}
