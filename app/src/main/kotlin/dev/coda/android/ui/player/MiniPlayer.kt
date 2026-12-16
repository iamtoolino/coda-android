package dev.coda.android.ui.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import kotlinx.coroutines.delay
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.media3.session.MediaController
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import dev.coda.android.artwork.*
import dev.coda.android.playback.retryOrTogglePlayback
import dev.coda.android.ui.theme.AccentState

/** The mini player's cover edge and corner; Now Playing's open starts from them (ADR-013). */
internal val MiniCoverSize = 40.dp
internal val MiniCoverRadius = 10.dp
/** The cover's inset from the row's start edge and (centred in the [MiniRowHeight] row) from its top. */
internal val MiniCoverInset = 8.dp
internal val MiniRowHeight = MiniCoverSize + MiniCoverInset * 2

/**
 * The play buttons' spinner (mini player and Now Playing): buffering for longer than 300 ms. Keyed on the buffering state
 * itself: an unrelated update ([revision]: session extras, other player events) neither restarts the wait nor hides a
 * spinner already shown.
 */
@Composable
internal fun rememberBuffering(controller: MediaController, revision: Int): Boolean {
    val now = remember(controller, revision) { controller.playbackState == Player.STATE_BUFFERING }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(controller, now) { shown = false; if (now) { delay(300); shown = true } }
    return shown && now
}

/** The mini player's and the rail player's TalkBack actions (BP-U-21): play or retry, next, previous, the queue. */
private fun playerActions(controller: MediaController, waiting: Boolean, playing: Boolean, onQueue: () -> Unit) = listOf(
    CustomAccessibilityAction(if (waiting) "Retry now" else if (playing) "Pause" else "Play") { controller.retryOrTogglePlayback(); true },
    CustomAccessibilityAction("Next song") { controller.seekToNextMediaItem(); true },
    CustomAccessibilityAction("Previous song") { controller.seekToPreviousMediaItem(); true },
    CustomAccessibilityAction("Open queue") { onQueue(); true })

@Composable
internal fun MiniPlayer(controller: MediaController, revision: Int, fetcher: CoverArtFetcher, accent: AccentState,
    onOpen: () -> Unit = {}, onQueue: () -> Unit = {}, modifier: Modifier = Modifier,
    /** The horizontal swipe's state; its track info and cover follow the finger. Null: no swipe (previews, layout tests). */
    swipe: MiniSwipe? = null) {
    val metadata = controller.mediaMetadata
    val title = metadata.title?.toString().orEmpty()
    val artist = metadata.artist?.toString().orEmpty()
    val playing = controller.isPlaying
    val waiting = controller.sessionExtras.getBoolean("waiting")
    val progress = rememberPlaybackProgress(controller, revision)
    // M1/M2: the label names the thing ("Open player" is the double-tap's label, not part of it); the strip's swipes
    // and the long-press are named actions, Play/Pause follows the state.
    Surface(modifier.combinedClickable(onClick = onOpen, onClickLabel = "Open player", onLongClick = onQueue, onLongClickLabel = "Open queue")
        .fillMaxWidth().testTag("miniPlayer")
        .semantics {
            contentDescription = "Now playing: $title by $artist"
            customActions = playerActions(controller, waiting, playing, onQueue)
        },
        shape = RoundedCornerShape(16.dp), color = Color.Transparent) {
        Box {
            Row(Modifier.heightIn(min = MiniRowHeight).padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                MiniTrackStrip(controller, metadata, swipe, fetcher, accent, waiting, Modifier.weight(1f))
                PlayPause(controller, revision, accent, waiting)
                IconButton(onClick = { controller.seekToNextMediaItem() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.SkipNext, "Next song")
                }
            }
            ProgressLine(progress, controller, accent, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 14.dp).height(2.5.dp))
        }
    }
}

/**
 * The rail's player part (BP-U-82), the mini player's pieces stacked: the playing cover with its progress line, then
 * play/pause unless the window is too short for it ([pause] false). Tapping the cover opens Now Playing, a long press the
 * queue. There is no swipe to skip (ADR-011). [RailGeometry.cover] computes the cover's place from these sizes, in this order.
 */
@Composable
internal fun RailPlayer(controller: MediaController, revision: Int, fetcher: CoverArtFetcher, accent: AccentState, pause: Boolean,
    onOpen: () -> Unit, onQueue: () -> Unit) {
    val metadata = controller.mediaMetadata
    val progress = rememberPlaybackProgress(controller, revision)
    val waiting = controller.sessionExtras.getBoolean("waiting")
    // Read here, not in the semantics block, so a pause recomposes it and the action's name follows (BP-U-21).
    val playing = controller.isPlaying
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // A 52 dp touch target with the 44 dp cover at its top, 3 dp, and the progress line.
        Column(Modifier.size(52.dp).clip(RoundedCornerShape(RailCoverRadius))
            .combinedClickable(onClick = onOpen, onClickLabel = "Open player", onLongClick = onQueue, onLongClickLabel = "Open queue")
            .semantics {
                contentDescription = "Now playing: ${metadata.title?.toString().orEmpty()} by ${metadata.artist?.toString().orEmpty()}"
                // Also where the rail has no room for play/pause.
                customActions = playerActions(controller, waiting, playing, onQueue)
            }
            .testTag("railPlayer"), horizontalAlignment = Alignment.CenterHorizontally) {
            CoverImage(fetcher, metadata.extras?.getString("coverArtId"), Modifier.size(44.dp).testTag("railCover").clip(RoundedCornerShape(RailCoverRadius)))
            // Without play/pause it lies in the capsule's round end, which is narrower.
            ProgressLine(progress, controller, accent, Modifier.padding(top = 3.dp).width(if (pause) 44.dp else 32.dp).height(2.dp))
        }
        if (pause) PlayPause(controller, revision, accent, waiting)
    }
}

/** The corner of the rail's cover; Now Playing's open starts from it (ADR-013). */
internal val RailCoverRadius = 8.dp

/** The playing song's progress, 0 to 1, ticking once a second while it plays. */
@Composable
private fun rememberPlaybackProgress(controller: MediaController, revision: Int): State<Float> {
    val progress = remember { mutableFloatStateOf(0f) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(controller, revision, lifecycle) {
        // Only while the activity is started (a stopped activity, e.g. with the screen off, keeps its composition).
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                dev.coda.android.diag.BatteryLog.count(dev.coda.android.diag.BatteryIds.UI_PROGRESS_TICK)
                progress.floatValue = if (controller.duration > 0) (controller.currentPosition.toFloat() / controller.duration).coerceIn(0f, 1f) else 0f
                if (!controller.isPlaying) break
                delay(1000)
            }
        }
    }
    return progress
}

/** The progress line: a faint track and the accent's fill. Read in draw, so the tick redraws without recomposing. */
@Composable
private fun ProgressLine(progress: State<Float>, controller: MediaController, accent: AccentState, modifier: Modifier) = Canvas(modifier) {
    drawLine(Color.White.copy(alpha = .12f), Offset.Zero, Offset(size.width, 0f), size.height)
    drawLine(accent.text, Offset.Zero, Offset(size.width * progress.value, 0f), size.height)
    progressDrawn(progress.value, controller)
}

/** Play/pause (48 dp, 28 dp icon), with the spinner while buffering for longer than 300 ms or waiting for the connection. */
@Composable
private fun PlayPause(controller: MediaController, revision: Int, accent: AccentState, waiting: Boolean) {
    val buffering = rememberBuffering(controller, revision)
    Box(contentAlignment = Alignment.Center) {
        IconButton(onClick = { controller.retryOrTogglePlayback() }, modifier = Modifier.size(48.dp).testTag("miniPlayerPlay")) {
            Crossfade(controller.isPlaying && !waiting, animationSpec = tween(150), label = "Mini play icon") { active ->
                Icon(if (active) Icons.Default.Pause else Icons.Default.PlayArrow, if (active) "Pause" else "Play", Modifier.size(28.dp))
            }
        }
        if (buffering || waiting) CircularProgressIndicator(Modifier.size(36.dp).testTag("miniPlayerSpinner"), color = accent.text, strokeWidth = 2.dp)
    }
}

// The opt-in is for the debug PlaybackDiagnostics, which is @UnstableApi.
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun progressDrawn(progress: Float, controller: MediaController) =
    dev.coda.android.playback.PlaybackDiagnostics.onMiniProgressDrawn(progress, controller) // no per-draw allocation

private fun MediaController.metadataAt(index: Int): MediaMetadata? =
    if (index in 0 until mediaItemCount) getMediaItemAt(index).mediaMetadata else null

/**
 * The cover and the track's text. During a [MiniSwipe] the pinned current track follows the finger and the next and
 * previous tracks wait one strip width away on their own sides (mirrored in RTL), clipped to the strip. At rest only the
 * current track is composed. The offsets are read in graphics layers, so a drag never recomposes.
 */
@Composable
private fun MiniTrackStrip(controller: MediaController, live: MediaMetadata, swipe: MiniSwipe?, fetcher: CoverArtFetcher,
    accent: AccentState, waiting: Boolean, modifier: Modifier) {
    val side = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val held = if (swipe != null && swipe.active) swipe else null
    // P3: the neighbours' covers are fetched while the mini player shows, so a cold one does not fade in mid-slide.
    val neighbourCovers = listOf(controller.nextMediaItemIndex, controller.previousMediaItemIndex)
        .mapNotNull { controller.metadataAt(it)?.extras?.getString("coverArtId") }
    LaunchedEffect(fetcher, neighbourCovers) {
        for (id in neighbourCovers) {
            val art = CoverArt(id, 472)
            if (fetcher.cached(art) == null) try { fetcher.bitmap(art) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
        }
    }
    Box(modifier.clipToBounds().onSizeChanged { swipe?.width = it.width.toFloat() }) {
        if (held != null) {
            controller.metadataAt(held.next)?.let {
                MiniTrack(it, it.artist?.toString().orEmpty(), quiet, fetcher, "miniTitleNext",
                    Modifier.clearAndSetSemantics {}.graphicsLayer { translationX = held.offset + side * size.width })
            }
            controller.metadataAt(held.previous)?.let {
                MiniTrack(it, it.artist?.toString().orEmpty(), quiet, fetcher, "miniTitlePrevious",
                    Modifier.clearAndSetSemantics {}.graphicsLayer { translationX = held.offset - side * size.width })
            }
        }
        // The pinned track; its waiting and error states show only while it is also the one the player plays.
        val shown = held?.let { controller.metadataAt(it.current) } ?: live
        val playing = held == null || held.current == controller.currentMediaItemIndex
        val subtitle = if (!playing) shown.artist?.toString().orEmpty()
            else if (waiting) "Waiting for connection" else if (controller.playerError != null) "Can't play this song" else shown.artist?.toString().orEmpty()
        MiniTrack(shown, subtitle, if (playing && waiting) accent.text else quiet, fetcher, "miniTitle",
            if (swipe != null) Modifier.graphicsLayer { translationX = swipe.offset } else Modifier)
    }
}

/** One track's cover, title and subtitle (the artist, or the playing track's waiting/error state). */
@Composable
private fun MiniTrack(metadata: MediaMetadata, subtitle: String, subtitleColor: Color, fetcher: CoverArtFetcher, titleTag: String, modifier: Modifier) {
    Row(modifier.fillMaxWidth().padding(start = MiniCoverInset), verticalAlignment = Alignment.CenterVertically) {
        CoverImage(fetcher, metadata.extras?.getString("coverArtId"), Modifier.size(MiniCoverSize).clip(RoundedCornerShape(MiniCoverRadius)))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(metadata.title?.toString().orEmpty(), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag(titleTag))
            Text(subtitle, fontSize = 12.sp, color = subtitleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
