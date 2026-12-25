package com.lladlam.melox.playback

import android.content.Context
import com.lladlam.melox.core.music.model.MusicSource
import com.lladlam.melox.core.music.model.SourceId
import com.lladlam.melox.core.music.provider.MeloXMusicProviders
import com.lladlam.melox.core.music.provider.MusicProviderRegistry

/** Process-local bridge used by Media3's synchronous resolver callback. */
object ProviderPlaybackRuntime {
    @Volatile private var currentRegistry: MusicProviderRegistry? = null
    @Volatile internal var appContext: Context? = null
        private set

    fun initialize(context: Context) {
        appContext = context.applicationContext
        LegacyPluginPlayback.initialize(context)
        if (currentRegistry != null) return
        synchronized(this) {
            if (currentRegistry == null) currentRegistry = MeloXMusicProviders.createPlayback(context.applicationContext)
        }
    }

    internal fun legacyPlugin(source: SourceId): SourceId? {
        val binding = LegacyPluginPlayback.forLegacy(source.builtIn) ?: return null
        if (!binding.enabled.value) return null
        if (binding.legacy == MusicSource.Qishui && appContext?.let {
                com.lladlam.melox.core.provider.qishui.QishuiSessionStore.read(it).isLoggedIn
            } != false) return null
        val plugin = currentRegistry?.let { it[binding.source] }
            as? com.lladlam.melox.core.plugin.PluginMusicProvider ?: return null
        return plugin.sourceId.takeIf { binding.approved(plugin.archiveDigest) }
    }

    fun registryOrNull(): MusicProviderRegistry? = currentRegistry

    fun authKey(source: MusicSource): String =
        currentRegistry?.playbackCacheKey(SourceId.fromBuiltIn(source)).orEmpty()
}
