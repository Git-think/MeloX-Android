package com.lladlam.melox.ui.player

/** A nearby cue can shorten automatic scrolling, down to the configured minimum. */
internal fun lyricFollowDurationMs(fullDurationMs: Float, untilNextCueMs: Float?, minimumDurationMs: Float): Float {
    val minimum = minimumDurationMs.coerceIn(50f, fullDurationMs.coerceAtLeast(50f))
    return (untilNextCueMs ?: fullDurationMs).coerceIn(minimum, fullDurationMs.coerceAtLeast(minimum))
}

/** Cubic ease-out: starts moving quickly, then slows into the target. */
internal fun lyricScrollEasing(fraction: Float): Float {
    val remaining = 1f - fraction.coerceIn(0f, 1f)
    return 1f - remaining * remaining * remaining
}
