package dev.coda.android.ui.home

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The sizes of Home's shelves (BP-U-61) for a content width. Gaps never stretch and no cover is cut: the columns are
 * counted in dp, then the covers fill the row, whole pixels each.
 */
internal data class HomeLayout(
    /** Recently Played: the large cover of page 1 is two [tile]s and a gap; [wallColumns] stand beside it, later pages hold two more. */
    val lead: Dp, val tile: Dp, val wallColumns: Int,
    val addedCover: Dp, val addedColumns: Int,
    val favouriteCover: Dp, val favouriteColumns: Int,
    val playlistColumns: Int, val playlistRows: Int,
) {
    val recentPaging get() = ShelfPaging(1 + wallColumns * ROWS, (wallColumns + 2) * ROWS, wallColumns, lead = 1)
    val addedPaging get() = ShelfPaging(addedColumns, addedColumns, addedColumns)
    val favouritePaging get() = (favouriteColumns * ROWS).let { ShelfPaging(it, it) }
    val playlistPaging get() = (playlistColumns * playlistRows).let { ShelfPaging(it, it) }

    companion object {
        /** The rows of Recently Played and Favourites. */
        const val ROWS = 2
        val WallGap = 12.dp
        val AddedGap = 20.dp
        val FavouriteGap = 16.dp
        val FavouriteRowGap = 12.dp
        val PlaylistGap = 36.dp
        /** Four full pages of each shelf in a window up to 1600 dp wide, also without the playing album (BP-U-62); one request each. */
        const val RECENT_LIMIT = 134
        const val ADDED_LIMIT = 36

        fun of(content: Dp, density: Density): HomeLayout = with(density) {
            val width = max(content.value, 100f)
            val px = floor(width * density.density).toInt()
            fun cover(columns: Int, gap: Dp) = ((px - gap.roundToPx() * (columns - 1)) / columns).toDp()
            /** The fewest columns, at least [least], whose covers are no wider than [most]. */
            fun columns(most: Dp, gap: Dp, least: Int) = max(least, ceil((width + gap.value) / (most + gap).value).toInt())
            /** As many columns as covers of 48 dp (BP-U-20) leave room for. */
            fun touchable(gap: Dp) = floor((width + gap.value) / (48 + gap.value)).toInt()
            // Columns are counted at a 76 dp tile beside the large cover (2 × 76 + 12).
            val wall = max((touchable(WallGap) - 2).coerceIn(1, 3), floor((width - 164) / 88).toInt())
            val tile = cover(wall + 2, WallGap)
            val added = columns(160.dp, AddedGap, 1)
            val favourites = columns(104.dp, FavouriteGap, touchable(FavouriteGap).coerceIn(1, 4))
            val wide = width >= 660
            HomeLayout(tile * 2 + WallGap.roundToPx().toDp(), tile, wall, cover(added, AddedGap), added,
                cover(favourites, FavouriteGap), favourites, if (wide) 2 else 1, if (wide) 3 else 4)
        }
    }
}

/**
 * A paged shelf: [first] items on page 1, [size] on every later page, [row] in a row of page 1, after the [lead] items
 * that stand beside the rows; only [shown] reads those two. At most [MAX_PAGES] pages (BP-U-61).
 */
internal data class ShelfPaging(val first: Int, val size: Int, val row: Int = 1, val lead: Int = 0) {
    /** How many of [available] items Recently Played and Recently Added show: whole pages; under one page whole rows; under one row all. */
    fun shown(available: Int): Int {
        val beside = available - lead
        return when {
            available >= first -> first + (min(MAX_PAGES, 1 + (available - first) / size) - 1) * size
            beside <= row -> available
            else -> lead + beside / row * row
        }
    }

    /** How many of [available] items Favourites and Playlists show: the last page may be partly filled. */
    fun shownWithPartPage(available: Int): Int = min(available, first + (MAX_PAGES - 1) * size)

    fun pages(items: Int): Int = if (items <= 0) 0 else 1 + (max(0, items - first) + size - 1) / size
    fun firstItem(page: Int): Int = if (page <= 0) 0 else first + (page - 1) * size
    /** The range may run past the list's end. */
    fun items(page: Int): IntRange = firstItem(page).let { it until it + if (page <= 0) first else size }

    /**
     * The page to show after the page sizes changed (a rotation, a fold): [current] while it still holds [anchor], the item
     * that led the shelf before, else the page that does, never past the last of [pages]. An empty shelf keeps its page.
     */
    fun pageHolding(anchor: Int, current: Int, pages: Int): Int = when {
        pages <= 0 || current < pages && anchor in items(current) -> current
        else -> (if (anchor < first) 0 else 1 + (anchor - first) / size).coerceAtMost(pages - 1)
    }

    /**
     * The anchor once [page] of [pages] has settled: kept while the page holds it, or while this layout ends before it, so
     * that turning back finds the same page again; else the page's first item.
     */
    fun anchorOn(anchor: Int, page: Int, pages: Int): Int =
        if (anchor in items(page) || page == pages - 1 && anchor > items(page).last) anchor else firstItem(page)

    /** The anchor once the items changed and [current] is the page on screen, of [pages] now: an item on it. */
    fun anchorAfterChange(anchor: Int, current: Int, pages: Int): Int =
        current.coerceAtMost(pages - 1).let { if (pages <= 0 || anchor in items(it)) anchor else firstItem(it) }

    companion object { const val MAX_PAGES = 4 }
}
