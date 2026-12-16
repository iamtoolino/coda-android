package dev.coda.android.ui.album

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import dev.coda.android.artwork.*
import dev.coda.android.ui.shell.aboveDock
import dev.coda.android.ui.theme.AccentState
import dev.coda.android.ui.theme.SleeveFade
import dev.coda.android.ui.theme.pageBackdrop
import dev.coda.core.library.AlbumRow
import dev.coda.core.library.AlbumSections
import dev.coda.core.subsonic.Album
import dev.coda.core.sync.resumeProgress
import dev.coda.android.ui.common.*
import kotlinx.coroutines.launch

/** Applied (not state-read inside semantics) so lazy-item semantics invalidation never walks an unattached child. */
private val HideFromTalkBack = Modifier.semantics { hideFromAccessibility() }

val PlayFillKey = SemanticsPropertyKey<Int>("PlayFillArgb")
var SemanticsPropertyReceiver.playFillArgb by PlayFillKey

/**
 * A page opened from a list that never held the album starts with a stub that has no cover id. Until the page has
 * loaded (or failed) that "no cover" is only "not known yet", so the header shows the loading tile, not the logo.
 */
internal fun albumCoverPending(coverArt: String?, state: AlbumState) = coverArt == null && state.page == null && !state.failed

@Composable
fun AlbumScreen(album: Album, state: AlbumState, fetcher: CoverArtFetcher, accent: AccentState,
    currentId: String?, playing: Boolean, ready: Boolean, back: () -> Unit, retry: () -> Unit, play: (Int) -> Unit, toggle: () -> Unit,
    artist: (String) -> Unit = {},
    /** The song the album continues with, if it was left unfinished, and Continue from that song's index. */
    resumeSongId: String? = null, resumePlay: (Int) -> Unit = {},
    ) {
    val detail = state.page?.album ?: album
    val songs = state.page?.songs.orEmpty()
    val rows = remember(songs) { AlbumSections.rows(songs) }
    val ownsPlayback = songs.any { "song/${it.id}" == currentId }
    val artistTarget = detail.artistId ?: detail.artists?.firstOrNull()?.id
    val onPhone = dev.coda.android.ui.offline.LocalOnPhone.current
    // Offline, Continue is offered only when the track it resumes is on the phone (one rule with the ⋮ sheet).
    val resumeIndex = albumResumeIndex(songs.map { it.id }, resumeSongId, currentId, onPhone?.let { it::has })
    val button = albumButton(ownsPlayback && playing, resumeIndex)
    val resumeFraction = remember(songs, resumeSongId) { resumeSongId?.let { resumeProgress(songs, it) }?.fraction ?: 0f }
    val continueLabel = songs.getOrNull(resumeIndex)?.let { "Continue album, song ${resumeIndex + 1}, ${it.title}" }.orEmpty()
    val onButton = { if (ownsPlayback) toggle() else if (button == AlbumButton.CONTINUE) resumePlay(resumeIndex) else play(0) }
    val menus = dev.coda.android.ui.menu.LocalItemMenus.current
    val notice = dev.coda.android.ui.offline.LocalPhoneNotice.current
    // The way back's cross-fade keeps the same row in view.
    // By key, as the Albums grid, since the tracks here differ by side.
    val list = dev.coda.android.ui.offline.rememberAnchoredListState { key -> albumListIndex(rows, key) }
    val scope = rememberCoroutineScope()
    // Publish the sleeve and play button, so Now Playing can open and close in place over this page.
    val stage = dev.coda.android.ui.player.LocalAlbumStage.current
    val stagePage = remember(album.id) { dev.coda.android.ui.player.AlbumStage.Page(album.id) }
    stagePage.scrolled = { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0 }
    stagePage.scrollToTop = { list.scrollToItem(0) }
    if (stage != null) DisposableEffect(stage, stagePage) { stage.register(stagePage); onDispose { stage.unregister(stagePage) } }
    fun rootRect(coordinates: androidx.compose.ui.layout.LayoutCoordinates) =
        androidx.compose.ui.geometry.Rect(coordinates.positionInRoot(), androidx.compose.ui.geometry.Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat()))
    val actionsEnabled = ready && songs.isNotEmpty()
    val snackbar = remember { SnackbarHostState() }
    // The header has no room for the rating's error line, so a failed save is told through the snackbar.
    val ratingState = dev.coda.android.ui.library.LocalLibraryActions.current?.ratings?.collectAsState()?.value
    val ratingFailed = ratingState?.failed == true && ratingState.failedId == detail.id
    LaunchedEffect(ratingFailed, ratingState) {
        if (ratingFailed) { snackbar.currentSnackbarData?.dismiss(); snackbar.showNotice("Couldn't save rating. Try again.") }
    }
    var playTop by remember(detail.id) { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    var titleTop by remember(detail.id) { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    // Document-space bottoms of the hero controls the opaque bar can cover (for TalkBack, see below).
    var playBottom by remember(detail.id) { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    var titleBottom by remember(detail.id) { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    var infoBottom by remember(detail.id) { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    var infoTop by remember(detail.id) { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
    // Framed beside or above the songs in every window wider than phone portrait (BP-U-81); its bar ends where the cover starts.
    val wide = wideDetail()
    val type = DetailType.of(wide?.shape)
    val barHeight = wide?.top ?: dev.coda.android.ui.common.collapsedBarHeight()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val barBottom = with(density) { barHeight.toPx() }
    // Store document coordinates while the hero is composed; they survive lazy-item disposal.
    val space = remember { ItemSpace() }
    space.top = with(density) { (wide?.top ?: 0.dp).toPx() }
    val surfaceVisible by remember(barBottom) { derivedStateOf {
        list.firstVisibleItemIndex > 0 || (list.firstVisibleItemScrollOffset > 0 &&
            list.firstVisibleItemScrollOffset >= minOf(playTop, titleTop) - barBottom)
    } }
    // Header controls scrolled fully under the opaque bar must not stay focusable for TalkBack.
    fun covered(bottom: Float) = list.firstVisibleItemIndex > 0 ||
        (list.firstVisibleItemScrollOffset > 0 && list.firstVisibleItemScrollOffset >= bottom - barBottom)
    val playCovered by remember(barBottom) { derivedStateOf { covered(playBottom) } }
    // The title sits at Play's height. The pinned title fades in once the real title (measured) is fully under the bar,
    // so the page never shows two titles; the pinned Play follows once the real Play is fully under it.
    val titleVisible by remember(barBottom) { derivedStateOf { covered(titleBottom) } }
    val playVisible by remember(barBottom) { derivedStateOf { covered(playBottom) } }
    val titleCovered by remember(barBottom) { derivedStateOf { covered(titleBottom) } }
    val infoCovered by remember(barBottom) { derivedStateOf { covered(infoBottom) } }
    // Rows of the block go under the bar one by one: the artist link first, then the meta line and stars.
    val (artistRowBottom, metaRowBottom) = with(density) { albumRowBottomsPx(type) }
    val rowCover by remember(barBottom, artistRowBottom, metaRowBottom) { derivedStateOf {
        AlbumRowCover(covered(infoTop + artistRowBottom), covered(infoTop + metaRowBottom))
    } }
    val reducedMotion = !android.animation.ValueAnimator.areAnimatorsEnabled()
    val surfaceAlpha = dev.coda.android.ui.common.collapsedBarAlpha(surfaceVisible, "Album header surface")
    val titleAlpha by animateFloatAsState(if (titleVisible) 1f else 0f,
        tween(if (reducedMotion) 0 else 150, easing = LinearEasing), label = "Album header title")
    val playAlpha by animateFloatAsState(if (playVisible) 1f else 0f,
        tween(if (reducedMotion) 0 else 150, easing = LinearEasing), label = "Album header play")
    // The cover: phone portrait's full-width sleeve or the framed one. Both publish their place for Now Playing.
    @Composable fun Cover(modifier: Modifier) {
        // Like the artist banner, no logo while the cover id is still unknown; the tile, then the cover's fade.
        if (albumCoverPending(detail.coverArt, state)) Box(modifier.testTag("albumHeaderFullBleed")) { CoverPlaceholder(missing = false) }
        else CoverImage(fetcher, detail.artworkId, modifier.testTag("albumHeaderFullBleed"), 1440)
    }
    val framedCover: @Composable (Modifier) -> Unit = { modifier ->
        // Hidden while Now Playing's framed cover moves from or onto it: the two stand at different rects, so no crossfade.
        Cover(modifier.graphicsLayer { alpha = if (stage?.covers(stagePage) == true) 0f else 1f }.framedArt()
            .onGloballyPositioned { stagePage.sleeve = rootRect(it) })
    }
    /** Title, artist, details and stars; the text stops [end] before the block's end. */
    @Composable fun TitleBlock(end: Dp, modifier: Modifier = Modifier) {
        Column(modifier) {
            AlbumInfo(detail, songs, accent, artistTarget, artist, Modifier.onPlaced { space.part("title", it) { top, bottom -> titleTop = top; titleBottom = bottom } }
                    .then(if (titleCovered) HideFromTalkBack else Modifier),
                Modifier.onPlaced { space.part("info", it) { top, bottom -> infoTop = top; infoBottom = bottom } }
                    .hiddenWhen(infoCovered), rowCover, type, end)
            // No download chip on the page; the ⋮ menu holds the state and the actions.
            // Never from the phone's copy, only from a live answer.
            dev.coda.android.ui.common.KeepOfflineSync("album/${detail.id}", songs, dev.coda.android.ui.offline.keepSyncFresh(state.loading, state.failed, onPhone), title = detail.name)
        }
    }
    @Composable fun PlayButton(modifier: Modifier) {
        AlbumPlayButton(button, resumeFraction, continueLabel, accent, actionsEnabled, onButton, big = true,
            modifier = modifier
                // Hidden while Now Playing's play button stands in for it (in place).
                .graphicsLayer { alpha = if (stage?.covers(stagePage) == true) 0f else 1f }
                .shadow(12.dp, albumButtonShape(button, big = true)).size(64.dp)
                .onPlaced { space.part("play", it) { top, bottom -> playTop = top; playBottom = bottom } }
                .onGloballyPositioned { stagePage.play = rootRect(it) }
                .testTag("playAlbum").semantics { playFillArgb = accent.fill.toArgb(); traversalIndex = 2f }.then(if (playCovered) HideFromTalkBack else Modifier))
    }
    /** The pinned bar's title and Play, over its surface. */
    @Composable fun PinnedRow(modifier: Modifier) {
        if (titleAlpha > 0f || playAlpha > 0f) {
            Row(modifier.then(dev.coda.android.ui.common.PageHeader),
                verticalAlignment = Alignment.CenterVertically) {
                if (titleAlpha > 0f) Text(detail.name, Modifier.weight(1f).padding(end = 8.dp).graphicsLayer { alpha = titleAlpha }
                    .then(if (titleVisible) Modifier else Modifier.clearAndSetSemantics { }).testTag("pinnedAlbumTitle"),
                    fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                else Spacer(Modifier.weight(1f))
                if (playAlpha > 0f) Box(Modifier.size(48.dp).graphicsLayer { alpha = playAlpha }
                    .then(if (playVisible) Modifier else Modifier.clearAndSetSemantics { }), contentAlignment = Alignment.Center) {
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        AlbumPlayButton(button, resumeFraction, continueLabel, accent, actionsEnabled && playVisible, onButton, big = false,
                            modifier = Modifier.size(40.dp).testTag("pinnedPlayAlbum"))
                    }
                }
            }
        }
    }
    // Everything after the header, the same rows in every layout.
    val songRows: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        if (state.failed && state.page == null) item {
            dev.coda.android.ui.offline.CantLoadBlock("Couldn't load songs", "Check your connection and try again.", retry)
        }
        if (state.loading && state.page == null) items(6) {
            SkeletonText(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 8.dp))
        }
        if (!state.loading && !state.failed && songs.isEmpty()) item {
            StateBlock(Icons.Default.MusicOff, "No songs", null)
        }
        items(rows, key = ::albumRowKey,
            contentType = { it::class }) { row ->
            if (row is AlbumRow.Disc) { DiscHeader(row, accent); return@items }
            val index = (row as AlbumRow.Track).index
            val song = row.song
            val current = currentId == "song/${song.id}"
            // Offline, a track not on the phone is dimmed only; a tap says why instead of playing.
            val missing = onPhone != null && !onPhone.has(song.id)
            val continues = index == resumeIndex
            Row(Modifier.padding(horizontal = 8.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(if (current) Color.White.copy(alpha = .07f) else Color.Transparent)
                .combinedClickable(enabled = ready || missing, onClickLabel = if (continues) "Continue" else "Play",
                    onClick = { if (missing) notice(dev.coda.android.ui.offline.NOT_ON_PHONE) else if (continues) resumePlay(index) else play(index) },
                    onLongClick = { menus?.track(song, dev.coda.android.ui.menu.TrackMenuContext(onAlbumPage = true)) },
                    onLongClickLabel = "Song actions").heightIn(min = 48.dp).padding(vertical = 8.dp, horizontal = 12.dp)
                .then(if (missing) Modifier.alpha(dev.coda.android.ui.offline.MISSING_ALPHA).semantics { stateDescription = dev.coda.android.ui.offline.NOT_ON_PHONE } else Modifier)
                .testTag("track-${song.id}"), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterEnd) {
                    if (current) Icon(Icons.AutoMirrored.Filled.VolumeUp, "Playing", Modifier.size(16.dp), tint = accent.text)
                    else Text("${song.track ?: index + 1}", color = Text3, fontSize = 13.sp)
                }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(song.title, fontSize = 15.sp, lineHeight = 19.sp, color = if (current) accent.text else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // The bookmark holds the song, not a place in it, so the row has no time to show. One line with the
                    // artist: the row keeps its height when the mark comes or goes.
                    val artist = song.artistName.takeIf { it != detail.artistName }
                    if (continues) Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = accent.text)) { append("Continue here") }
                        if (artist != null) append(" · $artist")
                    }, fontSize = 12.5.sp, lineHeight = 16.sp, color = Text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    else if (artist != null) Text(artist, fontSize = 12.5.sp, lineHeight = 16.sp, color = Text2,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                // One stop per row; the row's long-press action ("Song actions") opens the same sheet.
                IconButton(onClick = { menus?.track(song, dev.coda.android.ui.menu.TrackMenuContext(onAlbumPage = true)) },
                    Modifier.testTag("track-menu-${song.id}").decorative()) { Icon(Icons.Default.MoreVert, "Actions for ${song.title}") }
                TrackDuration(song.duration?.let { "${it/60}:${(it%60).toString().padStart(2, '0')}" }.orEmpty(), Text3, seconds = song.duration?.toLong())
            }
        }
    }
    val dockPadding = dev.coda.android.ui.shell.LocalDockPadding.current
    // One backdrop: the Now Playing page dye and glow, fixed behind the scrolling list.
    BoxWithConstraints(Modifier.fillMaxSize().pageBackdrop(accent)
        .then(dev.coda.android.ui.common.pageSemanticsOf(detail.name))) {
        val pageHeight = maxHeight
        val safe = pageSafeSides()
        if (wide != null) WideDetailLayout(wide, back, { menus?.album(detail) }, "Album actions", "albumMenu",
            list = list, barShown = surfaceVisible, art = framedCover) {
            LazyColumn(Modifier.fillMaxSize().testTag("albumScreen"), state = list, contentPadding = PaddingValues(start = wide.listStart,
                end = wide.listEnd, top = wide.top, bottom = dockPadding + 16.dp)) {
                item(key = "header") {
                    WideDetailHeader(wide, framedCover, Modifier.onPlaced(space::item).padding(bottom = 8.dp)) {
                        Box(Modifier.fillMaxWidth().semantics { isTraversalGroup = true }) {
                            TitleBlock(WideAlbumBlockEnd)
                            // Centred on the three text rows.
                            PlayButton(Modifier.align(Alignment.TopEnd).padding(top = ((albumTextHeight(type) - 64.dp) / 2).coerceAtLeast(0.dp), end = TextInset))
                        }
                    }
                }
                songRows()
            }
            dev.coda.android.ui.common.CollapsedBarSurface(accent, surfaceAlpha, "albumPinnedSurface", height = wide.top)
            PinnedRow(Modifier.fillMaxWidth().statusBarsPadding().height(WideTopRow).padding(start = wide.barStart, end = wide.barEnd))
        } else {
        LazyColumn(Modifier.fillMaxSize().testTag("albumScreen"), state = list, contentPadding = PaddingValues(bottom = dockPadding + 16.dp)) {
            item(key = "header") {
                // TalkBack order: title, artist link, meta, rating (the block, a traversal group), then Play.
                BoxWithConstraints(Modifier.fillMaxWidth().onPlaced(space::item).semantics { isTraversalGroup = true }) {
                    val width = maxWidth
                    val sleeveBottom = width
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).onGloballyPositioned { stagePage.sleeve = rootRect(it) }) {
                        Cover(Modifier.fillMaxSize())
                        Box(Modifier.fillMaxWidth().height(104.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .55f), Color.Transparent))))
                        // Fade into the backdrop colour at the sleeve's current edge, like Now Playing.
                        SleeveFade(accent, edge = {
                            if (list.firstVisibleItemIndex == 0) width.toPx() - list.firstVisibleItemScrollOffset else 0f
                        }, height = { pageHeight.toPx() }, fade = AlbumSleeveFade)
                    }
                    // The title block is centred on the Play button's centre (the sleeve's bottom edge), left of it;
                    // the track list starts right below. The block has a fixed height (see AlbumInfo).
                    TitleBlock(AlbumBlockEnd, Modifier.padding(top = sleeveBottom - albumTextHeight() / 2))
                    PlayButton(Modifier.align(Alignment.TopEnd).padding(top = sleeveBottom - PlayOverlap, end = 16.dp))
                }
            }
            songRows()
        }
        // A fixed copy takes over from the scrolling sleeve scrim from the first pixel.
        Box(Modifier.fillMaxWidth().height(104.dp).graphicsLayer {
            alpha = if (list.firstVisibleItemIndex > 0) 1f else
                (list.firstVisibleItemScrollOffset / with(density) { 104.dp.toPx() }).coerceIn(0f, 1f)
        }.background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .55f), Color.Transparent))))
        dev.coda.android.ui.common.CollapsedBarSurface(accent, surfaceAlpha, "albumPinnedSurface")
        PinnedRow(Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(start = 56.dp, end = 56.dp))
        // Back, the pinned title and the menu are read before the track list they are drawn over.
        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().then(dev.coda.android.ui.common.PageHeader)) {
            // Same 48 dp glass circle (fill and ripple) as the back button.
            // The album's ⋮ opens the one album sheet, as everywhere else.
            GlassIconButton({ menus?.album(detail) }, Modifier.padding(4.dp).testTag("albumMenu"), Color.Black.copy(alpha = .36f * (1f - surfaceAlpha))) { Icon(Icons.Default.MoreVert, "Album actions") }
        }
        }
        dev.coda.android.ui.common.CodaSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).aboveDock())
        if (state.loading && state.page == null) DelayedProgress(true, Modifier.statusBarsPadding())
        if (wide == null) GlassIconButton(back, Modifier.statusBarsPadding().padding(4.dp).then(dev.coda.android.ui.common.PageHeader), Color.Black.copy(alpha = .36f * (1f - surfaceAlpha))) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
        }
    }
}

private val Text3 = Color(0xFFF1F1EE).copy(alpha = .44f)

/** The track list's LazyColumn key of [row]. */
internal fun albumRowKey(row: AlbumRow): Any = when (row) { is AlbumRow.Disc -> "disc-${row.disc}"; is AlbumRow.Track -> row.song.id }

/**
 * This album list's index of a [key] seen on the other side of the phone/live cross-fade ([ScrollAnchor]).
 * The phone may have fewer tracks, so a row keeps its place by key, not index. The list: the header, then [rows]. Null: not in
 * this list.
 */
internal fun albumListIndex(rows: List<AlbumRow>, key: Any): Int? = when (key) {
    "header" -> 0
    else -> rows.indexOfFirst { albumRowKey(it) == key }.takeIf { it >= 0 }?.let { 1 + it }
}

/**
 * Play (circle), Continue (circle, a smaller play glyph inside a ring filled to [fraction]) or Pause (squircle): [big] the
 * header's 64 dp, else the pinned bar's 40 dp copy. The ring is decorative; [continueLabel] says where Continue starts.
 */
@Composable
private fun AlbumPlayButton(button: AlbumButton, fraction: Float, continueLabel: String, accent: AccentState, enabled: Boolean,
    act: () -> Unit, big: Boolean, modifier: Modifier) {
    val continues = button == AlbumButton.CONTINUE
    FilledIconButton(onClick = act, enabled = enabled, shape = albumButtonShape(button, big),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = accent.fill, contentColor = accent.onFill),
        modifier = modifier.then(if (continues && enabled) Modifier.semantics { onClick(label = "Continue", action = null) } else Modifier)) {
        Box(contentAlignment = Alignment.Center) {
            if (continues) {
                // The ring's centre line sits 6 dp (pinned 5) inside the button's edge; the indicator's size includes its stroke.
                val stroke = if (big) 3.dp else 2.5.dp
                CircularProgressIndicator({ fraction }, Modifier.size((if (big) 52.dp else 30.dp) + stroke).clearAndSetSemantics { },
                    color = LocalContentColor.current, strokeWidth = stroke, trackColor = LocalContentColor.current.copy(alpha = .3f), strokeCap = StrokeCap.Round, gapSize = 0.dp)
            }
            Icon(if (button == AlbumButton.PAUSE) Icons.Default.Pause else Icons.Default.PlayArrow,
                when (button) { AlbumButton.PAUSE -> "Pause album"; AlbumButton.CONTINUE -> continueLabel; AlbumButton.PLAY -> "Play album" },
                Modifier.size(if (big) (if (continues) 26.dp else 30.dp) else (if (continues) 20.dp else 24.dp)))
        }
    }
}

private fun albumButtonShape(button: AlbumButton, big: Boolean) =
    RoundedCornerShape(if (button == AlbumButton.PAUSE) (if (big) 22.dp else 14.dp) else if (big) 32.dp else 20.dp)

/** A 12 sp caps heading with a disc icon ("DISC 1 · 7 SONGS · 43M"), 14 dp above, plus the disc's own title. */
@Composable
private fun DiscHeader(row: AlbumRow.Disc, accent: AccentState) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp).testTag("disc-${row.disc}")
        .semantics(mergeDescendants = true) { heading() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Album, null, Modifier.size(16.dp), tint = accent.text)
            Text(row.label, Modifier.padding(start = 8.dp).spokenText(row.spokenLabel), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        row.title?.let { Text(it, Modifier.padding(start = 24.dp, top = 2.dp), fontSize = 13.sp, color = accent.text, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}
