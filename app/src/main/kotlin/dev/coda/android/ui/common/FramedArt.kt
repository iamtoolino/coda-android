package dev.coda.android.ui.common

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.DropShadowScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** The frame of a page's large picture beside its text (design/tokens.json `heroCover`): rounded, a hairline inside the edge, a shadow. */
val FrameRadius = 12.dp
private val FrameShape = RoundedCornerShape(FrameRadius)
private val FrameHairline = Color.White.copy(alpha = .09f)
private val FrameShadows = listOf(Shadow(radius = 30.dp, color = Color.Black.copy(alpha = .58f), offset = DpOffset(0.dp, 9.dp)),
    Shadow(radius = 6.dp, color = Color.Black.copy(alpha = .3f), offset = DpOffset(0.dp, 2.dp)))

fun Modifier.framedArt(): Modifier = FrameShadows.fold(this) { modifier, shadow -> modifier.dropShadow(FrameShape, shadow) }
    .clip(FrameShape).border(1.dp, FrameHairline, FrameShape)

/**
 * [framedArt] for art that grows out of a smaller cover (Now Playing opening, ADR-013): the corner follows [radius] (px in
 * this element's own space) and the shadow is at [shadow] (0 to 1). Both are read while drawing. At rest it draws what
 * [framedArt] draws.
 */
fun Modifier.morphingFramedArt(radius: Density.() -> Float, shadow: () -> Float): Modifier {
    fun DropShadowScope.from(s: Shadow) {
        this.radius = s.radius.toPx(); color = s.color; offset = Offset(s.offset.x.toPx(), s.offset.y.toPx()); alpha = shadow()
    }
    return FrameShadows.fold(this) { modifier, s -> modifier.dropShadow(FrameShape) { from(s) } }
        .graphicsLayer { shape = RoundedCornerShape(radius()); clip = true }
        .drawWithContent {
            drawContent()
            val w = 1.dp.toPx()
            drawRoundRect(FrameHairline, Offset(w / 2, w / 2), Size(size.width - w, size.height - w),
                CornerRadius((radius() - w / 2).coerceAtLeast(0f)), Stroke(w))
        }
}
