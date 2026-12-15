package dev.coda.android.ui.shell

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test

/** The rail of a phone in landscape (BP-U-82) and the cover Now Playing grows out of (BP-U-11). */
class SideRailTest {
    private fun rail(status: Dp = 24.dp, bottom: Dp = 396.dp, start: Dp = 0.dp) = railGeometry(status, bottom, start)

    @Test fun theRailNeeds304AndWithPlay372() {
        assertNull("the dock stays", rail(status = 52.dp, bottom = 355.dp))
        rail(status = 52.dp, bottom = 356.dp)!!.run { assertFalse(pause); assertEquals(304.dp, height) }
        assertFalse(rail(bottom = 395.dp)!!.pause)
        rail(bottom = 396.dp)!!.run { assertTrue(pause); assertEquals(356.dp, height) }
    }

    @Test fun eightAfterTheSystemsStartInset() {
        assertEquals(8.dp, rail()!!.start)
        assertEquals("a cutout", 56.dp, rail(start = 48.dp)!!.start)
    }

    @Test fun theCoversPlaceOnTheScreen() {
        val one = Density(1f)
        // Centred between 24 and 396: the capsule from 32, the cover 252 below.
        assertEquals(Rect(18f, 284f, 62f, 328f), rail()!!.cover(915.dp, rtl = false, one))
        assertEquals("right to left", Rect(853f, 284f, 897f, 328f), rail()!!.cover(915.dp, rtl = true, one))
        assertEquals("without play", 310f, rail(bottom = 395.dp)!!.cover(915.dp, rtl = false, one).top)
    }

    /** Every size is rounded to whole pixels on its own, as the layout does it. */
    @Test fun theCoversPlaceAtRealDensities() {
        // 63 px of status bar, 42 below in a 1083 px window: the capsule of 935 px from 85, the cover 663 lower.
        val phone = Density(2.625f)
        assertEquals(Rect(48f, 748f, 164f, 864f), rail((63 / 2.625f).dp, (1041 / 2.625f).dp)!!.cover((2404 / 2.625f).dp, rtl = false, phone))
        assertEquals(Rect(54f, 852f, 186f, 984f), rail()!!.cover(916.dp, rtl = false, Density(3f)))
    }
}
