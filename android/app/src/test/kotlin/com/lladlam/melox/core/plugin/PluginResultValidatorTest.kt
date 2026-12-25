package com.lladlam.melox.core.plugin

import com.lladlam.melox.core.music.model.MeloXTrackJson
import com.lladlam.melox.core.music.model.SourceId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PluginResultValidatorTest {
    private val source = SourceId.parse("plugin:example.music")!!

    @Test fun standardSearchKeepsPluginIdentity() {
        val page = PluginResultValidator.search(source, """{"page":1,"pageSize":10,"hasMore":false,"items":[{"id":"x/1","title":"Song","artists":[{"name":"Artist"}],"durationMs":3000}]}""")
        assertEquals(source, page.tracks.single().id.sourceId)
        assertEquals("x/1", page.tracks.single().id.value)
        assertEquals(3000L, page.tracks.single().durationMs)
    }

    @Test fun platformSpecificOrUnsafeShapesAreNotGuessed() {
        assertThrows(Exception::class.java) {
            PluginResultValidator.search(source, """{"page":1,"pageSize":10,"hasMore":false,"items":[{"songname":"Song"}]}""")
        }
        assertThrows(IllegalArgumentException::class.java) { PluginResultValidator.validateUrlSyntax("file:///etc/passwd") }
        assertThrows(IllegalArgumentException::class.java) { PluginResultValidator.validateUrlSyntax("https://user:pass@example.com/") }
    }

    @Test fun albumTrackIdSurvivesTrackPersistenceWithoutNumericCoercion() {
        val input = """{"page":1,"pageSize":1,"hasMore":false,"items":[{"id":"hash","title":"Song","artists":[{"name":"Artist"}],"isrc":"USABC2401234","albumTrackId":"9007199254740993"}]}"""
        PluginWireContract.check("search", input)
        val track = PluginResultValidator.search(source, input).tracks.single()
        assertEquals("9007199254740993", track.albumTrackId)
        assertEquals("USABC2401234", track.isrc)
        assertEquals(track.isrc, MeloXTrackJson.decode(MeloXTrackJson.encode(track))?.isrc)
        assertEquals(track.albumTrackId, MeloXTrackJson.decode(MeloXTrackJson.encode(track))?.albumTrackId)
        assertThrows(IllegalArgumentException::class.java) {
            PluginWireContract.check("search", input.replace("\"9007199254740993\"", "42"))
        }
    }

}
