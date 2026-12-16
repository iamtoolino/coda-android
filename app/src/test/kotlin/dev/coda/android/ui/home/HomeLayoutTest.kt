package dev.coda.android.ui.home

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.roundToInt

/** Home's shelves at every width (BP-U-61). */
class HomeLayoutTest {
    private fun layout(content: Int, density: Float = 1f) = HomeLayout.of(content.dp, Density(density))

    /** Content widths of a phone in portrait, one beside the rail, and tablets upright and lying. */
    @Test fun coversAndColumnsPerWidth() {
        assertEquals(HomeLayout(144.dp, 66.dp, 3, 113.dp, 3, 83.dp, 4, 1, 4), layout(380))
        assertEquals(HomeLayout(168.dp, 78.dp, 7, 144.dp, 5, 101.dp, 7, 2, 3), layout(803))
        assertEquals(HomeLayout(170.dp, 79.dp, 6, 128.dp, 5, 89.dp, 7, 2, 3), layout(720))
        assertEquals(HomeLayout(174.dp, 81.dp, 11, 154.dp, 7, 94.dp, 11, 2, 3), layout(1200))
    }

    @Test fun rowsFillTheWidthAtAnyDensity() {
        for (density in listOf(1f, 1.5f, 2.625f, 3.5f)) for (content in 300..1500 step 7) layout(content, density).run {
            val at = "$content dp at $density"
            fun px(dp: Dp) = (dp.value * density).roundToInt()
            // Less than a pixel per column is left; the cells take it up, so the last cover ends at the margin.
            fun full(cover: Dp, columns: Int, gap: Dp) {
                val left = (content * density).toInt() - columns * px(cover) - (columns - 1) * px(gap)
                assertTrue("$left px left, $at", left in 0 until columns)
            }
            full(tile, wallColumns + 2, HomeLayout.WallGap)
            full(addedCover, addedColumns, HomeLayout.AddedGap)
            full(favouriteCover, favouriteColumns, HomeLayout.FavouriteGap)
            assertEquals("the large cover is as high as the two rows, $at", px(tile) * 2 + px(HomeLayout.WallGap), px(lead))
            assertTrue(at, wallColumns >= 3 && favouriteColumns >= 4 && addedCover <= 160.dp && favouriteCover <= 104.dp)
        }
    }

    /** BP-U-20: a narrow split screen has fewer columns, not covers too small to touch. */
    @Test fun coversStayTouchableInANarrowWindow() {
        for (content in 200..340) layout(content).run {
            assertTrue("$content dp", tile >= 47.dp && favouriteCover >= 47.dp)
        }
        assertEquals(2, layout(268).wallColumns)
    }

    private val widths = listOf(328, 380, 572, 688, 720, 771, 803, 1200)
    /** What Recently Played and Recently Added show of 0, 1, a row less one, a row, a page and all albums Home asks for: whole rows and whole pages. */
    @Test fun aGapOnlyWhereThereAreTooFewAlbums() {
        for (width in widths) for ((paging, limit) in layout(width).run { listOf(recentPaging to HomeLayout.RECENT_LIMIT, addedPaging to HomeLayout.ADDED_LIMIT) }) paging.run {
            assertEquals(0, shown(0)); assertEquals(0, pages(shown(0)))
            assertEquals(1, shown(1))
            assertEquals("less than a row: all of it", lead + row - 1, shown(lead + row - 1))
            assertEquals(lead + row, shown(lead + row))
            if (first > lead + row) assertEquals("no incomplete second row", lead + row, shown(lead + row + 1))
            assertEquals(first, shown(first)); assertEquals(1, pages(first))
            assertEquals("no incomplete second page", first, shown(first + size - 1))
            val all = shown(limit)
            assertEquals(0, (all - first) % size)
            assertTrue(pages(all) in 1..4)
        }
    }

    /** Up to a window of 1600 dp with its 40 dp margins. */
    @Test fun fourFullPagesFromOneRequest() {
        for (content in 300..1520) layout(content).run {
            // One less: the playing album isn't shown (BP-U-62).
            assertEquals("$content dp", 4, recentPaging.pages(recentPaging.shown(HomeLayout.RECENT_LIMIT - 1)))
            assertEquals("$content dp", 4, addedPaging.pages(addedPaging.shown(HomeLayout.ADDED_LIMIT)))
        }
    }

    /** Playing an album takes it out of Recently Played; the page on screen then leads again, not the one left behind. */
    @Test fun changedItemsKeepThePageOnScreen() = layout(380).recentPaging.run {
        assertEquals("the last page went", 7, anchorAfterChange(17, current = 2, pages = 2))
        assertEquals(17, anchorAfterChange(17, current = 2, pages = 3))
        assertEquals("an empty shelf", 17, anchorAfterChange(17, current = 2, pages = 0))
    }

    /** Eight on a page: the ninth favourite begins the second. */
    @Test fun favouritesMayEndOnAPartlyFilledPage() = layout(380).favouritePaging.run {
        assertEquals(listOf(0, 1, 5, 8, 9, 31, 32, 32), listOf(0, 1, 5, 8, 9, 31, 32, 40).map(::shownWithPartPage))
        assertEquals(listOf(0, 1, 1, 1, 2, 4, 4), listOf(0, 1, 5, 8, 9, 31, 32).map(::pages))
        assertEquals(8..15, items(1))
        for (width in widths + 100) layout(width).favouritePaging.run {
            for (favourites in 1..5 * size) {
                val shown = shownWithPartPage(favourites)
                assertEquals(minOf(favourites, 4 * first), shown)
                assertTrue("$favourites at $width dp", pages(shown) in 1..4 && items(pages(shown) - 1).first < shown)
            }
        }
    }

    @Test fun playlistsMayEndOnAPartlyFilledPage() = layout(380).playlistPaging.run {
        assertEquals(listOf(0, 3, 6, 16, 16), listOf(0, 3, 6, 16, 40).map(::shownWithPartPage))
        assertEquals(listOf(0, 1, 2, 4), listOf(0, 3, 6, 16).map(::pages))
        assertEquals(4..7, items(1))
    }

    @Test fun aRotationThereAndBackFindsTheSamePage() {
        val portrait = layout(380).recentPaging    // 7, then 10 a page
        val landscape = layout(803).recentPaging   // 15, then 18 a page
        fun turn(to: ShelfPaging, anchor: Int, current: Int): Pair<Int, Int> {
            val pages = to.pages(to.shown(HomeLayout.RECENT_LIMIT - 1))
            val page = to.pageHolding(anchor, current, pages)
            assertTrue(page in 0 until pages)
            return page to to.anchorOn(anchor, page, pages)
        }
        for (start in 0 until 4) {
            val anchor = portrait.firstItem(start)
            val (there, kept) = turn(landscape, anchor, start)
            assertTrue("the first album is in view", anchor in landscape.items(there))
            assertEquals(start, turn(portrait, kept, there).first)
        }
        assertEquals("a swipe moves the anchor", 17, portrait.anchorOn(27, 2, 4))
        assertEquals("an empty shelf keeps its page", 3, portrait.pageHolding(27, 3, 0))
    }
}
