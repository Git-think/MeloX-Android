package com.lladlam.melox.ui.player

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeloXTabletLandscapeLayoutTest {
    @Test
    fun shortFoldableWindowGivesArtworkAndControlsSeparateBudgets() {
        val width = 820.dp
        val height = 608.dp
        val layout = meloXTabletLandscapeLayout(width, height)

        assertEquals(237.dp, layout.artworkSize)
        assertTrue(layout.controlsWidth >= 300.dp)
        val leftColumnWidth = (width - 24.dp) * .43f
        assertTrue(layout.controlsWidth <= leftColumnWidth)

        val artworkTop = height * layout.artworkCenterYFraction - layout.artworkSize / 2f
        val controlsBottom = artworkTop + layout.artworkSize + layout.artworkGap + layout.controlsHeight
        assertEquals(18f, artworkTop.value, 0.1f)
        assertEquals(artworkTop.value, (height - controlsBottom).value, 0.1f)
    }

    @Test
    fun tallerTabletWindowKeepsItsOriginalGeometry() {
        val height = 900.dp
        val layout = meloXTabletLandscapeLayout(1200.dp, height)

        assertEquals(420.dp, layout.artworkSize)
        assertEquals(420.dp, layout.controlsWidth)
        assertEquals(28.dp, layout.artworkGap)
        assertEquals(351.dp, layout.controlsHeight)
        val artworkTop = height * layout.artworkCenterYFraction - layout.artworkSize / 2f
        assertEquals(28f, artworkTop.value, 0.1f)
    }

    @Test
    fun shortWidescreenTabletMakesRoomForArtworkAndFullWidthControls() {
        val width = 894.dp
        val height = 600.dp
        val layout = meloXTabletLandscapeLayout(width, height)

        assertEquals(229.dp, layout.artworkSize)
        assertTrue(layout.controlsWidth >= 350.dp)
        assertTrue(layout.controlsWidth <= (width - 24.dp) * .43f)
        assertEquals(12.dp, layout.artworkGap)
        assertEquals(323.dp, layout.controlsHeight)
        assertEquals(height, layout.artworkSize + layout.artworkGap + layout.controlsHeight + 36.dp)
    }

    @Test
    fun widescreenTabletWithEnoughHeightKeepsItsOriginalGeometry() {
        val layout = meloXTabletLandscapeLayout(1180.dp, 760.dp)

        assertEquals(325.dp, layout.artworkSize)
        assertEquals(325.dp, layout.controlsWidth)
        assertEquals(28.dp, layout.artworkGap)
        assertEquals(351.dp, layout.controlsHeight)
    }

    @Test
    fun narrowWindowTooShortForTheCompactStackKeepsItsOriginalGeometry() {
        val layout = meloXTabletLandscapeLayout(700.dp, 480.dp)

        assertEquals(160.dp, layout.artworkSize)
        assertEquals(160.dp, layout.controlsWidth)
        assertEquals(28.dp, layout.artworkGap)
        assertEquals(351.dp, layout.controlsHeight)
    }
}
