package com.lladlam.melox.core.download

import android.content.Context
import android.util.AtomicFile
import com.lladlam.melox.core.lyrics.LyricsDocument
import com.lladlam.melox.core.music.model.MusicTrack
import com.lladlam.melox.core.provider.local.LocalLyricsCodec
import com.lladlam.melox.ui.player.MeloXProviderLyricsLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

internal object DownloadedLyrics {
    suspend fun save(context: Context, track: MusicTrack, target: File): Boolean = try {
        val document = MeloXProviderLyricsLoader.loadForDownload(context, track)
        if (document.lines.isEmpty()) false else withContext(Dispatchers.IO) {
            val bytes = LocalLyricsCodec.encodeLyrics(document).put("version", 1).toString().toByteArray()
            if (bytes.size > MAX_BYTES) return@withContext false
            val file = AtomicFile(target)
            val output = file.startWrite()
            try {
                output.write(bytes)
                file.finishWrite(output)
                true
            } catch (error: Throwable) {
                file.failWrite(output)
                throw error
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

    fun read(target: File): LyricsDocument? = runCatching {
        if (target.length() !in 1L..MAX_BYTES.toLong()) return null
        LocalLyricsCodec.decodeLyrics(JSONObject(target.readText())).takeIf { it.lines.isNotEmpty() }
    }.getOrNull()

    private const val MAX_BYTES = 8 * 1024 * 1024
}
