package com.lladlam.melox.ui.player

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.bitmapConfig
import coil3.toBitmap
import com.lladlam.melox.ui.settings.MeloXSettingsRuntime
import com.lladlam.melox.ui.sonify.sampleAlbumCoverColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 「已唱歌词」的取色（对应 Sonify 的 `LyricSungCoverMix = 0.3f`）。
 *
 * 已唱的字不是纯白，而是 **白色与封面主色按 30% 混合**：封面是蓝的歌词就偏蓝，
 * 是紫的就偏紫 —— 每首歌颜色不同，这就是「五彩」的来源。取色失败或开关关闭时
 * 退回纯白，观感与旧版完全一致。
 */
private const val SungCoverMix = 0.3f

/** 最多缓存 12 张封面的取色结果；LRU 语义，避免长播放列表无限增长。 */
private val sungTintCache = object : LinkedHashMap<String, Color>(8, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Color>?): Boolean =
        size > 12
}

@Composable
internal fun rememberLyricSungColor(coverUrl: String?): Color {
    if (!MeloXSettingsRuntime.lyricSungCoverTint) return Color.White
    val url = coverUrl?.takeIf(String::isNotBlank) ?: return Color.White
    val context = LocalContext.current
    var tint by remember(url) { mutableStateOf(sungTintCache[url]) }
    LaunchedEffect(url) {
        if (tint != null) return@LaunchedEffect
        val bitmap = runCatching {
            context.imageLoader.execute(
                ImageRequest.Builder(context)
                    .data(url)
                    .bitmapConfig(Bitmap.Config.ARGB_8888)
                    .size(128)
                    .build(),
            ).image?.toBitmap()
        }.getOrNull() ?: return@LaunchedEffect
        val rgb = withContext(Dispatchers.Default) { sampleAlbumCoverColor(bitmap) }
            ?: return@LaunchedEffect
        val mixed = lerp(Color.White, Color(rgb), SungCoverMix)
        sungTintCache[url] = mixed
        tint = mixed
    }
    return tint ?: Color.White
}
