package com.lladlam.melox.ui.glass

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.lladlam.melox.ui.animation.MeloXMotion

/**
 * One row in a reusable liquid-glass selection menu.
 *
 * The host closes the menu before invoking the item callback, so the callback
 * can safely navigate, collapse the surrounding screen, or update selection
 * state without leaving a popup behind. Glasmio and the pre-Android-12
 * fallback share the same contract.
 */
data class MeloXGlassSelectionItem(
    val title: String,
    val checked: Boolean? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * Shared selection menu used by settings, the player title menu and the Sonify
 * sort menus.
 *
 * Android 12+ mounts Glasmio's anchored liquid-glass menu. Android 7-11 keeps
 * the original in-app popup implementation; no Glasmio class is composed or
 * executed on those devices.
 */
@Composable
fun MeloXGlassSelectionMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<MeloXGlassSelectionItem>,
    modifier: Modifier = Modifier,
    anchorEnabled: Boolean = true,
    legacyHideAnchor: Boolean = true,
    anchor: @Composable (onClick: () -> Unit) -> Unit,
) {
    val useGlasmio = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        LocalView.current.isHardwareAccelerated
    if (useGlasmio) {
        MeloXGlasmioSelectionMenu(
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            items = items,
            modifier = modifier,
            anchorEnabled = anchorEnabled,
            anchor = anchor,
        )
    } else {
        MeloXLegacySelectionMenu(
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            items = items,
            modifier = modifier,
            anchorEnabled = anchorEnabled,
            hideAnchor = legacyHideAnchor,
            anchor = anchor,
        )
    }
}

@Composable
private fun MeloXLegacySelectionMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<MeloXGlassSelectionItem>,
    modifier: Modifier,
    anchorEnabled: Boolean,
    hideAnchor: Boolean,
    anchor: @Composable (onClick: () -> Unit) -> Unit,
) {
    var anchorSize by remember { mutableStateOf(IntSize.Zero) }
    var popupAlive by remember { mutableStateOf(false) }
    var opensAbove by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val density = LocalDensity.current
    val targetHeightPx = with(density) { meloXSettingsMenuHeight(items.size).roundToPx() }
    val provider = remember(targetHeightPx) {
        MeloXPopupPositionProvider(targetHeightPx) { opensAbove = it }
    }
    val backdrop = meloXGlassBackdrop()

    LaunchedEffect(expanded) {
        if (expanded) {
            popupAlive = true
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = .82f,
                    stiffness = MeloXMotion.DropdownStiffness,
                    visibilityThreshold = .001f,
                ),
            )
        } else {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = .82f,
                    stiffness = MeloXMotion.DropdownStiffness,
                    visibilityThreshold = .001f,
                ),
            )
            popupAlive = false
        }
    }

    Box(
        modifier.onSizeChanged { anchorSize = it },
    ) {
        Box(
            Modifier.graphicsLayer {
                alpha = if (hideAnchor && expanded) 0f else 1f
            },
        ) {
            anchor {
                if (anchorEnabled) onExpandedChange(!expanded)
            }
        }

        if (popupAlive && anchorSize != IntSize.Zero) {
            Popup(
                popupPositionProvider = provider,
                onDismissRequest = { onExpandedChange(false) },
                properties = PopupProperties(
                    focusable = expanded,
                    dismissOnBackPress = expanded,
                    dismissOnClickOutside = expanded,
                ),
            ) {
                MeloXPopupGlassMenu(
                    backdrop = backdrop,
                    progress = progress.value,
                    velocity = progress.velocity,
                    interactive = expanded,
                    opensAbove = opensAbove,
                    collapsedSize = anchorSize,
                    itemCount = items.size,
                ) {
                    items.forEach { item ->
                        MeloXPopupMenuItem(
                            title = item.title,
                            checked = item.checked,
                            enabled = item.enabled && expanded,
                        ) {
                            onExpandedChange(false)
                            item.onClick()
                        }
                    }
                }
            }
        }
    }
}
