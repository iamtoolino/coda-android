package dev.coda.android.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.coda.core.sync.ResumeProgress

/**
 * The one mark at a cover's bottom end: the speaker on the playing album (BP-U-62), else the progress of an album that
 * can be resumed (BP-U-63). Drawn only; the cell says it ([albumCellState]).
 */
@Composable
internal fun BoxScope.CoverMark(playing: Boolean, resume: ResumeProgress?) {
    if (!playing && resume == null) return
    Box(Modifier.align(Alignment.BottomEnd).padding(4.dp).size(20.dp).background(Color.Black.copy(alpha = .78f), CircleShape)
        .border(0.5.dp, Color.White.copy(alpha = .14f), CircleShape).decorative().testTag(if (playing) "playingMark" else "resumePie"),
        contentAlignment = Alignment.Center) {
        if (playing) Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(12.dp), tint = Color.White)
        // Material's CircularProgressIndicator draws a ring, not a filled wedge.
        else Canvas(Modifier.size(12.dp)) {
            drawCircle(Color.White.copy(alpha = .2f))
            drawArc(Color.White.copy(alpha = .92f), -90f, 360f * (resume?.fraction ?: 0f).coerceIn(.04f, 1f), useCenter = true)
        }
    }
}
