package dev.coda.android.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.session.MediaController
import dev.coda.android.playback.AudioDetailsFormat
import dev.coda.android.playback.AudioDetailsHub
import dev.coda.android.playback.AudioDetailsInput
import dev.coda.android.playback.resolvedSuccessor
import dev.coda.android.ui.common.PoliteAnnouncement
import dev.coda.android.ui.theme.AccentState
import dev.coda.core.library.TrackListPresentation

/**
 * The [ErrorLine]'s heading and two lines of its reason at any font size, and never less than the stars' 48 dp touch
 * height, with margins unless [compact]. Each line is converted on its own: with a non-linear font scale the sum of sp
 * is not the sum of the dp.
 */
internal fun Density.statusLineHeight(compact: Boolean): Dp {
    val error = 18.sp.toDp() + 16.sp.toDp() * 2 + 2.dp
    return if (compact) maxOf(48.dp, error) else maxOf(64.dp, error + 8.dp)
}

/**
 * The line between the song's names and its waveform: the album's stars and heart and the format, or in their place why nothing
 * plays. One height whatever it holds, so the waveform and the buttons never move (BP-U-70…72). [stars]: false where the
 * songs' heading has them (BP-U-92).
 */
@Composable
internal fun StatusLine(controller: MediaController, revision: Int, accent: AccentState, modifier: Modifier = Modifier, compact: Boolean = false,
    stars: Boolean = true) {
    val height = with(LocalDensity.current) { statusLineHeight(compact) }
    Box(modifier.fillMaxWidth().height(height).padding(horizontal = 20.dp).testTag("statusLine"), contentAlignment = Alignment.CenterStart) {
        val error = controller.playerError
        when {
            error != null -> ErrorLine(trackErrorReason(error.errorCode),
                skip = if (controller.resolvedSuccessor() != null) ({ controller.seekToNextMediaItem() }) else null)
            controller.sessionExtras.getBoolean("waiting") -> ConnectionLine(controller.mediaMetadata.title?.toString().orEmpty(),
                controller.sessionExtras.getLong("retrySeconds"))
            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                val extras = controller.mediaMetadata.extras
                val inAlbum = stars && remember(controller, revision) {
                    TrackListPresentation.inAlbumGroup(controller.currentMediaItemIndex, controller.mediaItemCount) {
                        controller.getMediaItemAt(it).mediaMetadata.extras?.getString("albumId")?.ifEmpty { null } }
                }
                // Their space stays, so the format never moves (BP-U-71).
                if (stars) Box(Modifier.width(AlbumMarksWidth)) { if (inAlbum) AlbumMarks(controller.mediaMetadata, accent.text) }
                // Nothing playing (the queue's end): what the item itself says.
                FormatChip(AudioDetailsHub.snapshot() ?: extras?.let(AudioDetailsInput::ofMetadata))
            }
        }
    }
}

/** Plain info, no action; TalkBack hears "FLAC, 24 bit, 96 kilohertz", not "FLAC 24/96". The cloud: it is streamed. */
@Composable
internal fun FormatChip(playing: AudioDetailsInput?) {
    val spoken = playing?.let(AudioDetailsFormat::playingFormatSpoken) ?: "Unknown"
    Row(Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = .08f)).heightIn(min = 32.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(playing?.let(AudioDetailsFormat::playingFormat) ?: "Unknown", Modifier.weight(1f, fill = false).testTag("statusChip").semantics { contentDescription = spoken },
            fontSize = 11.sp, color = Color.White.copy(alpha = .75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (playing != null && AudioDetailsFormat.streams(playing)) Icon(Icons.Outlined.Cloud, null,
            Modifier.size(14.dp).testTag("streamingCloud"), tint = Color.White.copy(alpha = .75f))
    }
}

@Composable
internal fun ErrorLine(reason: String, skip: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().testTag("trackError"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Can't play this song", color = Color(0xFFF2777A), fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(reason, Modifier.testTag("trackErrorReason"), fontSize = 12.sp, lineHeight = 16.sp,
                color = Color.White.copy(alpha = .66f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (skip != null) FilledTonalButton(onClick = skip, Modifier.testTag("trackSkip")) { Text("Skip") }
    }
}

/** [seconds] until the next try; negative when none is scheduled (BP-C-10, BP-C-11). */
internal fun waitingLabel(seconds: Long) = "Waiting for connection" + when { seconds > 0 -> " · Retrying in $seconds s"; seconds == 0L -> " · Retrying now"; else -> "" }

/**
 * Offline without the song: one line, the explanation opens on tap. [retrySeconds] is a plain parameter on purpose:
 * read inside from the controller, it would not be re-read as the countdown moves.
 */
@Composable
internal fun ConnectionLine(title: String, retrySeconds: Long) {
    var details by remember { mutableStateOf(false) }
    // "Waiting for connection" is said once when the line appears (an overlay beside it, so the row stays one stop); the
    // ticking countdown is not a live region.
    Box {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = .07f))
            .clickable(onClickLabel = "Show details") { details = true }.padding(horizontal = 12.dp).testTag("connectionLine"),
            verticalAlignment = Alignment.CenterVertically) {
            Text(waitingLabel(retrySeconds), Modifier.weight(1f).testTag("retryCountdown"),
                color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFeatureSettings = "tnum"))
        }
        PoliteAnnouncement("Waiting for connection", "connectionAnnouncement")
    }
    if (details) AlertDialog(onDismissRequest = { details = false }, title = { Text("Waiting for connection") },
        text = { Text("“$title” isn't on this phone yet. Coda caches the songs that come next; this one wasn't downloaded before the connection dropped. Playback resumes on its own when the server answers.",
            Modifier.testTag("connectionDetails")) },
        confirmButton = { TextButton(onClick = { details = false }) { Text("OK") } })
}
