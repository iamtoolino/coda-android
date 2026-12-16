package dev.coda.android.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.coda.android.ui.common.PageSides
import dev.coda.android.ui.common.TextInset
import dev.coda.android.ui.common.TopRowInset
import dev.coda.android.ui.common.WideTopRow
import dev.coda.android.ui.common.WindowShape
import dev.coda.android.ui.common.statusBarTop
import dev.coda.android.ui.common.systemBottom
import dev.coda.android.ui.common.systemSafeSides
import dev.coda.android.ui.common.windowShape

/**
 * Now Playing in a window wider than phone portrait (BP-U-81, BP-U-92): the cover is framed and the controls stand beside or
 * under it. Phone portrait has none of this: its cover is full width. Edges are from the window's top and start; the
 * controls' box reaches [TextInset] past their text, because the controls keep their own 20 dp insets.
 */
@Immutable
internal data class WideNowPlaying(
    /** The arrangement, which can be another than the window's own shape. */
    val shape: WindowShape,
    /** The framed cover's edge and its top start corner. */
    val cover: Dp,
    val coverStart: Dp,
    val coverTop: Dp,
    val controls: Area,
    /** The playing group's songs beside the cover and the controls; null where the Up next row stands under the transport. */
    val songs: Area? = null,
    /** False where the window is too short for the Up next row (BP-U-84): it drops out, the controls never shrink. */
    val upNext: Boolean = true,
    /** What the space around the transport gives up for the Up next row, at most [TransportGive]. */
    val give: Dp = 0.dp,
) {
    @Immutable
    data class Area(val start: Dp, val top: Dp, val width: Dp, val height: Dp)

    /** Landscape: play at 72 dp and less space around the transport. */
    val compact: Boolean get() = shape != WindowShape.TabletPortrait
    /** Phone landscape: the close and the queue button stand side by side over the controls' end. */
    val buttonsPaired: Boolean get() = shape == WindowShape.PhoneLandscape
}

private val PhoneLandscapeCover = 320.dp
private val TabletLandscapeCover = 440.dp
private val TabletPortraitCover = 480.dp
/** A top button (48, [TopRowInset] in from the safe edge) plus 8: what stays clear of it. */
internal val TopRowClear = TopRowInset + 48.dp + 8.dp
/** From the status bar and from the bottom inset. */
private val BandInset = 16.dp
private val BesideGap = 32.dp
private val BesideEnd = 24.dp
/** The controls' narrowest text: the transport's buttons need it. */
private val ControlsTextMin = 300.dp
/** Between the two halves, and from the cover to the controls under it. */
private val HalvesGap = 72.dp
private val HalfControlsGap = 16.dp
private val HalvesRoomMin = (ControlsTextMin + TextInset) * 2 + HalvesGap
/** From the cover to the controls in tablet portrait, as in phone portrait. */
private val StackedControlsGap = 12.dp
/** What the space around the transport can give up for the Up next row. */
private val TransportGive = 8.dp

/** Under less of a cover than this, the controls stand beside it instead. */
private val StackedCoverMin = 160.dp

internal val TitleLine = 32.sp
internal val ArtistLine = 20.sp
internal val TimesLine = 16.sp
/** The Up next row's two lines. */
internal val UpNextLabelLine = 12.sp
internal val UpNextTitleLine = 18.sp

/**
 * How tall the controls are at one font size: the [compact] ones without the Up next row, that row ([compactUpNext]), and
 * portrait's with it ([portrait]).
 */
internal data class ControlHeights(val compact: Dp, val compactUpNext: Dp, val portrait: Dp)

/**
 * The [ControlHeights] at this font size, from the sizes [NowPlaying] gives its parts (no Compose way to ask a column's
 * height before the row in it is chosen): title, artist line, status line, waveform, times, transport, Up next.
 */
internal fun Density.controlHeights(): ControlHeights {
    val text = TitleLine.toDp() + (ArtistLine.toDp() + 6.dp) + 48.dp + TimesLine.toDp()
    val upNextText = UpNextLabelLine.toDp() + UpNextTitleLine.toDp()
    return ControlHeights(compact = text + statusLineHeight(compact = true) + 88.dp, compactUpNext = 8.dp + maxOf(48.dp, upNextText + 16.dp),
        portrait = text + statusLineHeight(compact = false) + 116.dp + 24.dp + maxOf(60.dp, upNextText + 20.dp))
}

/**
 * The [WideNowPlaying] of a [shape] window [width] wide with the status bar ending at [statusTop], the safe area's bottom
 * edge at [safeBottom] and its [sides]. The cover gives way before the controls do (BP-U-84): it shrinks, and where too
 * little would be left of it above them, they stand beside it as in phone landscape. Null in phone portrait.
 */
internal fun wideNowPlaying(shape: WindowShape, width: Dp, statusTop: Dp, safeBottom: Dp, sides: PageSides, controls: ControlHeights): WideNowPlaying? {
    val bandTop = statusTop + BandInset
    val band = (safeBottom - BandInset - bandTop).coerceAtLeast(0.dp)
    val room = (width - sides.start - sides.end).coerceAtLeast(0.dp)
    /** Between the top buttons in the window's corners. */
    val inner = (room - TopRowClear * 2).coerceAtLeast(0.dp)
    /** The controls under a [cover] are as wide as it, never narrower than [ControlsTextMin], at most [most]. */
    fun text(cover: Dp, most: Dp) = maxOf(cover, ControlsTextMin).coerceAtMost(most.coerceAtLeast(0.dp))

    fun beside(): WideNowPlaying {
        val coverStart = sides.start + BesideEnd
        val textEnd = width - sides.end - BesideEnd
        val cover = minOf(PhoneLandscapeCover, band, textEnd - ControlsTextMin - BesideGap - coverStart).coerceAtLeast(0.dp)
        val coverTop = bandTop + (band - cover) / 2
        // Level with the cover's top, or as far above it as the controls need.
        val top = minOf(coverTop, safeBottom - controls.compact).coerceAtLeast(statusTop)
        val textStart = coverStart + cover + BesideGap
        val height = (safeBottom - top).coerceAtLeast(0.dp)
        val missing = (controls.compact + controls.compactUpNext - height).coerceAtLeast(0.dp)
        val upNext = missing <= TransportGive
        return WideNowPlaying(WindowShape.PhoneLandscape, cover, coverStart, coverTop,
            WideNowPlaying.Area(textStart - TextInset, top, textEnd - textStart + TextInset * 2, height),
            upNext = upNext, give = if (upNext) missing else 0.dp)
    }

    fun halves(): WideNowPlaying {
        val cover = minOf(TabletLandscapeCover, band - HalfControlsGap - controls.compact, (inner - HalvesGap) / 2).coerceAtLeast(0.dp)
        val stage = cover + HalfControlsGap + controls.compact
        val half = text(cover, (room - HalvesGap) / 2 - TextInset)
        val start = sides.start + (room - half * 2 - HalvesGap) / 2
        val top = bandTop + ((band - stage) / 2).coerceAtLeast(0.dp)
        val controlsTop = top + cover + HalfControlsGap
        // Where the songs' text reaches under the Queue button in the top end corner, their heading starts below it.
        val underQueue = start + half * 2 + HalvesGap > width - sides.end - TopRowClear
        val songsTop = if (underQueue) maxOf(top, statusTop + WideTopRow + 8.dp) else top
        return WideNowPlaying(WindowShape.TabletLandscape, cover, start + (half - cover) / 2, top,
            WideNowPlaying.Area(start - TextInset, controlsTop, half + TextInset * 2, (safeBottom - controlsTop).coerceAtLeast(0.dp)),
            songs = WideNowPlaying.Area(start + half + HalvesGap - TextInset, songsTop, half + TextInset * 2, stage - (songsTop - top)), upNext = false)
    }

    fun stacked(): WideNowPlaying {
        // The controls get as much height as the cover is wide, as in phone portrait, and at least their own.
        fun stage(cover: Dp) = cover + StackedControlsGap + maxOf(cover, controls.portrait)
        val fit = minOf(TabletPortraitCover, inner)
        val cover = when {
            stage(fit) <= band -> fit
            (band - StackedControlsGap) / 2 >= controls.portrait -> (band - StackedControlsGap) / 2
            else -> band - StackedControlsGap - controls.portrait
        }.coerceIn(0.dp, fit)
        val text = text(cover, room - TextInset * 2)
        val top = bandTop + ((band - stage(cover)) / 2).coerceAtLeast(0.dp)
        return WideNowPlaying(WindowShape.TabletPortrait, cover, sides.start + (room - cover) / 2, top, WideNowPlaying.Area(
            sides.start + (room - text) / 2 - TextInset, top + cover + StackedControlsGap, text + TextInset * 2, maxOf(cover, controls.portrait)))
    }

    return when (shape) {
        WindowShape.PhonePortrait -> null
        WindowShape.PhoneLandscape -> beside()
        // A window too narrow for two halves stacks them, so the transport keeps its width.
        WindowShape.TabletLandscape -> if (room < HalvesRoomMin) stacked() else halves()
        WindowShape.TabletPortrait -> stacked()
    }?.let { if (it.cover < StackedCoverMin && shape != WindowShape.PhoneLandscape) beside() else it }
}

/** This window's [WideNowPlaying]; null in phone portrait. */
@Composable
internal fun wideNowPlaying(): WideNowPlaying? {
    val size = LocalWindowInfo.current.containerDpSize
    val shape = windowShape(size.width, size.height)
    if (shape == WindowShape.PhonePortrait) return null
    return wideNowPlaying(shape, size.width, statusBarTop(), size.height - systemBottom(), systemSafeSides(),
        with(LocalDensity.current) { controlHeights() })
}

/**
 * One frame of the framed cover's open or close: its layer (origin top-left, laid out at [to]) drawn at the rect between
 * [from] and [to] at progress [p], its corner between [fromRadius] and [toRadius]. [radius] is in the layer's own px, so the
 * visible corner is the one in between. Rects and radii in root px.
 */
internal data class CoverMorph(val scale: Float, val translationX: Float, val translationY: Float, val radius: Float)

internal fun coverMorph(from: Rect, fromRadius: Float, to: Rect, toRadius: Float, p: Float): CoverMorph {
    // A window too small for any cover lays out a 0 dp one: nothing to scale or round.
    if (to.width <= 0f) return CoverMorph(1f, 0f, 0f, 0f)
    val scale = (from.width + (to.width - from.width) * p) / to.width
    val radius = if (scale > 0f) (fromRadius + (toRadius - fromRadius) * p) / scale else 0f
    return CoverMorph(scale, (from.left - to.left) * (1 - p), (from.top - to.top) * (1 - p), radius)
}
