/*
 * Sonify library sort menu (GPL-3.0), adapted for MeloX.
 *
 * Upstream: yos/music/player/ui/pages/library/LibrarySortMenu.kt (master @
 * 209e1aa). Sonify uses its liquid-glass dropdown; MeloX routes the same item
 * labels, ordering, and default/name/song-count + ascending/descending
 * semantics through the shared MeloXGlassSelectionMenu (Glasmio on Android
 * 12+, the existing in-app popup on Android 7-11).
 */
package com.lladlam.melox.ui.sonify.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lladlam.melox.ui.glass.MeloXGlassSelectionItem
import com.lladlam.melox.ui.glass.MeloXGlassSelectionMenu
import com.lladlam.melox.ui.glass.MeloXSymbol
import com.lladlam.melox.ui.glass.MeloXSymbolIcon
import com.lladlam.melox.ui.sonify.AlphabetIndex
import com.lladlam.melox.ui.sonify.IndexedListResult
import com.lladlam.melox.ui.sonify.withNight

internal enum class SonifyLibrarySort {
    Default,
    Name,
    SongCount,
}

internal data class SonifyMenuAction(
    val text: String,
    val onClick: () -> Unit,
)

/**
 * Library list top-right sort menu. Keeps Sonify's "⋯" trigger in the title
 * bar and the same sort dimensions.
 */
@Composable
internal fun SonifyLibrarySortMenuButton(
    selectedSort: () -> Int,
    onSelectSort: (Int) -> Unit,
    descending: () -> Boolean,
    onSelectDescending: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    supportsSongCount: Boolean = true,
    leadingAction: SonifyMenuAction? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    MeloXGlassSelectionMenu(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier.padding(end = 10.dp),
        items = buildList {
            leadingAction?.let {
                add(MeloXGlassSelectionItem(it.text, onClick = it.onClick))
            }
            add(MeloXGlassSelectionItem("默认排序", checked = selectedSort() == SonifyLibrarySort.Default.ordinal) {
                onSelectSort(SonifyLibrarySort.Default.ordinal)
            })
            add(MeloXGlassSelectionItem("按名称排序", checked = selectedSort() == SonifyLibrarySort.Name.ordinal) {
                onSelectSort(SonifyLibrarySort.Name.ordinal)
            })
            if (supportsSongCount) {
                add(MeloXGlassSelectionItem("按歌曲数量排序", checked = selectedSort() == SonifyLibrarySort.SongCount.ordinal) {
                    onSelectSort(SonifyLibrarySort.SongCount.ordinal)
                })
            }
            add(MeloXGlassSelectionItem("升序", checked = !descending()) { onSelectDescending(false) })
            add(MeloXGlassSelectionItem("降序", checked = descending()) { onSelectDescending(true) })
        },
    ) { openMenu ->
        Box(
            Modifier
                .size(38.dp)
                .background(
                    (Color.White withNight Color(0xFF1C1C1E)).copy(alpha = 0.28f),
                    CircleShape,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = openMenu,
                ),
            contentAlignment = Alignment.Center,
        ) {
            MeloXSymbolIcon(
                symbol = MeloXSymbol.Ellipsis,
                modifier = Modifier.size(22.dp),
                color = LocalContentColor.current,
            )
        }
    }
}

@Composable
internal fun SonifyDetailSortMenuButton(
    sortOptions: List<Pair<Int, String>>,
    selectedSort: Int,
    onSelectSort: (Int) -> Unit,
    descending: Boolean,
    onSelectDescending: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    leadingActionText: String? = null,
    onLeadingAction: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    MeloXGlassSelectionMenu(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier.padding(end = 10.dp),
        items = buildList {
            if (leadingActionText != null && onLeadingAction != null) {
                add(MeloXGlassSelectionItem(leadingActionText, onClick = onLeadingAction))
            }
            sortOptions.forEach { (ordinal, label) ->
                add(MeloXGlassSelectionItem(label, checked = selectedSort == ordinal) {
                    onSelectSort(ordinal)
                })
            }
            add(MeloXGlassSelectionItem("升序", checked = !descending) { onSelectDescending(false) })
            add(MeloXGlassSelectionItem("降序", checked = descending) { onSelectDescending(true) })
        },
    ) { openMenu ->
        Box(
            Modifier
                .size(38.dp)
                .background(
                    (Color.White withNight Color(0xFF1C1C1E)).copy(alpha = 0.28f),
                    CircleShape,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = openMenu,
                ),
            contentAlignment = Alignment.Center,
        ) {
            MeloXSymbolIcon(
                symbol = MeloXSymbol.Ellipsis,
                modifier = Modifier.size(22.dp),
                color = LocalContentColor.current,
            )
        }
    }
}

/** Name sort + alphabet groups, mirroring upstream's helper. */
internal fun <T> sonifyAlphabetIndex(
    items: List<T>,
    descending: Boolean,
    isSearching: Boolean,
    keySelector: (T) -> String,
): IndexedListResult<T> {
    if (items.isEmpty()) return IndexedListResult(emptyList(), emptyList(), emptyList())
    val result = AlphabetIndex.build(items = items, descending = descending, nameSelector = keySelector)
    return if (isSearching || result.labels.size < 2) {
        IndexedListResult(result.sortedItems, emptyList(), emptyList())
    } else {
        result
    }
}

internal fun <T> sonifySortAndIndex(
    items: List<T>,
    sortOrdinal: Int,
    descending: Boolean,
    isSearching: Boolean,
    nameSelector: (T) -> String,
    songCountSelector: ((T) -> Int)? = null,
): IndexedListResult<T> {
    if (items.isEmpty()) return IndexedListResult(emptyList(), emptyList(), emptyList())
    return when (sortOrdinal) {
        SonifyLibrarySort.Name.ordinal -> sonifyAlphabetIndex(
            items = items,
            descending = descending,
            isSearching = isSearching,
            keySelector = nameSelector,
        )

        SonifyLibrarySort.SongCount.ordinal -> {
            val comparator = compareBy<T> { songCountSelector?.invoke(it) ?: 0 }
                .thenBy { AlphabetIndex.sortKeyOf(nameSelector(it)) }
            val sorted = if (descending) items.sortedWith(comparator.reversed()) else items.sortedWith(comparator)
            IndexedListResult(sorted, emptyList(), emptyList())
        }

        else -> {
            val sorted = if (descending) items.asReversed() else items
            IndexedListResult(sorted, emptyList(), emptyList())
        }
    }
}
