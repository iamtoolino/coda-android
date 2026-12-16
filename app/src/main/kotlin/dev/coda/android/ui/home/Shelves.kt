package dev.coda.android.ui.home

import dev.coda.core.library.songCount
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.coda.android.artwork.CoverArtFetcher
import dev.coda.android.artwork.CoverImage
import dev.coda.android.ui.common.*
import dev.coda.android.ui.library.PlaylistRow
import dev.coda.android.ui.library.currentRating
import dev.coda.android.ui.menu.LocalItemMenus
import dev.coda.android.ui.offline.LocalOnPhone
import dev.coda.core.subsonic.Album
import dev.coda.core.subsonic.Playlist
import dev.coda.core.sync.ResumeProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** What every shelf needs: the page's margins, the covers, and what a heading and an album open. */
@Immutable
internal data class ShelfActions(val sides: PageSides, val fetcher: CoverArtFetcher, val openList: (HomeList) -> Unit, val openAlbum: (Album) -> Unit)

/** Page 1: the last played album large, two rows of covers beside it; later pages: two full rows at the same size. */
@Composable
internal fun RecentlyPlayedShelf(albums: List<Album>, resume: Map<String, ResumeProgress>, actions: ShelfActions) =
    Shelf(HomeList.RECENTLY_PLAYED, albums, actions, HomeLayout::recentPaging) { layout, page, items ->
        Row(horizontalArrangement = Arrangement.spacedBy(HomeLayout.WallGap)) {
            val cell: @Composable (Album, Modifier) -> Unit = { album, modifier ->
                AlbumCover(HomeList.RECENTLY_PLAYED, album, actions, modifier, resume = resume[album.id]) }
            if (page == 0) key(items.first().id) { cell(items.first(), Modifier.size(layout.lead)) }
            CoverRows(if (page == 0) items.drop(1) else items, if (page == 0) layout.wallColumns else layout.wallColumns + 2,
                layout.tile, HomeLayout.WallGap, HomeLayout.WallGap, cell = cell)
        }
    }

/** One row of covers with title and artist. */
@Composable
internal fun RecentlyAddedShelf(albums: List<Album>, playingAlbumId: String?, actions: ShelfActions) =
    Shelf(HomeList.NEWEST, albums, actions, HomeLayout::addedPaging) { layout, _, items ->
        Row(horizontalArrangement = Arrangement.spacedBy(HomeLayout.AddedGap)) {
            Cells(items, layout.addedColumns, Album::id) { album, modifier ->
                val rating = currentRating(album.id, album.userRating)
                val playing = album.id == playingAlbumId
                Column(modifier.testTag("album-${album.id}").albumCell(rating, playing).albumClicks(album, actions)) {
                    Box(Modifier.fillMaxWidth().height(layout.addedCover)) {
                        ShelfCover(album, actions)
                        AlbumRatingBadge(rating, BadgeSize.Medium)
                        CoverMark(playing, null)
                    }
                    Text(album.name, Modifier.padding(top = 8.dp), fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val part = LocalOnPhone.current?.album(album.id)
                    Text(if (part == null) album.artistName else "${album.artistName} · $part", fontSize = 12.sp, lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

/** Two rows of covers; a partly filled later page keeps the height of two. */
@Composable
internal fun FavouritesShelf(albums: List<Album>, playingAlbumId: String?, actions: ShelfActions) =
    Shelf(HomeList.FAVOURITES, albums, actions, HomeLayout::favouritePaging, ShelfPaging::shownWithPartPage) { layout, page, items ->
        CoverRows(items, layout.favouriteColumns, layout.favouriteCover, HomeLayout.FavouriteGap, HomeLayout.FavouriteRowGap,
            minRows = if (page == 0) 1 else HomeLayout.ROWS) { album, modifier ->
            AlbumCover(HomeList.FAVOURITES, album, actions, modifier, playing = album.id == playingAlbumId)
        }
    }

/** Rows in one or two columns. The rows are list items with a margin of their own, which the page's margin already covers. */
@Composable
internal fun PlaylistsShelf(playlists: List<Playlist>, actions: ShelfActions, open: (Playlist) -> Unit) =
    Shelf(HomeList.PLAYLISTS, playlists, actions, HomeLayout::playlistPaging, ShelfPaging::shownWithPartPage, inset = PlaylistRowMargin) { layout, _, items ->
        Row(horizontalArrangement = Arrangement.spacedBy(HomeLayout.PlaylistGap - PlaylistRowMargin * 2)) {
            Cells(items.chunked(layout.playlistRows), layout.playlistColumns, { it.first().id }) { column, modifier ->
                Column(modifier) {
                    column.forEach { playlist -> key(playlist.id) {
                        val songs = playlist.songCount ?: 0
                        val line = LocalOnPhone.current?.playlist(playlist.id)?.let { "$it songs" } ?: songCount(songs)
                        PlaylistRow(playlist, line, line, actions.fetcher, "playlist-${playlist.id}") { open(playlist) }
                    } }
                }
            }
        }
    }

/** Material's list item sets its content this far in. */
private val PlaylistRowMargin = 16.dp
private val ShelfGap = 30.dp
/** Above and below a heading, whose 24 dp line becomes a 48 dp target; the part above comes out of the gap between shelves. */
private val HeadingPadding = 12.dp

/**
 * A shelf: its heading and [items] in whole pages. The [HomeLayout] comes from the width the shelf is measured at, so the
 * first frame after a rotation is right. [inset]: how far the page's own content already stands in.
 */
@Composable
private fun <T> Shelf(list: HomeList, items: List<T>, actions: ShelfActions, paging: (HomeLayout) -> ShelfPaging,
    count: (ShelfPaging, Int) -> Int = ShelfPaging::shown, inset: Dp = 0.dp, page: @Composable (HomeLayout, Int, List<T>) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = ShelfGap - HeadingPadding).testTag("shelf-${list.title}")) {
        val density = LocalDensity.current
        val content = maxWidth - actions.sides.start - actions.sides.end
        val layout = remember(content, density) { HomeLayout.of(content, density) }
        val pages = paging(layout)
        val shown = items.take(count(pages, items.size))
        val pager = rememberShelfPager(pages, shown.size)
        Column {
            ShelfHeading(list, pager, actions)
            // The pager runs to the screen's edges, so a turning page isn't cut off at the margin. A shorter last
            // page must not change the height: Playlists' pages are all measured, Favourites fills up its rows ([CoverRows]).
            HorizontalPager(pager, contentPadding = PaddingValues(start = actions.sides.start - inset, end = actions.sides.end - inset),
                pageSpacing = maxOf(actions.sides.start, actions.sides.end),
                verticalAlignment = Alignment.Top, beyondViewportPageCount = if (inset > 0.dp) ShelfPaging.MAX_PAGES else 0) { index ->
                // While the page count shrinks the pager may still draw the page that has gone.
                val range = pages.items(index)
                shown.subList(range.first.coerceAtMost(shown.size), (range.last + 1).coerceAtMost(shown.size)).takeIf { it.isNotEmpty() }
                    ?.let { page(layout, index, it) }
            }
        }
    }
}

/** A rotation or a fold changes the page sizes: the pager then shows the page with the item that led the shelf before. */
@Composable
private fun rememberShelfPager(paging: ShelfPaging, items: Int): PagerState {
    val pager = rememberPagerState { paging.pages(items) }
    // Saved like the pager's page, because a shelf scrolled out of view leaves the composition.
    var anchor by rememberSaveable { mutableIntStateOf(0) }
    val laidOut = remember { arrayOfNulls<ShelfPaging>(1) }
    LaunchedEffect(paging, items) {
        // A shelf that lost or gained items stays where it is: only new page sizes look for the anchor.
        if (laidOut[0] == paging) anchor = paging.anchorAfterChange(anchor, pager.currentPage, pager.pageCount)
        laidOut[0] = paging
        val page = paging.pageHolding(anchor, pager.currentPage, pager.pageCount)
        if (page != pager.currentPage && !pager.isScrollInProgress) {
            // A drag that starts meanwhile takes the pager over; the anchor follows it below.
            try { pager.scrollToPage(page) } catch (e: CancellationException) { currentCoroutineContext().ensureActive() }
        }
        snapshotFlow { pager.settledPage }.collect { anchor = paging.anchorOn(anchor, it, pager.pageCount) }
    }
    return pager
}

/** Opens the whole list (BP-U-60); one dot per page at its end. */
@Composable
private fun ShelfHeading(list: HomeList, pager: PagerState, actions: ShelfActions) {
    Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Show all ${list.title}") { actions.openList(list) }
        .padding(start = actions.sides.start, end = actions.sides.end).padding(vertical = HeadingPadding).heightIn(min = 24.dp).testTag("shelfHeading-${list.title}")
        .semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            CapsText(list.title, Modifier.weight(1f, fill = false))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp).testTag("shelfChevron-${list.title}"),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (pager.pageCount > 1) PageDots(pager)
    }
}

/** Material 3 has no page indicator. */
@Composable
private fun PageDots(pager: PagerState) {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(Modifier.testTag("pageDots").clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(pager.pageCount) {
            Box(Modifier.size(6.dp).background(ink.copy(alpha = if (it == pager.currentPage) .85f else .28f), CircleShape))
        }
    }
}

/** [items] as equal cells that fill the row to its last pixel; missing ones leave their room empty. With its [id] a cell never shows the cover of the one it took over from. */
@Composable
private fun <T> RowScope.Cells(items: List<T>, columns: Int, id: (T) -> String, cell: @Composable (T, Modifier) -> Unit) {
    items.forEach { key(id(it)) { cell(it, Modifier.weight(1f)) } }
    repeat(columns - items.size) { Spacer(Modifier.weight(1f)) }
}

@Composable
private fun CoverRows(albums: List<Album>, columns: Int, cover: Dp, gap: Dp, rowGap: Dp, minRows: Int = 1, cell: @Composable (Album, Modifier) -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(rowGap)) {
        val rows = albums.chunked(columns)
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) { Cells(row, columns, Album::id) { album, modifier -> cell(album, modifier.height(cover)) } }
        }
        repeat(minRows - rows.size) { Spacer(Modifier.height(cover)) }
    }

/** A cover without text or rating badge, read as "title, artist" and, offline, how much of it is on the phone. */
@Composable
private fun AlbumCover(list: HomeList, album: Album, actions: ShelfActions, modifier: Modifier, playing: Boolean = false, resume: ResumeProgress? = null) {
    val part = LocalOnPhone.current?.album(album.id)?.let { "$it songs on this phone" }
    Box(modifier.testTag("album-${list.title}-${album.id}").semantics { contentDescription = itemLabel(album.name, album.artistName, part) }
        .albumCell(rating = 0, playing, resume).albumClicks(album, actions)) {
        ShelfCover(album, actions)
        CoverMark(playing, resume)
    }
}

@Composable
private fun ShelfCover(album: Album, actions: ShelfActions) =
    CoverImage(actions.fetcher, album.artworkId, Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)))

@Composable
private fun Modifier.albumClicks(album: Album, actions: ShelfActions): Modifier {
    val menus = LocalItemMenus.current
    return combinedClickable(onClick = { actions.openAlbum(album) }, onClickLabel = "Open album", onLongClickLabel = "Album actions",
        onLongClick = { menus?.album(album) })
}
