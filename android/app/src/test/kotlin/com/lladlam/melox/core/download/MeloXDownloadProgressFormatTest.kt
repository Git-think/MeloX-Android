package com.lladlam.melox.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeloXDownloadProgressFormatTest {
    @Test
    fun fractionHandlesUnknownAndBounds() {
        assertNull(computeDownloadFraction(1024L, null))
        assertNull(computeDownloadFraction(1024L, 0L))
        assertEquals(0f, computeDownloadFraction(0L, 1_000L)!!, 1e-4f)
        assertEquals(0.5f, computeDownloadFraction(500L, 1_000L)!!, 1e-4f)
        assertEquals(1f, computeDownloadFraction(1_500L, 1_000L)!!, 1e-4f)
    }

    @Test
    fun summaryFormatsSpeedAndSize() {
        assertEquals(
            "准备中",
            formatDownloadProgressDetail(0L, null, 0L, "准备中"),
        )
        assertEquals(
            "2.0 MB/s · 2.0 MB / 4.0 MB",
            formatDownloadProgressDetail(2L * 1048576L, 4L * 1048576L, 2L * 1048576L, "准备中"),
        )
        assertEquals(
            "512 KB/s · 256 KB",
            formatDownloadProgressDetail(256L * 1024L, null, 512L * 1024L, "准备中"),
        )
    }
}
