package dev.coda.android.ui.home

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.material.icons.Icons
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import dev.coda.android.artwork.*
import dev.coda.core.subsonic.*
import dev.coda.android.ui.common.*
import dev.coda.core.library.CollectionLength
import androidx.compose.material.icons.filled.LibraryMusic

/** Home's shelves, top to bottom (REQ-LIB-2); a heading opens the Albums tab in the shelf's order, or the Playlists tab (BP-U-60). */
enum class HomeList(val title: String, val type: AlbumListType?) {
    RECENTLY_PLAYED("Recently Played", AlbumListType.RECENTLY_PLAYED), NEWEST("Recently Added", AlbumListType.NEWEST),
    FAVOURITES("Favourites", AlbumListType.FAVOURITES), PLAYLISTS("Playlists", null)
}

/** The playing album stands in the mini player already (BP-U-62). */
internal val HomeState.recentlyPlayedShown: List<Album> get() = recentlyPlayed.filter { it.id != playingAlbumId }

/** Home's list keys in order; the LazyColumn below is built from them, and the scroll anchor finds its shelf by them. */
internal fun homeKeys(state: HomeState): List<String> = buildList {
    add("title")
    if (state.loading && state.isEmpty) add("progress")
    add("handoff")
    for (list in HomeList.entries) if (when (list) {
            HomeList.RECENTLY_PLAYED -> state.recentlyPlayedShown.isNotEmpty()
            HomeList.NEWEST -> state.albums.isNotEmpty()
            HomeList.FAVOURITES -> state.favourites.isNotEmpty()
            HomeList.PLAYLISTS -> state.playlists.isNotEmpty()
        }) add(list.title)
}

@Composable
fun HomeScreen(state: HomeState, fetcher: CoverArtFetcher, retry: () -> Unit, resumeHandoff: (String) -> Unit, dismissHandoff: (String) -> Unit, undoDismissHandoff: (String) -> Unit = {}, handoffKeepsMine: String? = null, openSettings: () -> Unit = {}, openPlaylist: (Playlist) -> Unit = {}, openList: (HomeList) -> Unit = {}, open: (Album) -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var lastOffer by remember { mutableStateOf(state.handoff) }
    if (state.handoff != null) lastOffer = state.handoff
    val queue = state.handoff ?: lastOffer
    fun hide(identity: String) {
        // In a reconnect conflict the dismiss is "keep mine" (the phone's queue is saved over the other device's): no Undo.
        val keepsMine = handoffKeepsMine == identity
        dismissHandoff(identity)
        scope.launch {
            if (keepsMine) snackbar.replaceNotice("Kept the queue on this phone")
            else if (snackbar.replaceNotice("Hidden", NoticeAction.Undo) == SnackbarResult.ActionPerformed) {
                undoDismissHandoff(identity)
            }
        }
    }
    // Home drawn from the phone (offline) has its own empty state.
    val onPhone = dev.coda.android.ui.offline.LocalOnPhone.current
    // The way back's cross-fade keeps the same shelf in view (by its key: the phone may lack a shelf).
    val keys = homeKeys(state)
    val list = dev.coda.android.ui.offline.rememberAnchoredListState { keys.indexOf(it).takeIf { i -> i >= 0 } }
    val shape = windowShape()
    val sides = pageMargins(shape, LocalRail.current)
    val shelves = ShelfActions(sides, fetcher, openList, open)
    // The shelves turn their pages inside the safe area, so none shows behind the rail.
    val safe = pageSafeSides()
    Box(Modifier.fillMaxSize().padding(start = safe.start, end = safe.end)) {
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding().pageSemantics("Home").testTag("home"), state = list,
        contentPadding = PaddingValues(bottom = dev.coda.android.ui.shell.LocalDockPadding.current + 16.dp)) {
        for (key in keys) when (key) {
        "title" -> item(key) { Row(Modifier.fillMaxWidth().padding(start = sides.start, end = sides.end), verticalAlignment = Alignment.CenterVertically) {
            Text("Home", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            // A plain Settings gear; Sign out lives in Settings' Account card.
            IconButton(onClick = openSettings, Modifier.testTag("homeSettings")) { Icon(Icons.Outlined.Settings, "Settings") }
        } }
        "progress" -> item(key) { DelayedProgress(true) }
        // A handoff offers an album: its own artwork drives the card.
        "handoff" -> item(key) {
            AnimatedVisibility(state.handoff != null, enter = expandVertically(tween(250)) + fadeIn(),
                exit = shrinkVertically(tween(200)) + fadeOut()) {
                if (queue != null) key(queue.handoffIdentity) {
                    val offered = dev.coda.android.ui.theme.rememberTileAccent(queue.currentSong?.albumArtworkId)
                    val resolver = dev.coda.android.ui.theme.LocalAccentResolver.current
                    val held = resolver?.page?.collectAsState()?.value?.selection ?: dev.coda.core.accent.DisplayedAccent.brandSelection
                    val handoffAccent = offered ?: dev.coda.android.ui.theme.rememberAccentState(held)
                    dev.coda.android.ui.theme.AccentTheme(handoffAccent) {
                        HandoffSwipe(visible = state.handoff != null, onDismiss = { hide(queue.handoffIdentity) }) {
                            Card(onClick = { resumeHandoff(queue.handoffIdentity) }, modifier = Modifier
                                .then(if (shape == WindowShape.PhonePortrait) Modifier.padding(horizontal = 12.dp) else Modifier.padding(start = sides.start, end = sides.end))
                                .padding(vertical = 8.dp).fillMaxWidth().testTag("handoff").semantics {
                                    customActions = listOf(CustomAccessibilityAction("Not now") { hide(queue.handoffIdentity); true })
                                },
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .22f)),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = .16f))) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CoverImage(fetcher, queue.currentSong?.albumArtworkId, Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)))
                                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                        Text("Continue from " + queue.changedBy.orEmpty().removePrefix("Coda on ").ifEmpty { "another device" },
                                            fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(queue.currentSong?.title.orEmpty(), fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val remainingMs = (queue.entry.drop(queue.resolvedCurrentIndex).sumOf { (it.duration ?: 0).toLong() } * 1000 -
                                            (queue.position ?: 0).coerceAtLeast(0)).coerceAtLeast(0)
                                        fun meta(left: String?) = listOfNotNull(queue.currentSong?.artistName?.takeIf { it.isNotEmpty() }, left?.let { "$it left" })
                                        Text(meta(CollectionLength.ofMs(remainingMs)).joinToString(" · "),
                                            Modifier.spokenText(meta(CollectionLength.spokenMs(remainingMs)).joinToString(", ")), fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    // H2: the card is the one stop (its click resumes); the button is for touch.
                                    Button(onClick = { resumeHandoff(queue.handoffIdentity) }, Modifier.decorative(), colors = ButtonDefaults.buttonColors(containerColor = handoffAccent.fill, contentColor = handoffAccent.onFill)) { Text("Resume") }
                                }
                            }
                        }
                    }
                }
            }
        }
        HomeList.RECENTLY_PLAYED.title -> item(key) { RecentlyPlayedShelf(state.recentlyPlayedShown, state.resumeProgress, shelves) }
        HomeList.NEWEST.title -> item(key) { RecentlyAddedShelf(state.albums, state.playingAlbumId, shelves) }
        HomeList.FAVOURITES.title -> item(key) { FavouritesShelf(state.favourites, state.playingAlbumId, shelves) }
        HomeList.PLAYLISTS.title -> item(key) { PlaylistsShelf(state.playlists, shelves, openPlaylist) }
        }
        if (state.failed && state.isEmpty) item(key = "error") {
            dev.coda.android.ui.offline.CantLoadBlock("Couldn't load Home", "Check your connection and try again.", retry)
        }
        if (!state.loading && !state.failed && state.isEmpty) item(key = "empty") {
            if (onPhone != null) StateBlock(Icons.Default.LibraryMusic, "No music on this phone yet", "Albums you play or prefer offline show here.")
            else StateBlock(Icons.Default.LibraryMusic, "Your library is empty", "Navidrome hasn't indexed any albums yet.")
        }
    }
    // The box already keeps to the safe sides: only the dock's height (not aboveDock, which would add the sides again).
    dev.coda.android.ui.common.CodaSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = dev.coda.android.ui.shell.LocalDockPadding.current))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HandoffSwipe(visible: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val swipe = rememberSwipeToDismissBoxState(positionalThreshold = { it * .4f })
    val latestDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(visible) {
        if (visible) swipe.snapTo(SwipeToDismissBoxValue.Settled)
    }
    LaunchedEffect(swipe) {
        snapshotFlow { swipe.settledValue }.collect {
            if (it != SwipeToDismissBoxValue.Settled) latestDismiss()
        }
    }
    SwipeToDismissBox(swipe, backgroundContent = {}) {
        Box(Modifier.graphicsLayer {
            // This layer can run before the swipe anchors are set (e.g. for semantics); requireOffset() throws then.
            val offset = runCatching { swipe.requireOffset() }.getOrDefault(0f)
            alpha = (1f - abs(offset) / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
        }) { content() }
    }
}
