package dev.coda.android.ui.common

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** Window shapes and page margins (BP-U-80, BP-U-90, BP-U-91). */
class PageWidthTest {
    @Test fun theWindowsSizeChoosesTheShape() {
        assertEquals(WindowShape.PhonePortrait, windowShape(412.dp, 915.dp))
        assertEquals("split screen", WindowShape.PhonePortrait, windowShape(599.dp, 400.dp))
        assertEquals(WindowShape.PhoneLandscape, windowShape(915.dp, 412.dp))
        assertEquals(WindowShape.PhoneLandscape, windowShape(600.dp, 479.dp))
        assertEquals(WindowShape.TabletLandscape, windowShape(600.dp, 480.dp))
        assertEquals(WindowShape.TabletLandscape, windowShape(1280.dp, 800.dp))
        assertEquals(WindowShape.TabletPortrait, windowShape(800.dp, 1280.dp))
    }

    /** A foldable's inner screen has one layout whichever way it is held. */
    @Test fun nearlySquareWindowsAreLandscapeEitherWay() {
        assertEquals(WindowShape.TabletLandscape, windowShape(851.dp, 883.dp))
        assertEquals(WindowShape.TabletLandscape, windowShape(883.dp, 851.dp))
        assertEquals(WindowShape.TabletLandscape, windowShape(600.dp, 690.dp))
        assertEquals("just over 1.15", WindowShape.TabletPortrait, windowShape(600.dp, 691.dp))
    }

    @Test fun marginsPerShapeAndBesideTheRail() {
        val none = PageSides(0.dp, 0.dp)
        fun content(shape: WindowShape, rail: Boolean = false, system: PageSides = none) = pageSides(system, rail) + pageMargins(shape, rail)
        assertEquals(PageSides(16.dp, 16.dp), content(WindowShape.PhonePortrait))
        assertEquals("16 after the rail", PageSides(88.dp, 24.dp), content(WindowShape.PhoneLandscape, rail = true))
        assertEquals("the dock", PageSides(24.dp, 24.dp), content(WindowShape.PhoneLandscape))
        assertEquals("a cutout at the start", PageSides(120.dp, 24.dp), content(WindowShape.PhoneLandscape, rail = true, PageSides(32.dp, 0.dp)))
        assertEquals("a button bar at the end", PageSides(88.dp, 72.dp), content(WindowShape.PhoneLandscape, rail = true, PageSides(0.dp, 48.dp)))
        assertEquals(PageSides(40.dp, 40.dp), content(WindowShape.TabletPortrait))
        assertEquals(PageSides(40.dp, 40.dp), content(WindowShape.TabletLandscape))
    }

    @Test fun listsAreAtMost720WideAndCentred() {
        assertEquals(PageSides(0.dp, 0.dp), columnSides(412.dp, PageSides(16.dp, 16.dp), 16.dp))
        assertEquals(PageSides(280.dp, 280.dp), columnSides(1280.dp, PageSides(40.dp, 40.dp), 16.dp))
        assertEquals("centred in the window, clear of the rail", PageSides(97.5.dp, 97.5.dp), columnSides(915.dp, PageSides(88.dp, 24.dp), 16.dp))
        assertEquals("the rail is further in than the column", PageSides(72.dp, 40.dp), columnSides(800.dp, PageSides(88.dp, 24.dp), 16.dp))
    }
}
