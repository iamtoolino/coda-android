package dev.coda.android.ui.common

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.coda.android.ui.offline.OfflineLineHeight
import org.junit.Assert.*
import org.junit.Test

/** Album, playlist and artist pages wider than phone portrait (BP-U-81, BP-U-82). */
class WideDetailTest {
    private fun wide(width: Dp, height: Dp, status: Dp = 24.dp, bottom: Dp = 24.dp, system: PageSides = PageSides(0.dp, 0.dp), rail: Boolean = false,
        line: Dp = OfflineLineHeight + 2.dp) =
        windowShape(width, height).let { wideDetail(it, width, status, height - bottom, pageSides(system, rail) + pageMargins(it, rail), rail, line) }

    @Test fun phonePortraitHasItsOwnPage() {
        assertNull(wide(412.dp, 915.dp))
        assertNull(wide(599.dp, 400.dp))
    }

    @Test fun phoneLandscapeHasTheCoverBesideTheList() = wide(915.dp, 412.dp, rail = true)!!.run {
        assertTrue(beside)
        assertEquals(282.dp, art)
        assertEquals(72.dp, top)
        assertEquals(88.dp, start)
        assertEquals(382.dp, columnStart) // the text at 402, less the lists' own 20
        assertEquals(0.dp, listStart)
        assertEquals(4.dp, listEnd)
        assertEquals("the pinned bar ends 8 before the menu", 68.dp, barEnd)
    }

    @Test fun theCoverShrinksRatherThanBeingCutOff() {
        assertEquals("a 52 dp status bar", 254.dp, wide(915.dp, 412.dp, status = 52.dp, rail = true)!!.art)
        assertEquals("a button bar below", 258.dp, wide(915.dp, 412.dp, bottom = 48.dp, rail = true)!!.art)
        assertEquals(230.dp, wide(800.dp, 360.dp, rail = true)!!.art)
        assertEquals("a window split over the height", 216.dp, wide(1000.dp, 490.dp)!!.art)
    }

    /** In a short large landscape window the open dock (116 dp with its margin) and the offline line above it stand under the cover, not over it. */
    @Test fun theOpenDockDoesNotCoverThePictureInLargeLandscape() = wide(1000.dp, 490.dp)!!.run {
        assertEquals(WindowShape.TabletLandscape, shape)
        assertTrue(top + art + 16.dp <= 466.dp - 116.dp - (OfflineLineHeight + 2.dp))
    }

    /** At large font sizes the line's reserve grows, and the cover gives way to it (BP-U-22). */
    @Test fun aTallerOfflineLineShrinksTheCover() =
        assertEquals(66.dp, wide(1000.dp, 490.dp)!!.art - wide(1000.dp, 490.dp, line = 96.dp)!!.art)

    /** Without room for the rail the folded dock, and the offline line above it, stand under the cover. */
    @Test fun theDockDoesNotCoverThePicture() = wide(800.dp, 360.dp, status = 52.dp)!!.run {
        assertEquals(126.dp, art)
        assertTrue(top + art + 16.dp <= 336.dp - 64.dp - (OfflineLineHeight + 2.dp))
        assertEquals(24.dp, start)
    }

    /** Beside the rail the offline line (2 dp above the navigation bar) stays 4 dp under the cover, also at large font sizes. */
    @Test fun theOfflineLineDoesNotCoverThePictureInPhoneLandscape() {
        for (line in listOf(OfflineLineHeight + 2.dp, 60.dp)) wide(915.dp, 412.dp, rail = true, line = line)!!.run {
            assertEquals(WindowShape.PhoneLandscape, shape)
            assertEquals(388.dp - line - 4.dp, top + art)
        }
    }

    @Test fun largeLandscape() {
        wide(1280.dp, 800.dp)!!.run {
            assertTrue(beside)
            assertEquals(380.dp, art)
            assertEquals(88.dp, top)
            assertEquals(40.dp, start)
            assertEquals(448.dp, columnStart)
            assertEquals(20.dp, listEnd)
        }
        assertEquals("a foldable: half of the room", 361.5.dp, wide(851.dp, 883.dp)!!.art)
    }

    @Test fun largePortraitHasTheCoverAboveAFullWidthList() = wide(800.dp, 1280.dp)!!.run {
        assertFalse(beside)
        assertEquals(320.dp, art)
        assertEquals(0.dp, columnStart)
        assertEquals("rows start on the margin", 40.dp, listStart + TextInset)
        assertEquals(20.dp, listEnd)
        assertEquals("the pinned bar starts 8 after Back", 84.dp, barStart)
    }

    @Test fun aWindowWithNoRoomHasNoCover() = assertEquals(0.dp, wide(640.dp, 120.dp)!!.art)
}
