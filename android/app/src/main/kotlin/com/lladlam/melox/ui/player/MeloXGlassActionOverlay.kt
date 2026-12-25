package com.lladlam.melox.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.lladlam.melox.ui.glass.LocalMeloXBackdrop
import com.lladlam.melox.ui.glass.MeloXGlassMaterial
import com.lladlam.melox.ui.glass.MeloXGlassSheet
import com.lladlam.melox.ui.glass.MeloXGlassSpec
import com.lladlam.melox.ui.glass.meloXGlassSurface
import com.lladlam.melox.ui.settings.MeloXSettingsRuntime
import kotlin.math.roundToInt

/**
 * Shared anchor bounds of the currently tapped player ⋯ action button (in root coordinates),
 * updated only when the button is pressed so morph animations pay zero per-frame cost.
 */
internal val LocalMeloXSongActionsAnchor = staticCompositionLocalOf<MutableState<Rect?>?> { null }

internal data class AnchoredPopupPlacement(
    val offsetX: Int,
    val offsetY: Int,
    val originX: Float,
    val originY: Float,
    val opensBelow: Boolean,
    val maxHeightPx: Int,
)

/**
 * Places a compact contextual action box right next to [anchor] (below if room suffices,
 * otherwise above) while clamping safely inside [containerWidth] x [containerHeight].
 */
internal fun computeAnchoredPopupPlacement(
    anchor: Rect,
    popupWidthPx: Int,
    popupMaxHeightPx: Int,
    containerWidth: Int,
    containerHeight: Int,
    marginPx: Int,
    gapPx: Int,
): AnchoredPopupPlacement {
    val maxX = (containerWidth - popupWidthPx - marginPx).coerceAtLeast(marginPx)
    val desiredX = (anchor.right.roundToInt() - popupWidthPx).coerceIn(marginPx, maxX)
    val spaceBelow = (containerHeight - anchor.bottom.roundToInt() - marginPx - gapPx).coerceAtLeast(0)
    val spaceAbove = (anchor.top.roundToInt() - marginPx - gapPx).coerceAtLeast(0)
    val opensBelow = spaceBelow >= popupMaxHeightPx || spaceBelow >= spaceAbove
    val availableHeight = if (opensBelow) spaceBelow else spaceAbove
    val resolvedMaxHeight = popupMaxHeightPx.coerceAtMost(availableHeight.coerceAtLeast(1))
    val anchorCenterX = (anchor.left + anchor.right) / 2f
    val originX = ((anchorCenterX - desiredX) / popupWidthPx.coerceAtLeast(1).toFloat()).coerceIn(0.08f, 0.96f)
    val offsetY = if (opensBelow) {
        (anchor.bottom.roundToInt() + gapPx).coerceIn(
            marginPx,
            (containerHeight - resolvedMaxHeight - marginPx).coerceAtLeast(marginPx),
        )
    } else {
        (anchor.top.roundToInt() - gapPx - resolvedMaxHeight).coerceIn(
            marginPx,
            (containerHeight - resolvedMaxHeight - marginPx).coerceAtLeast(marginPx),
        )
    }
    return AnchoredPopupPlacement(
        offsetX = desiredX,
        offsetY = offsetY,
        originX = originX,
        originY = if (opensBelow) 0f else 1f,
        opensBelow = opensBelow,
        maxHeightPx = resolvedMaxHeight,
    )
}

@Composable
internal fun playerGlassDarkColorScheme() = darkColorScheme(
    primary = MaterialTheme.colorScheme.primary,
    onPrimary = Color.White,
    surface = Color.White.copy(alpha = 0.16f),
    onSurface = Color.White,
    onSurfaceVariant = Color.White.copy(alpha = 0.68f),
    background = Color.Transparent,
    onBackground = Color.White,
    surfaceContainerHigh = Color.White.copy(alpha = 0.11f),
    surfaceContainer = Color.White.copy(alpha = 0.08f),
    outline = Color.White.copy(alpha = 0.22f),
    error = Color(0xFFFF6B72),
)

/**
 * Song actions container:
 * - Inside Now Playing (`inPlayer == true`): renders in-place over `actionsBackdrop` as a
 *   translucent blurred liquid-glass overlay, anchored directly to the tapped ⋯ button when
 *   on the main menu, and smoothly expanding/centering when drilling into sub-pages.
 * - Outside Now Playing (`inPlayer == false`): uses [MeloXGlassSheet].
 */
@Composable
internal fun MeloXGlassSongActionsContainer(
    visible: Boolean,
    inPlayer: Boolean,
    compactAnchored: Boolean,
    onDismiss: () -> Unit,
    onAnimationActiveChanged: (Boolean) -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!inPlayer) {
        MeloXGlassSheet(
            visible = visible,
            onDismiss = onDismiss,
            content = content,
        )
        return
    }

    val anchorRect = LocalMeloXSongActionsAnchor.current?.value
    var alive by remember { mutableStateOf(visible) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            alive = true
            onAnimationActiveChanged(true)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = 460f,
                    visibilityThreshold = 0.001f,
                ),
            )
        } else if (alive) {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.92f,
                    stiffness = 520f,
                    visibilityThreshold = 0.001f,
                ),
            )
            alive = false
            onAnimationActiveChanged(false)
        }
    }

    if (!alive) return

    val darkColors = playerGlassDarkColorScheme()
    val glassShape = RoundedCornerShape(28.dp)
    val glassSpec = MeloXGlassSpec(
        blurRadius = if (MeloXSettingsRuntime.frostedGlassEnabled) 20.dp else 8.dp,
        lensRadius = 24.dp,
        refractionHeight = 16.dp,
        useLens = true,
    )

    var containerWindowOrigin by remember { mutableStateOf(Offset.Zero) }
    val innerGlassBackdrop = emptyBackdrop()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { containerWindowOrigin = it.localToWindow(Offset.Zero) },
    ) {
        val rootMaxHeight = maxHeight
        val density = LocalDensity.current
        val visualProgress = progress.value.coerceIn(0f, 1f)
        val scaleProgress = progress.value.coerceIn(0f, 1.04f)
        val localAnchor = anchorRect?.translate(-containerWindowOrigin.x, -containerWindowOrigin.y)
        val useAnchored = compactAnchored && localAnchor != null

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.22f * visualProgress))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        if (useAnchored && localAnchor != null) {
            val marginPx = with(density) { 16.dp.roundToPx() }
            val gapPx = with(density) { 10.dp.roundToPx() }
            val popupWidthDp = minOf(296.dp, maxWidth - 32.dp)
            val popupMaxHeightDp = minOf(430.dp, rootMaxHeight * 0.62f)
            val placement = computeAnchoredPopupPlacement(
                anchor = localAnchor,
                popupWidthPx = with(density) { popupWidthDp.roundToPx() },
                popupMaxHeightPx = with(density) { popupMaxHeightDp.roundToPx() },
                containerWidth = constraints.maxWidth,
                containerHeight = constraints.maxHeight,
                marginPx = marginPx,
                gapPx = gapPx,
            )
            val resolvedMaxHeightDp = with(density) { placement.maxHeightPx.toDp() }
            Box(
                modifier = Modifier
                    .offset { IntOffset(placement.offsetX, placement.offsetY) }
                    .width(popupWidthDp)
                    .height(resolvedMaxHeightDp),
                contentAlignment = if (placement.opensBelow) Alignment.TopCenter else Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = resolvedMaxHeightDp)
                        .graphicsLayer {
                            val s = lerp(0.80f, 1f, scaleProgress)
                            scaleX = s
                            scaleY = s
                            alpha = visualProgress
                            transformOrigin = TransformOrigin(placement.originX, placement.originY)
                        }
                        .clip(glassShape)
                        .meloXGlassSurface(
                            shape = glassShape,
                            material = MeloXGlassMaterial.Regular,
                            tint = Color.Black.copy(alpha = 0.12f),
                            surfaceColor = Color.Black.copy(alpha = 0.34f),
                            spec = glassSpec,
                        )
                        .border(0.75.dp, Color.White.copy(alpha = 0.18f), glassShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    MaterialTheme(
                        colorScheme = darkColors,
                        typography = MaterialTheme.typography,
                        shapes = MaterialTheme.shapes,
                    ) {
                        CompositionLocalProvider(
                            LocalContentColor provides Color.White,
                            LocalMeloXBackdrop provides innerGlassBackdrop,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                content = content,
                            )
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .heightIn(max = rootMaxHeight * 0.80f)
                        .graphicsLayer {
                            val s = lerp(0.92f, 1f, scaleProgress)
                            scaleX = s
                            scaleY = s
                            alpha = visualProgress
                        }
                        .clip(glassShape)
                        .meloXGlassSurface(
                            shape = glassShape,
                            material = MeloXGlassMaterial.Regular,
                            tint = Color.Black.copy(alpha = 0.12f),
                            surfaceColor = Color.Black.copy(alpha = 0.36f),
                            spec = glassSpec,
                        )
                        .border(0.75.dp, Color.White.copy(alpha = 0.18f), glassShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    MaterialTheme(
                        colorScheme = darkColors,
                        typography = MaterialTheme.typography,
                        shapes = MaterialTheme.shapes,
                    ) {
                        CompositionLocalProvider(
                            LocalContentColor provides Color.White,
                            LocalMeloXBackdrop provides innerGlassBackdrop,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                content = content,
                            )
                        }
                    }
                }
            }
        }
    }
}
