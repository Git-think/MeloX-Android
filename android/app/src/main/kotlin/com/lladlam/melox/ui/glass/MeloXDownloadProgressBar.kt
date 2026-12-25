package com.lladlam.melox.ui.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Thin Apple-style capsule progress bar used across download surfaces. */
@Composable
fun MeloXThinProgressBar(
    fraction: Float?,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    height: Dp = 3.dp,
    trackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = .14f),
    fillColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = if (paused) .42f else .92f),
) {
    val target = fraction?.coerceIn(0f, 1f) ?: 0f
    val animated by animateFloatAsState(target, tween(220), label = "melox-download-progress")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor),
    ) {
        if (fraction != null) {
            if (animated > .001f) {
                Box(
                    Modifier
                        .fillMaxWidth(animated)
                        .height(height)
                        .clip(CircleShape)
                        .background(fillColor),
                )
            }
        } else {
            val infinite = rememberInfiniteTransition(label = "melox-download-indeterminate")
            val indeterminate by infinite.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
                label = "melox-download-indeterminate-offset",
            )
            Canvas(Modifier.fillMaxWidth().height(height)) {
                val segment = size.width * .28f
                val x = (size.width + segment) * indeterminate - segment
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(x, 0f),
                    size = Size(segment, size.height),
                    cornerRadius = CornerRadius(size.height / 2f),
                )
            }
        }
    }
}
