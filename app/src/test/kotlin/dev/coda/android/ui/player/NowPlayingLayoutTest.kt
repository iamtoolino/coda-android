package dev.coda.android.ui.player

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.coda.android.ui.common.PageSides
import dev.coda.android.ui.common.TextInset
import dev.coda.android.ui.common.WindowShape
import dev.coda.android.ui.common.windowShape
import dev.coda.android.ui.player.WideNowPlaying.Area
import org.junit.Assert.*
import org.junit.Test

/** Now Playing's framed cover, controls and songs in every window wider than phone portrait (BP-U-81, BP-U-84, BP-U-92). */
class NowPlayingLayoutTest {
    private val normal = Density(1f).controlHeights()
    private fun wide(width: Dp, height: Dp, status: Dp = 24.dp, bottom: Dp = 24.dp, start: Dp = 0.dp, controls: ControlHeights = normal) =
        wideNowPlaying(windowShape(width, height), width, status, height - bottom, PageSides(start, 0.dp), controls)

    @Test fun phonePortraitHasTheFullWidthCover() {
        assertNull(wide(412.dp, 915.dp))
        assertNull(wide(599.dp, 400.dp))
    }

    @Test fun phoneLandscapeHasTheCoverBesideTheControls() = wide(915.dp, 412.dp)!!.run {
        assertEquals(320.dp, cover)
        assertEquals(24.dp, coverStart)
        assertEquals(46.dp, coverTop)
        assertEquals("the title level with the cover's top, text from 376 to 891", Area(356.dp, 46.dp, 555.dp, 342.dp), controls)
        assertTrue(upNext); assertEquals(0.dp, give)
        assertNull(songs)
        assertTrue(compact && buttonsPaired)
    }

    @Test fun upNextGivesWayBeforeAnyControl() {
        wide(915.dp, 412.dp, status = 52.dp)!!.run {
            assertEquals(304.dp, cover)
            assertTrue(upNext); assertEquals(0.dp, give)
        }
        wide(915.dp, 412.dp, status = 60.dp)!!.run {
            assertTrue("the space around the transport gives first", upNext)
            assertEquals(6.dp, give)
        }
        wide(800.dp, 360.dp, status = 52.dp)!!.run {
            assertEquals(252.dp, cover)
            assertFalse(upNext); assertEquals(0.dp, give)
            assertTrue("the controls still fit", controls.height >= normal.compact)
        }
        assertFalse("a large font size", wide(915.dp, 412.dp, controls = Density(1f, 2f).controlHeights())!!.upNext)
    }

    @Test fun theControlsKeep300OfTextAndTheCoverClearsACutout() {
        wide(640.dp, 360.dp)!!.run { assertEquals(260.dp, cover); assertEquals(340.dp, controls.width) }
        wide(915.dp, 412.dp, start = 48.dp)!!.run { assertEquals(72.dp, coverStart); assertEquals(320.dp, cover) }
    }

    @Test fun largeLandscapeHasTheSongsBeside() {
        wide(1280.dp, 800.dp)!!.run {
            assertEquals(440.dp, cover)
            assertEquals("two halves of 440, 72 apart", 164.dp, coverStart)
            assertEquals(41.dp, coverTop)
            assertEquals(Area(144.dp, 497.dp, 480.dp, 279.dp), controls)
            assertEquals("as tall as cover and controls", Area(656.dp, 41.dp, 480.dp, 718.dp), songs)
            assertFalse(upNext || buttonsPaired)
        }
        assertEquals(414.dp, wide(1280.dp, 800.dp, status = 52.dp)!!.cover)
        wide(1280.dp, 600.dp)!!.run {
            assertEquals(242.dp, cover)
            assertEquals("the transport's width, not the cover's", 340.dp, controls.width)
            assertEquals("centred above them", controls.start + controls.width / 2, coverStart + cover / 2)
        }
    }

    @Test fun aFoldableHasTheSongsBesideAndANarrowWindowStacks() {
        wide(851.dp, 883.dp)!!.run { assertEquals(321.5.dp, cover); assertNotNull(songs) }
        assertNotNull(wide(712.dp, 720.dp)!!.songs)
        for (width in listOf(711.dp, 640.dp)) wide(width, 720.dp)!!.run { assertEquals(WindowShape.TabletPortrait, shape); assertNull(songs) }
    }

    /** BP-U-92: in a narrow large landscape window the songs' heading starts below the Queue button, not under it. */
    @Test fun theSongsClearTheQueueButton() {
        wide(740.dp, 600.dp)!!.songs!!.run {
            assertTrue("the text reaches into the button's corner", start + width - TextInset > 740.dp - TopRowClear)
            assertEquals("8 below the 48 dp button under the status bar", 80.dp, top)
        }
        assertEquals("a wide window keeps the songs level with the cover", Area(656.dp, 41.dp, 480.dp, 718.dp), wide(1280.dp, 800.dp)!!.songs)
    }

    @Test fun largePortraitStacksTheCoverOverPortraitsControls() {
        wide(800.dp, 1280.dp)!!.run {
            assertEquals(480.dp, cover)
            assertEquals(160.dp, coverStart)
            assertEquals(154.dp, coverTop)
            assertEquals(Area(140.dp, 646.dp, 520.dp, 480.dp), controls)
            assertTrue(upNext); assertFalse(compact)
        }
        wide(800.dp, 1000.dp)!!.run { assertEquals(454.dp, cover); assertEquals(454.dp, controls.height) }
        wide(640.dp, 800.dp)!!.run { assertEquals(322.dp, cover); assertEquals(normal.portrait, controls.height); assertEquals(40.dp, coverTop) }
        wide(600.dp, 720.dp)!!.run { assertEquals(242.dp, cover); assertEquals(340.dp, controls.width); assertEquals(179.dp, coverStart) }
    }

    /** Every part stays between the status bar and the bottom inset, at any size from 600 dp wide. */
    @Test fun nothingIsCutOff() {
        for (width in 600..1400 step 20) for (height in 360..1400 step 20) for (status in listOf(24.dp, 52.dp)) wide(width.dp, height.dp, status)!!.run {
            val at = "$width × $height, status $status"
            assertTrue("cover $at", coverTop >= status && coverTop + cover <= height.dp - 24.dp && coverStart >= 0.dp)
            assertTrue("controls $at", controls.start + controls.width <= width.dp)
            assertTrue("controls' height $at", controls.top + (if (compact) normal.compact else normal.portrait) <= height.dp - 24.dp)
            assertTrue("a cover worth the name $at", cover >= 160.dp)
            songs?.let { assertTrue("songs $at", it.start >= controls.start + controls.width && it.start + it.width <= width.dp && it.top + it.height <= height.dp - 24.dp) }
            songs?.let { assertTrue("songs clear of the Queue button $at", it.top >= status + 56.dp || it.start + it.width - TextInset <= width.dp - TopRowClear) }
        }
    }

    /** BP-U-84. */
    @Test fun theCoverGivesWayBeforeAnyControl() {
        assertEquals(ControlHeights(262.dp, 56.dp, 386.dp), normal)
        val large = Density(1f, 2f).controlHeights()
        assertTrue("$large", large.compact > 290.dp && large.portrait > 420.dp)
        wide(1280.dp, 800.dp, controls = large)!!.run {
            assertEquals(704.dp - large.compact, cover)
            assertEquals("down to the band's end", 760f, (controls.top + large.compact).value, .01f)
        }
        wide(800.dp, 1280.dp, controls = large)!!.run { assertEquals(480.dp, cover); assertTrue(controls.height >= large.portrait) }
        wide(600.dp, 320.dp)!!.run {
            assertEquals(220.dp, cover); assertEquals(50.dp, coverTop)
            assertEquals("above the cover's top, as far as the controls need", 34.dp, controls.top)
        }
    }

    /** BP-U-84: a large window that is hardly taller than a phone. */
    @Test fun aLowLargeWindowHasTheControlsBesideTheCover() {
        wide(640.dp, 500.dp)!!.run { assertEquals(260.dp, cover); assertEquals(WindowShape.PhoneLandscape, shape); assertTrue(buttonsPaired); assertNull(songs) }
        assertEquals(220.dp, wide(600.dp, 480.dp)!!.cover)
        assertEquals(320.dp, wide(800.dp, 480.dp)!!.cover)
        assertNotNull("with room for a cover the songs stay", wide(1280.dp, 600.dp)!!.songs)
    }

    @Test fun theCoverGrowsFromTheSmallOne() {
        val mini = Rect(16f, 300f, 56f, 340f)
        val cover = Rect(68f, 46f, 388f, 366f)
        coverMorph(mini, 8f, cover, 12f, 0f).run {
            assertEquals(40f, cover.width * scale, 1e-4f)
            assertEquals(16f, cover.left + translationX, 1e-4f)
            assertEquals(300f, cover.top + translationY, 1e-4f)
            assertEquals("the small cover's corner as seen", 8f, radius * scale, 1e-4f)
        }
        coverMorph(mini, 8f, cover, 12f, .5f).run {
            assertEquals(180f, cover.width * scale, 1e-4f)
            assertEquals(10f, radius * scale, 1e-4f)
        }
        coverMorph(mini, 8f, cover, 12f, 1f).run { assertEquals(1f, scale, 0f); assertEquals(0f, translationX, 0f); assertEquals(0f, translationY, 0f); assertEquals(12f, radius, 0f) }
        assertEquals("no room for a cover", CoverMorph(1f, 0f, 0f, 0f), coverMorph(mini, 8f, Rect(300f, 176f, 300f, 176f), 12f, .5f))
    }
}
