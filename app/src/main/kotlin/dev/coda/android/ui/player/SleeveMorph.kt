package dev.coda.android.ui.player

import androidx.compose.ui.geometry.Rect

/**
 * One frame of the open or close: the full-bleed sleeve's layer (origin top-left, laid out at 0, 0, [width] ×
 * [height], no corner) drawn at the rect between [from] and its own at progress [p]. The scale is per axis (the sleeve may
 * be a crop); the corner [radiusX] × [radiusY] is in the layer's own px, so the visible one shrinks from [fromRadius] to none.
 */
internal data class SleeveMorph(val scaleX: Float, val scaleY: Float, val translationX: Float, val translationY: Float,
    val radiusX: Float, val radiusY: Float)

internal fun sleeveMorph(from: Rect, fromRadius: Float, width: Float, height: Float, p: Float): SleeveMorph {
    // A transient 0 px measure: nothing to scale or round.
    if (width <= 0f || height <= 0f) return SleeveMorph(1f, 1f, 0f, 0f, 0f, 0f)
    val scaleX = (from.width + (width - from.width) * p) / width
    val scaleY = (from.height + (height - from.height) * p) / height
    val corner = fromRadius * (1 - p)
    return SleeveMorph(scaleX, scaleY, from.left * (1 - p), from.top * (1 - p),
        if (scaleX > 0f) corner / scaleX else 0f, if (scaleY > 0f) corner / scaleY else 0f)
}

/**
 * The mini player's cover in root px (MiniPlayer: [edge] wide, [inset] in from the row's start edge and from its top): a
 * open starts there. [span] is the row's left and right edge, [top] its top; in RTL the cover sits at the right.
 */
internal fun miniCoverRect(span: ClosedFloatingPointRange<Float>, top: Float, rtl: Boolean, inset: Float, edge: Float): Rect {
    val left = if (rtl) span.endInclusive - inset - edge else span.start + inset
    return Rect(left, top + inset, left + edge, top + inset + edge)
}
