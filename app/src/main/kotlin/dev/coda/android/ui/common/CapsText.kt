package dev.coda.android.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Kicker: 11.5/14 700, +0.12 em, caps. */
@Composable internal fun kickerStyle(): TextStyle = MaterialTheme.typography.labelSmall.copy(
    fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.12.em)

/** A kicker drawn in capitals; TalkBack and tests get [text] as it is written. */
@Composable
internal fun CapsText(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text.uppercase(), modifier.spokenText(text), color = color, style = kickerStyle(),
        maxLines = 1, overflow = TextOverflow.Ellipsis)
