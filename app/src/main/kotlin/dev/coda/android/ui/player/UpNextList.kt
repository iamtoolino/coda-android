package dev.coda.android.ui.player

import dev.coda.android.ui.library.HeartTouch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.session.MediaController
import dev.coda.android.artwork.CoverArtFetcher
import dev.coda.android.ui.common.TextInset
import dev.coda.android.ui.common.spokenText
import dev.coda.android.ui.queue.AlbumSubtitle
import dev.coda.android.ui.queue.QueueTrack
import dev.coda.android.ui.queue.partlyOutside
import dev.coda.android.ui.queue.queueEntries
import dev.coda.android.ui.theme.AccentState
import dev.coda.core.library.CollectionLength
import dev.coda.core.library.songCount
import dev.coda.core.library.TrackListPresentation
import dev.coda.core.playback.QueueEntry

/** The songs beside the cover (BP-U-92): [entries] from queue index [start] on; [album]: one album group, else single songs. */
internal data class UpNextSongs(val start: Int, val entries: List<QueueEntry>, val album: Boolean)

/** The whole album group that holds queue index [current], or for a single song that song and all that follow; null for an empty queue. */
internal fun upNextSongs(entries: List<QueueEntry>, current: Int): UpNextSongs? {
    if (entries.isEmpty()) return null
    val at = current.coerceIn(entries.indices)
    val group = TrackListPresentation.queueGroups(entries).first { at in it.removableRange() }
    return if (group.isStandalone) UpNextSongs(at, entries.drop(at), album = false) else UpNextSongs(group.startIndex, group.entries, album = true)
}

/**
 * Now Playing's scrolling parts and where they are, so the player's drag leaves each of them its own scrolling. Read at the
 * touch, from the live layouts: the parts slide in under a layer.
 */
internal class PlayerScrolls(val details: ScrollState) {
    /** Now Playing's own layout: the drag's positions are in its coordinates. */
    var frame: LayoutCoordinates? = null
    var detailsLayout: LayoutCoordinates? = null
    /** The songs beside the cover (BP-U-92). */
    var songs: LazyListState? = null
    var songsLayout: LayoutCoordinates? = null

    /** Whether a part under the finger [at] can still scroll by a drag of [dy]. */
    fun take(at: Offset, dy: Float) = takes(details, detailsLayout, at, dy) || takes(songs, songsLayout, at, dy)

    private fun takes(state: ScrollableState?, layout: LayoutCoordinates?, at: Offset, dy: Float): Boolean {
        if (state == null || layout?.isAttached != true) return false
        val frame = frame?.takeIf { it.isAttached } ?: return false
        return frame.localBoundingBoxOf(layout).contains(at) && if (dy > 0) state.canScrollBackward else state.canScrollForward
    }
}

@Composable
internal fun rememberPlayerScrolls(): PlayerScrolls {
    val details = rememberScrollState()
    return remember(details) { PlayerScrolls(details) }
}

/**
 * The second half of Now Playing on a large landscape window (BP-U-92): a heading that names the album, with its stars and heart, or
 * "Up next" between single songs, and the songs in the queue's rows. A tap plays one; editing is in the queue sheet.
 */
@Composable
internal fun UpNextList(controller: MediaController, revision: Int, fetcher: CoverArtFetcher, accent: AccentState, scrolls: PlayerScrolls, modifier: Modifier) {
    val entries = remember(controller, revision) { queueEntries(controller) }
    val current = controller.currentMediaItemIndex
    val songs = remember(entries, current) { upNextSongs(entries, current) } ?: return
    val offline = controller.sessionExtras.getBoolean("offline")
    val cached = remember(controller, revision) { controller.sessionExtras.getStringArrayList("cachedSongs").orEmpty().toSet() }
    Column(modifier) {
        // Another album fades in with the cover's song text; within one nothing changes.
        AnimatedContent(songs, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(250)) using null },
            contentKey = { if (it.album) it.entries.first().id else null }, label = "Up next heading") { UpNextHeading(it, controller, accent) }
        HorizontalDivider(Modifier.padding(horizontal = TextInset), thickness = Dp.Hairline, color = Color.White.copy(alpha = .1f))
        val multiDisc = remember(songs) { songs.album && songs.entries.distinctBy { it.discNumber ?: 1 }.size > 1 }
        val list = rememberLazyListState((current - songs.start - RowsAbove).coerceAtLeast(0))
        DisposableEffect(list) { scrolls.songs = list; onDispose { scrolls.songs = null; scrolls.songsLayout = null } }
        val foot = with(LocalDensity.current) { FootFade.roundToPx() }
        // The playing song stays in view, clear of the faded foot.
        LaunchedEffect(songs.entries.getOrNull(current - songs.start)?.id) {
            val info = list.layoutInfo
            val row = info.visibleItemsInfo.firstOrNull { it.index == current - songs.start }
            if (row == null || partlyOutside(row.offset, row.size, 0, info.viewportEndOffset - foot))
                list.animateScrollToItem((current - songs.start - RowsAbove).coerceAtLeast(0))
        }
        LazyColumn(Modifier.weight(1f).onGloballyPositioned { scrolls.songsLayout = it }
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - FootFade.toPx(), size.height), blendMode = BlendMode.DstIn)
            }.testTag("upNextList"), state = list, contentPadding = PaddingValues(bottom = FootFade)) {
            itemsIndexed(songs.entries, key = { _, entry -> entry.id.toString() }) { i, entry ->
                val at = songs.start + i
                QueueTrack(entry, at < current, at == current, standalone = !songs.album, multiDisc, fetcher,
                    unavailable = offline && entry.songId !in cached, accent, surface = Color.Transparent, currentSurface = Color.White.copy(alpha = .07f)) { controller.seekTo(at, 0); controller.play() }
            }
        }
    }
}

@Composable
private fun UpNextHeading(songs: UpNextSongs, controller: MediaController, accent: AccentState) {
    val first = songs.entries.first()
    Column(Modifier.fillMaxWidth().padding(horizontal = TextInset).testTag("upNextHeading")) {
        Text(if (songs.album) first.album.ifEmpty { "Unknown Album" } else "Up next", Modifier.semantics { heading() },
            fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            if (songs.album) {
                AlbumSubtitle(songs.entries, fontSize = 14.sp, Modifier.weight(1f))
                // The stars and the heart are the playing item's album's; a heading that is fading out no longer has them.
                // The heart's icon ends on the rows' edge.
                controller.mediaMetadata.takeIf { it.extras?.getString("albumId") == first.albumId }
                    ?.let { AlbumMarks(it, accent.text, Modifier.offset(x = (HeartTouch - 20.dp) / 2)) }
            } else {
                val ms = songs.entries.sumOf { it.durationMs }
                Text(listOfNotNull(songCount(songs.entries.size), CollectionLength.ofMs(ms)).joinToString(" · "),
                    Modifier.spokenText(listOfNotNull(songCount(songs.entries.size), CollectionLength.spokenMs(ms)).joinToString(", ")),
                    fontSize = 14.sp, color = Color.White.copy(alpha = .6f), maxLines = 1)
            }
        }
    }
}

/** Rows kept above the playing song when the list scrolls to it. */
private const val RowsAbove = 2
private val FootFade = 24.dp
