package com.lladlam.melox.core.download

internal fun computeDownloadFraction(receivedByteCount: Long, expectedByteCount: Long?): Float? {
    val expected = expectedByteCount?.takeIf { it > 0L } ?: return null
    return (receivedByteCount.toDouble() / expected.toDouble()).coerceIn(0.0, 1.0).toFloat()
}

internal fun formatDownloadByteCount(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe >= 1_048_576L -> "%.1f MB".format(safe / 1_048_576f)
        safe >= 1_024L -> "%.0f KB".format(safe / 1_024f)
        else -> "$safe B"
    }
}

internal fun formatDownloadBytesPerSecond(bytesPerSecond: Long): String {
    val safe = bytesPerSecond.coerceAtLeast(0L)
    return when {
        safe >= 1_048_576L -> "%.1f MB/s".format(safe / 1_048_576f)
        safe >= 1_024L -> "%.0f KB/s".format(safe / 1_024f)
        safe > 0L -> "$safe B/s"
        else -> "0 KB/s"
    }
}

internal fun formatDownloadProgressDetail(
    receivedByteCount: Long,
    expectedByteCount: Long?,
    bytesPerSecond: Long,
    preparingLabel: String,
): String {
    val parts = buildList {
        if (bytesPerSecond > 0L) add(formatDownloadBytesPerSecond(bytesPerSecond))
        when {
            expectedByteCount != null && expectedByteCount > 0L ->
                add("${formatDownloadByteCount(receivedByteCount)} / ${formatDownloadByteCount(expectedByteCount)}")
            receivedByteCount > 0L ->
                add(formatDownloadByteCount(receivedByteCount))
            else ->
                add(preparingLabel)
        }
    }
    return parts.joinToString(" · ")
}
