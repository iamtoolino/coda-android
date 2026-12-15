package dev.coda.android.ui.library

import dev.coda.core.library.songCount
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.coda.android.R
import dev.coda.android.artwork.CoverArtFetcher
import dev.coda.android.artwork.CoverImage
import dev.coda.android.artwork.CoverPlaceholder
import dev.coda.android.ui.common.*
import dev.coda.android.ui.theme.AccentState
import dev.coda.android.ui.theme.Base
import dev.coda.android.ui.theme.DyeMiddleStop
import dev.coda.android.ui.theme.composeColor
import dev.coda.android.ui.theme.srgbLerp
import dev.coda.core.accent.ArtistBackdrop
import dev.coda.core.subsonic.Album
import dev.coda.core.subsonic.Artist
import dev.coda.core.subsonic.DiscographyLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun ArtistName(name: String, max: Float, min: Float, modifier: Modifier = Modifier) {
    val large = LocalDensity.current.fontScale > 1.3f
    val style = TextStyle(color = LibText1, fontWeight = FontWeight(800), fontSize = max.sp, lineHeight = (max + 4).sp, letterSpacing = (-0.5).sp)
    // The block is always as tall as one line at the largest step (measured with the same style), so the
    // auto-size step the name lands on, and so its length, never changes the header height. A smaller step sits at the
    // bottom, next to the meta line.
    val oneLine = rememberTextMeasurer().measure("A", style, maxLines = 1).size.height
    Box(modifier.heightIn(min = with(LocalDensity.current) { oneLine.toDp() }), contentAlignment = Alignment.BottomStart) {
        // One line, stepped down to fit; above 130 % font the name may wrap to two lines instead.
        BasicText(name, Modifier.testTag("artistName").semantics { heading() }, style = style,
            maxLines = if (large) 2 else 1, overflow = TextOverflow.Ellipsis,
            autoSize = if (large) null else TextAutoSize.StepBased(min.sp, max.sp, 1.sp))
    }
}

/** The banner image's vertical alignment; the Photo-matched colour and the photo years sample the same crop. */
private const val BannerBiasY = -.33f
/** The banner's drawn height; the photo colours sample its visible window. */
private const val BannerHeightDp = 300
/** The banner monogram's size to the banner's width on a 412 dp phone: a square's initials keep that proportion. */
private const val MonogramToBanner = 190f / 412f
/** Neutral avatar (pinned bar, no photo): #26292E with white initials, no accent. */
private val NeutralAvatar = AccentState(LibText1, LibText1, LibText1, Base, Color(0xFF26292E), Color(0xFF26292E))
/** Timeline years without a photo colour (DS-11 grey): the on-surface text at 62 %. */
private val GreyYears = LibText1.copy(alpha = .62f)

/** Test hooks: the artist page's page colour (ARGB) as drawn at the top, and the year colour (ARGB with alpha). */
val ArtistPageColorKey = SemanticsPropertyKey<Int>("ArtistPageColor")
internal val ArtistYearColorKey = SemanticsPropertyKey<Int>("ArtistYearColor")

/** The colours the artist photo gives the page: DS-11 Photo-matched [page] and AR-3 [years] (null: no usable pixels). */
private data class PhotoLook(val page: Color, val years: Color?)

/**
 * Photo-matched colour and AR-3 photo years per decoded artist image (keyed by the fetcher's bitmap, so a
 * refreshed image or another server never reuses a stale colour), so a revisited artist opens in its colours without a
 * fade. Derived off the main thread.
 */
private object ArtistPhotoColors {
    private val looks = java.util.WeakHashMap<android.graphics.Bitmap, PhotoLook>()
    private fun art(id: String) = dev.coda.android.artwork.CoverArt(id, 1440)
    fun cached(fetcher: CoverArtFetcher, id: String): PhotoLook? =
        fetcher.cached(art(id))?.let { bitmap -> synchronized(looks) { looks[bitmap] } }
    /**
     * The banner's visible window (same 1440 px image, crop and bias as the banner): bottom edge and whole-photo accent.
     * Once the photo is in hand, the look derived earlier for it at this view size comes from `library.db`
     * ([store]; forgotten when the photo is refreshed), else it is derived and stored there.
     */
    suspend fun derive(fetcher: CoverArtFetcher, artistId: String, id: String, viewWidth: Int, viewHeight: Int,
                       store: dev.coda.core.library.LibraryStore?): PhotoLook = withContext(Dispatchers.Default) {
        val bitmap = fetcher.bitmap(art(id))
        synchronized(looks) { looks[bitmap] }?.let { return@withContext it }
        store?.let { it.awaitWrites(); it.look(id, viewWidth, viewHeight) }?.let { saved ->
            val look = PhotoLook(Color(saved.page), saved.years?.let { Color(it) })
            synchronized(looks) { looks[bitmap] = look }
            return@withContext look
        }
        val source = if (bitmap.config == android.graphics.Bitmap.Config.HARDWARE) bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else bitmap
        val width = minOf(64, source.width).coerceAtLeast(1)
        val height = (source.height.toLong() * width / source.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
        val small = android.graphics.Bitmap.createScaledBitmap(source, width, height, true)
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        if (small !== bitmap && small !== source) small.recycle()
        if (source !== bitmap) source.recycle()
        val page = ArtistBackdrop.photoPage(pixels, width, height, viewWidth, viewHeight, BannerBiasY).composeColor()
        val years = ArtistBackdrop.photoYears(ArtistBackdrop.photoAccent(pixels, width, height, viewWidth, viewHeight, BannerBiasY))
        val look = PhotoLook(page, years?.composeColor())
        synchronized(looks) { looks[bitmap] = look }
        store?.saveLook(dev.coda.core.library.LibraryStore.PhotoLook(artistId, id, viewWidth, viewHeight, look.page.toArgb(), look.years?.toArgb()))
        look
    }
}

/**
 * The artist page's colours (AR-3 Artist-photo): the page colour (DS-11 Photo-matched, graphite without a photo) and the
 * Timeline year colour (the photo accent's text role at 72 %; grey without a photo colour). Animated like the accent, so a late photo fades in.
 */
@Composable
private fun rememberArtistColors(artist: Artist?, fetcher: CoverArtFetcher): Pair<State<Color>, State<Color>> {
    val graphite = ArtistBackdrop.Graphite.composeColor()
    val photoId = artist?.coverArt
    // The portrait phone's banner in every orientation, so the page never changes colour when the phone is turned; the square photo on large windows.
    val viewWidth = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp.let { if (it >= 600) BannerHeightDp else it }
    val revision by fetcher.revision.collectAsState()
    val store = (androidx.compose.ui.platform.LocalContext.current.applicationContext as? dev.coda.android.CodaApp)?.library
    val photo by produceState(photoId?.let { ArtistPhotoColors.cached(fetcher, it) }, fetcher, photoId, viewWidth, revision) {
        if (photoId == null) { value = null; return@produceState }
        value = ArtistPhotoColors.cached(fetcher, photoId) ?: try { ArtistPhotoColors.derive(fetcher, artist?.id.orEmpty(), photoId, viewWidth, BannerHeightDp, store) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
    }
    val yearAlpha = ArtistBackdrop.YEAR_ALPHA.toFloat()
    val page = photo?.page ?: graphite
    val years = photo?.years?.copy(alpha = yearAlpha) ?: GreyYears
    val spec = tween<Color>(450, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))
    return animateColorAsState(page, spec, label = "Artist page") to animateColorAsState(years, spec, label = "Artist years")
}

/**
 * The sheet opened from the artist page wears the artist colour, the page's view accent (the Timeline's [years] colour made
 * opaque, as the rating badges use it). Its fill is that colour; the text on it is dark or white by the fill's lightness.
 */
private fun artistMenuColors(years: Color): dev.coda.android.ui.menu.MenuColors {
    val colour = years.copy(alpha = 1f)
    val onFill = if (colour.luminance() > 0.46f) Color.Black.copy(alpha = 0.82f) else Color.White
    return dev.coda.android.ui.menu.MenuColors(colour, onFill, colour)
}

/** The page gradient of the mockup: [top] → lerp(base, top, [middle]) at the dye's middle stop → base by 640 dp. */
private fun Modifier.artistBackdrop(top: () -> Color, middle: Float) = drawBehind {
    drawRect(Base)
    val color = top()
    drawRect(Brush.verticalGradient(0f to color, DyeMiddleStop to srgbLerp(Base, color, middle), 1f to Base,
        endY = dev.coda.core.accent.OneVoice.PageFadeDp.dp.toPx()))
}

/**
 * The artist / discography page (DS-11 Stage, AR-3 Timeline): the Stage banner and name, then the
 * "Discography" heading with the sort control and one Timeline row per release (the same rows for 1, few and many
 * releases), then "Appears on" in the same rows. No divider line. The page colour and the year colour come from the
 * artist photo (AR-3 Artist-photo); the dock keeps the accent. Best of, Play newest (or Play for one release), Shuffle and
 * Add to queue live in ⋮. Every window wider than phone portrait frames a square photo instead of the banner (BP-U-81).
 */
@Composable fun ArtistScreen(state: LibraryState, fetcher: CoverArtFetcher,
    newest: Boolean, sort: () -> Unit, back: () -> Unit, retry: () -> Unit,
    open: (Album) -> Unit) {
    val page = state.artist
    val layout = state.projection.layout(newest)
    val albums = layout.albums
    val appearances = state.projection.appearancesLayout(newest)
    val wide = wideDetail()
    val cover = if (wide?.shape == WindowShape.PhoneLandscape) 88.dp else 112.dp
    val (pageColor, yearColor) = rememberArtistColors(page?.artist, fetcher)
    // From the 130 % font step on, the years move above the rows ("Years above"), so the title keeps the full
    // width; at 130 % a 4-digit year in the app font no longer fits the 46 dp column (Android's steps: 1.15, 1.3, 1.5…).
    val yearsAbove = LocalDensity.current.fontScale > 1.2f
    // The way back's cross-fade keeps the same release in view (by its key: the phone has fewer of them).
    val list = dev.coda.android.ui.offline.rememberAnchoredListState { key ->
        val appearance = (key as? String)?.removePrefix("appearance-")?.takeIf { it != key }
        when {
            key == "header" -> 0
            key == "appearsOn" -> (1 + albums.size).takeIf { appearances.albums.isNotEmpty() }
            appearance != null -> appearances.albums.indexOfFirst { it.id == appearance }.takeIf { it >= 0 }?.let { 2 + albums.size + it }
            else -> albums.indexOfFirst { it.id == key }.takeIf { it >= 0 }?.let { 1 + it }
        }
    }
    // The screen's view model doesn't outlive the activity (ScreenModels), so after a rotation or recreation the
    // discography loads again and the first, item-less layout clamps the restored scroll position. Keep the restored
    // position and apply it once the releases are back.
    var restore by remember { mutableStateOf(list.firstVisibleItemIndex.takeIf { it > 0 }?.let { it to list.firstVisibleItemScrollOffset }) }
    LaunchedEffect(restore, page != null) {
        val (index, offset) = restore ?: return@LaunchedEffect
        if (page == null) return@LaunchedEffect
        list.scrollToItem(index, offset); restore = null
    }
    val density = LocalDensity.current
    // The bar's bottom: where a wide page's content starts, else 56 dp under the status bar.
    val barBottom = with(density) { (wide?.top ?: (statusBarTop() + 56.dp)).toPx() }
    // The name's bottom inside the header item. Pinning reads it against the list's scroll offset: the header's own
    // global position isn't reported when only the lazy list's placement moves it (a short list that never scrolls the
    // header out kept the bar pinned after scrolling back to the top).
    var nameBottom by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val pinned by remember(barBottom) { derivedStateOf { list.firstVisibleItemIndex > 0 ||
        nameBottom - list.firstVisibleItemScrollOffset < barBottom } }
    // A wide page measures the name with the list's top padding, as the album page does its title block.
    val space = remember { ItemSpace() }
    space.top = wide?.let { with(density) { it.top.toPx() } } ?: 0f
    val menus = dev.coda.android.ui.menu.LocalItemMenus.current
    // The page's ⋮ opens the one artist sheet.
    val openMenu = { page?.let { menus?.artist(it.artist, { artistMenuColors(yearColor.value) }) }; Unit }
    val overflow: @Composable () -> Unit = {
        IconButton(openMenu, Modifier.testTag("artistMenu"), enabled = page != null) { Icon(Icons.Default.MoreVert, "Artist actions") }
    }
    /** The header item: its [lead] (banner and name, or the wide header), then the load states and the Discography heading. */
    @Composable fun Header(modifier: Modifier = Modifier, lead: @Composable () -> Unit) {
        Column(modifier) {
            lead()
            if (page == null && state.failed) dev.coda.android.ui.offline.CantLoadBlock("Couldn't load artist",
                if (state.offline) "You're offline and this artist isn't saved on this phone." else "Check your connection and try again.", retry)
            if (page != null) {
                if (albums.isEmpty()) Text("No albums by this artist in your library", Modifier.padding(horizontal = TextInset, vertical = 8.dp))
                // The heading row sits 26 dp under the meta line; the rows start 6 dp below it (12 dp row gap, so 10 + 12).
                else DiscographyHeading("Discography", Modifier.padding(bottom = if (yearsAbove) 0.dp else 10.dp).testTag("artistDiscographyHeader")) {
                    TimelineSort(newest, sort)
                }
            }
        }
    }
    /** Everything after the header, the same in every layout: the Timeline, then "Appears on". */
    val releases: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        if (page == null && state.loading) items(4) { SkeletonRow(yearsAbove, cover) }
        itemsIndexed(albums, key = { _, album -> album.id }) { index, album ->
            TimelineRow(album, layout.yearLabels[index], { yearColor.value }, yearsAbove, null, fetcher, open, cover)
        }
        if (appearances.albums.isNotEmpty()) {
            item(key = "appearsOn") { DiscographyHeading("Appears on", Modifier.padding(top = if (yearsAbove) 12.dp else 16.dp).testTag("artistAppearsOn")) {} }
            itemsIndexed(appearances.albums, key = { _, album -> "appearance-${album.id}" }) { index, album ->
                TimelineRow(album, appearances.yearLabels[index], { yearColor.value }, yearsAbove, album.artistName.takeIf { it.isNotBlank() },
                    fetcher, open, cover, tag = "artist-appearance-${album.id}")
            }
        }
    }
    val bottom = dev.coda.android.ui.shell.LocalDockPadding.current + 16.dp
    Box(Modifier.fillMaxSize().artistBackdrop({ pageColor.value }, .45f).pageSemantics(page?.artist?.name ?: "Artist").testTag("artistBackdrop").semantics {
        set(ArtistPageColorKey, pageColor.value.toArgb()); set(ArtistYearColorKey, yearColor.value.toArgb())
    }) {
        if (wide != null) {
            val photo: @Composable (Modifier) -> Unit = { modifier ->
                Box(modifier.framedArt().testTag("artistPhoto")) {
                    CoverPlaceholder(missing = false)
                    page?.artist?.let { ArtistPhoto(it, fetcher, Modifier.fillMaxSize()) { ArtistMonogram(it, Modifier.fillMaxSize(), wide.art) } }
                }
            }
            WideDetailLayout(wide, back, openMenu, "Artist actions", "artistMenu", menuEnabled = page != null,
                list = list, barShown = pinned, art = photo) {
                LazyColumn(Modifier.fillMaxSize().testTag("discography"), state = list,
                    contentPadding = PaddingValues(start = wide.listStart, end = wide.listEnd, top = wide.top, bottom = bottom),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item(key = "header") {
                        Header(Modifier.onPlaced(space::item)) {
                            WideDetailHeader(wide, photo) {
                                Column(Modifier.padding(horizontal = TextInset)) {
                                    if (page?.artist == null && state.loading) { DelayedProgress(true); SkeletonText() }
                                    page?.artist?.let { artist ->
                                        ArtistIdentity(artist, albums, DetailType.of(wide.shape, name = true).titleSp, kicker = false) { name ->
                                            space.part("name", name) { _, bottom -> nameBottom = bottom }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    releases()
                }
                // The bar spans the scrolling column; Back and ⋮ stay above it.
                ArtistPinnedBar(pinned && page != null, page?.artist, fetcher, { pageColor.value }, WideTopRow,
                    Modifier.height(wide.top), PageSides(wide.barStart, wide.barEnd))
            }
            return@Box
        }
        LazyColumn(Modifier.fillMaxSize().testTag("discography"), state = list,
            contentPadding = PaddingValues(bottom = bottom), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(key = "header") { Header { StageHeader(page?.artist, state, albums, fetcher) { nameBottom = it } } }
            releases()
        }
        // Glass back and overflow over the banner until the pinned bar takes over.
        if (!pinned) {
            // 40 dp glass circles with 48 dp hit areas, as on the album page.
            // Back and the menu are read before the timeline they are drawn over.
            StageBackButton(back, Modifier.statusBarsPadding().pageHeader())
            Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(4.dp).size(48.dp).pageHeader(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(40.dp).background(Color.Black.copy(alpha = .36f), CircleShape))
                overflow()
            }
        }
        ArtistPinnedBar(pinned && page != null, page?.artist, fetcher, { pageColor.value }, 56.dp,
            leading = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }, trailing = overflow)
    }
}

/**
 * The bar that takes over once the name has scrolled under it: the page colour with a 1 dp rule at its foot, then the
 * 32 dp avatar and the name between [leading] and [trailing], in a [row] under the status bar, [sides] free.
 */
@Composable
private fun ArtistPinnedBar(visible: Boolean, artist: Artist?, fetcher: CoverArtFetcher, color: () -> Color, row: Dp, modifier: Modifier = Modifier,
    sides: PageSides = PageSides(0.dp, 0.dp), leading: @Composable () -> Unit = {}, trailing: @Composable () -> Unit = {}) {
    AnimatedVisibility(visible, Modifier.pageHeader(), enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
        Box(modifier.fillMaxWidth().drawBehind { drawRect(color()) }.drawWithContent {
            drawContent(); drawRect(LibOutline, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
        }.testTag("artistPinnedBar")) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().height(row).padding(start = sides.start, end = sides.end), verticalAlignment = Alignment.CenterVertically) {
                leading()
                artist?.let { ArtistAvatar(it, fetcher, 32.dp, NeutralAvatar) }
                Text(artist?.name.orEmpty(), Modifier.weight(1f).padding(start = 12.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    color = LibText1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                trailing()
            }
        }
    }
}

/** "Discography" / "Appears on" heading row on the 20 dp text edge (20 sp bold), with an optional trailing control. */
@Composable
private fun DiscographyHeading(title: String, modifier: Modifier, trailing: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth().padding(start = TextInset, end = 12.dp, top = 26.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = LibText1,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

/** Sort control: "Newest first" / "Oldest first" with the sort glyph, white, no accent, 48 dp tall. */
@Composable
private fun TimelineSort(newest: Boolean, sort: () -> Unit) {
    val state = if (newest) "Sorted newest first" else "Sorted oldest first"
    val action = if (newest) "sort oldest first" else "sort newest first"
    Row(Modifier.testTag("artistSort").heightIn(min = 48.dp).clickable(onClick = sort)
        .clearAndSetSemantics { contentDescription = state; role = Role.Button; onClick(action) { sort(); true } }
        .padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.AutoMirrored.Filled.Sort, null, Modifier.size(18.dp), tint = LibText1)
        Text(if (newest) "Newest first" else "Oldest first", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = LibText1, maxLines = 1)
    }
}

/**
 * One AR-3 Timeline row (DS-15 "Compact years", PF-9b covers): a 46 dp year column ([year] only on the first row of a year, 15 sp, weight 800,
 * in [yearColor], read at draw time) on the cover's top line, a [cover] of 112 dp (88 in phone landscape) with the rating badge (Medium, in the artist colour: the page's view
 * accent), the title in 16 sp on up to two lines and the meta line "[artist ·] type · N songs". [yearsAbove] (font
 * above 130 %) puts the year on its own line instead.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimelineRow(album: Album, year: String?, yearColor: () -> Color, yearsAbove: Boolean, artist: String?,
    fetcher: CoverArtFetcher, open: (Album) -> Unit, cover: Dp,
    tag: String = "artist-album-${album.id}") {
    val menus = dev.coda.android.ui.menu.LocalItemMenus.current
    @Composable fun Year(modifier: Modifier) = androidx.compose.foundation.text.BasicText(year.orEmpty(), modifier.testTag("artistYear-${album.id}"),
        style = Tabular.copy(fontSize = 15.sp, fontWeight = FontWeight(800), letterSpacing = (-0.15).sp),
        maxLines = 1, softWrap = false, color = yearColor)
    Column {
        if (yearsAbove && year != null) Year(Modifier.padding(start = TextInset, top = 12.dp, bottom = 8.dp).semantics { heading() })
        val rating = currentRating(album.id, album.userRating)
        Row(Modifier.fillMaxWidth().testTag(tag).combinedClickable(onClick = { open(album) }, onClickLabel = "Open album", onLongClickLabel = "Album actions",
                // The album sheet; Go to artist is hidden on the artist's own releases (shown for appearances).
                onLongClick = { menus?.album(album, dev.coda.android.ui.menu.AlbumMenuContext(onArtistPage = artist == null)) })
            // The year (when the row does not show it) and the badge's rating, after the title.
            .semantics { listOfNotNull(if (year == null) album.year?.toString() else null, albumCellState(rating)).takeIf { it.isNotEmpty() }
                ?.let { stateDescription = it.joinToString(", ") } }
            .padding(horizontal = TextInset).heightIn(min = cover), verticalAlignment = Alignment.CenterVertically) {
            // Year, cover and the title/meta column are centred on the cover (PO pick "Centred, 500").
            if (!yearsAbove) Year(Modifier.width(46.dp))
            Box(Modifier.testTag("artistCover-${album.id}")) {
                CoverImage(fetcher, album.artworkId, Modifier.size(cover).clip(RoundedCornerShape(10.dp)))
                TimelineBadge(rating, yearColor)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(album.name, Modifier.testTag("artistTitle-${album.id}"), fontSize = 16.sp, lineHeight = 20.sp,
                    fontWeight = FontWeight(500), color = LibText1, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 2.dp).testTag("artistMeta-${album.id}"), verticalAlignment = Alignment.CenterVertically) {
                    val type = dev.coda.core.library.ReleaseTypeLabel.of(album.releaseTypes)
                    // Offline, a partial album says how much of it is here ("7 of 12").
                    val songs = dev.coda.android.ui.offline.LocalOnPhone.current?.album(album.id)
                        ?: album.songCount?.let { songCount(it) }
                    Text(listOfNotNull(artist, type, songs).joinToString(" · "), Modifier.weight(1f, fill = false), fontSize = 13.sp,
                        color = LibText2, maxLines = 1, overflow = TextOverflow.Ellipsis, style = Tabular)
                }
            }
        }
    }
}

/**
 * The Timeline cover's rating badge (Medium) in the artist colour, the artist page's view accent ([yearColor] made opaque). Its own small
 * scope: while the artist colour fades in, only this badge recomposes, never the row.
 */
@Composable
private fun BoxScope.TimelineBadge(rating: Int, yearColor: () -> Color) {
    if (rating <= 0) return
    CompositionLocalProvider(dev.coda.android.ui.theme.LocalViewAccentOverride provides yearColor().copy(alpha = 1f)) {
        AlbumRatingBadge(rating, BadgeSize.Medium)
    }
}

/** A loading Timeline row: the year column, a [cover] and two text lines. */
@Composable
private fun SkeletonRow(yearsAbove: Boolean, cover: Dp) {
    Row(Modifier.fillMaxWidth().padding(horizontal = TextInset).height(cover), verticalAlignment = Alignment.CenterVertically) {
        if (!yearsAbove) Spacer(Modifier.width(46.dp))
        Skeleton(Modifier.size(cover), radius = 10)
        SkeletonText(Modifier.weight(1f).padding(start = 14.dp))
    }
}

/** Stage: a 272 dp banner from the artist image (or cropped initials), then the name block. */
@Composable
private fun StageHeader(artist: Artist?, state: LibraryState, albums: List<Album>, fetcher: CoverArtFetcher, nameBottom: (Float) -> Unit) {
    // Banner (300 dp image melting into the page) behind a name block at 196 dp; the header is 272 dp tall unless a
    // wrapped name (above 130 % font) needs more.
    androidx.compose.ui.layout.Layout(content = {
        Box(Modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(0f to Color.Black, .5f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
        }) {
            artist?.let { ArtistPhoto(it, fetcher, Modifier.fillMaxSize()) { ArtistMonogram(it, Modifier.fillMaxWidth().height(272.dp)) } }
            Box(Modifier.fillMaxWidth().height(104.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .55f), Color.Transparent))))
            Box(Modifier.fillMaxWidth().padding(top = 150.dp).height(150.dp).background(Brush.verticalGradient(
                0f to Color.Transparent, .5f to Color.Black.copy(alpha = .28f), 1f to Color.Transparent)))
        }
        Column(Modifier.padding(horizontal = TextInset)) {
            if (artist == null && state.loading) { DelayedProgress(true); SkeletonText() }
            val top = with(LocalDensity.current) { 196.dp.toPx() }
            if (artist != null) ArtistIdentity(artist, albums, 32f, kicker = true) { nameBottom(top + it.positionInParent().y + it.size.height) }
        }
    }, modifier = Modifier.fillMaxWidth().testTag("artistStage")) { measurables, constraints ->
        val width = constraints.maxWidth
        val banner = measurables[0].measure(Constraints.fixed(width, 300.dp.roundToPx()))
        val text = measurables[1].measure(Constraints(maxWidth = width))
        val top = 196.dp.roundToPx()
        layout(width, maxOf(272.dp.roundToPx(), top + text.height + 6.dp.roundToPx())) {
            banner.place(0, 0); text.place(0, top)
        }
    }
}

/** The artist's photo; none, or one that failed to load, shows the [monogram]. A photo still loading is only the dark tile. */
@Composable
private fun ArtistPhoto(artist: Artist, fetcher: CoverArtFetcher, modifier: Modifier, monogram: @Composable BoxScope.() -> Unit) {
    if (artist.coverArt != null) CoverImage(fetcher, artist.coverArt, modifier.testTag("artistBanner"), 1440, BiasAlignment(0f, BannerBiasY), missing = monogram)
    else Box(modifier, content = monogram)
}

/**
 * No photo: the artist's initials in white at 7 % (no accent) at the bottom end of [modifier]'s box. The banner's are 190 dp and
 * cropped past its end; in a [square] photo's place they keep their proportion to the width and stay inside.
 */
@Composable
private fun ArtistMonogram(artist: Artist, modifier: Modifier, square: Dp? = null) {
    val size = square?.let { it * MonogramToBanner } ?: 190.dp
    val end = if (square == null) 18.dp else 0.dp
    val sp = with(LocalDensity.current) { size.toSp() }
    Box(modifier.clipToBounds().testTag("artistBannerInitials")) {
        Text(initials(artist.name), Modifier.align(Alignment.BottomEnd).offset(end, 34.dp * (size / 190.dp)).wrapContentSize(unbounded = true).clearAndSetSemantics { },
            fontSize = sp, lineHeight = sp, fontWeight = FontWeight(800), color = Color.White.copy(alpha = .07f), maxLines = 1, softWrap = false)
    }
}

/** The name, stepped down from [max] to fit, and the meta line (with the genre). [name] gets the name's coordinates once placed. */
@Composable
private fun ArtistIdentity(artist: Artist, albums: List<Album>, max: Float, kicker: Boolean, name: (androidx.compose.ui.layout.LayoutCoordinates) -> Unit) {
    val years = albums.mapNotNull { it.releaseYear }
    val span = if (years.isEmpty()) null else if (years.min() == years.max()) "${years.min()}" else "${years.min()}–${years.max()}"
    val releases = pluralStringResource(R.plurals.releases, albums.size, albums.size)
    // The banner places the name by an empty line above it, which follows the font scale.
    if (kicker) {
        val line = rememberTextMeasurer().measure("ARTIST", LocalTextStyle.current.merge(
            TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp))).size.height
        Spacer(Modifier.height(with(LocalDensity.current) { line.toDp() }))
    }
    ArtistName(artist.name, max, 22f, Modifier.onPlaced(name))
    Text(listOfNotNull(releases, span, artist.genre?.takeIf { it.isNotBlank() }).joinToString(" · "), fontSize = 13.sp,
        color = LibText2, style = Tabular, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/**
 * Stage's glass back button: a 40 dp circle centred in a 48 dp slot (same place as the overflow button on the other
 * side). The whole circle is the ripple; the 48 dp slot is the touch target.
 */
@Composable
internal fun StageBackButton(back: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.padding(4.dp).size(48.dp).testTag("stageBackSlot"), contentAlignment = Alignment.Center) {
        GlassIconButton(back, size = 40.dp) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LibText1)
        }
    }
}
