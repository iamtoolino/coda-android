package dev.coda.android.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The inset the detail pages' lists keep inside their column (title blocks, rows, headings). */
internal val TextInset = 20.dp

/** Back's and ⋮'s 48 dp boxes start 12 dp outside the content edge, so their 24 dp icons sit on it. */
internal val TopRowInset = 12.dp

/** The top row: Back, ⋮ and the pinned bar's title, under the status bar. */
internal val WideTopRow = 48.dp

/**
 * The sizes of a detail page's title and of the link under it: one line each, at a fixed line height. The title steps down to
 * fit. 26 sp on phones, 40 on large windows ([titleSp] of an artist's name 48), the link 16 or 18 (BP-U-81).
 */
@Immutable
internal data class DetailType(val titleSp: Float, val titleLineSp: Float, val linkSp: Float, val linkLineSp: Float) {
    companion object {
        val Phone = DetailType(26f, 30f, 16f, 21f)
        private val Large = DetailType(40f, 44f, 18f, 24f)
        private val LargeName = DetailType(48f, 52f, 18f, 24f)
        fun of(shape: WindowShape?, name: Boolean = false) = if (shape?.isTablet != true) Phone else if (name) LargeName else Large
    }
}

/** The folded dock's height, kept free under a fixed cover where the window is too short for the rail (BP-U-82). */
private val FoldedDock = 64.dp

/** The open dock with the player (112) on its 4 dp margin, kept free under a fixed cover in large landscape windows. */
private val OpenDock = 116.dp

/**
 * An album, playlist or artist page wider than phone portrait (BP-U-81). In the landscape shapes ([beside]) the framed
 * cover stays at the start and only the column at the end scrolls; in tablet portrait the cover heads the page, the title
 * block bottom-aligned beside it, and the list runs across the full width below. All edges are from the window's edges.
 */
@Immutable
internal data class WideDetail(
    val shape: WindowShape,
    /** The framed cover's edge. */
    val art: Dp,
    /** Where the cover and the content start: under the top row, on large windows 16 lower. */
    val top: Dp,
    /** The content's start and end edges: the safe insets plus the page's margins. */
    val start: Dp,
    val end: Dp,
    /** The cover to the text. */
    val gap: Dp,
) {
    val beside: Boolean get() = shape != WindowShape.TabletPortrait
    /** Beside: where the scrolling column starts, [TextInset] before the text (the lists keep their own inset). */
    val columnStart: Dp get() = if (beside) start + art + gap - TextInset else 0.dp
    /** The list's content padding inside the column. */
    val listStart: Dp get() = if (beside) 0.dp else start - TextInset
    val listEnd: Dp get() = end - TextInset
    /** The pinned bar's row keeps clear of Back (beside, Back sits over the cover instead) and of ⋮. */
    val barStart: Dp get() = if (beside) TextInset else start - TopRowInset + 48.dp + 8.dp
    val barEnd: Dp get() = end - TopRowInset + 48.dp + 8.dp
}

/**
 * The [WideDetail] of a [shape] window [width] wide, with the status bar down to [statusTop], the safe area's bottom edge at
 * [safeBottom] and its content between [sides]; null in phone portrait. Beside the list the cover is as tall as fits, so
 * neither a system bar, the dock ([rail] false on a phone) nor in landscape the offline line above it ([line], its reserve)
 * cuts it off, and it never takes more than half of the room.
 */
internal fun wideDetail(shape: WindowShape, width: Dp, statusTop: Dp, safeBottom: Dp, sides: PageSides, rail: Boolean, line: Dp): WideDetail? {
    val (largest, gap) = when (shape) {
        WindowShape.PhonePortrait -> return null
        WindowShape.PhoneLandscape -> 300.dp to 32.dp
        WindowShape.TabletLandscape -> 380.dp to 48.dp
        WindowShape.TabletPortrait -> 320.dp to 32.dp
    }
    val top = statusTop + WideTopRow + if (shape.isTablet) 16.dp else 0.dp
    val fitsHeight = when (shape) {
        WindowShape.TabletPortrait -> largest
        // Beside the rail the line stands just above the navigation bar, 4 dp under the cover; over the folded dock it follows the dock.
        WindowShape.PhoneLandscape -> safeBottom - top - if (rail) maxOf(16.dp, line + 4.dp) else 16.dp + FoldedDock + line
        // The dock folds only while the list scrolls, so the cover stays clear of it open, and of the offline line above it.
        else -> safeBottom - top - 16.dp - OpenDock - line
    }
    val fitsWidth = (width - sides.start - sides.end - gap) / 2
    return WideDetail(shape, minOf(largest, fitsHeight, fitsWidth).coerceAtLeast(0.dp), top, sides.start, sides.end, gap)
}

/** The [WideDetail] of this window; null in phone portrait. */
@Composable
internal fun wideDetail(): WideDetail? {
    val size = LocalWindowInfo.current.containerDpSize
    return wideDetail(windowShape(size.width, size.height), size.width, statusBarTop(), size.height - systemBottom(), pageContentSides(), LocalRail.current,
        dev.coda.android.ui.offline.offlineLineReserve())
}

/**
 * The frame of a [WideDetail] page. Beside: [art] fixed at the start, and [column] (the page's list and its pinned bar) at
 * the end, which alone scrolls. Stacked (tablet portrait): [column] across the full width, the cover in the list's header
 * ([WideDetailHeader]). Back and ⋮ stay on the top row above everything; where the [list] scrolls under them they get the
 * dark circle they have over a cover, until the pinned bar ([barShown]) takes over. A page whose list starts below the
 * top row passes no [list].
 */
@Composable
internal fun WideDetailLayout(wide: WideDetail, back: () -> Unit, menu: () -> Unit, menuLabel: String, menuTag: String,
    menuEnabled: Boolean = true, list: LazyListState? = null, barShown: Boolean = false, art: @Composable (Modifier) -> Unit,
    column: @Composable BoxScope.() -> Unit) {
    val scrolled by remember(list) { derivedStateOf { list != null && (list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0) } }
    val glass = collapsedBarAlpha(!wide.beside && scrolled && !barShown, "Top row glass")
    Box(Modifier.fillMaxSize()) {
        if (wide.beside) {
            art(Modifier.padding(start = wide.start, top = wide.top).size(wide.art))
            Box(Modifier.fillMaxSize().padding(start = wide.columnStart), content = column)
        } else Box(Modifier.fillMaxSize(), content = column)
        val fill = Color.Black.copy(alpha = .36f * glass)
        // Back and the menu are read before the list they are drawn over.
        GlassIconButton(menu, Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = wide.end - TopRowInset)
            .pageHeader().testTag(menuTag), fill, enabled = menuEnabled) { Icon(Icons.Default.MoreVert, menuLabel) }
        GlassIconButton(back, Modifier.statusBarsPadding().padding(start = wide.start - TopRowInset).pageHeader(), fill) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
        }
    }
}

/**
 * A [WideDetail] page's header item: beside, the title [block] alone (the cover is fixed at the start); stacked, the cover at
 * the start with the block bottom-aligned beside it. The block keeps its own [TextInset] at the start.
 */
@Composable
internal fun WideDetailHeader(wide: WideDetail, art: @Composable (Modifier) -> Unit, modifier: Modifier = Modifier, block: @Composable () -> Unit) {
    if (wide.beside) Box(modifier.fillMaxWidth()) { block() }
    else Row(modifier.fillMaxWidth().padding(start = TextInset), verticalAlignment = Alignment.Bottom) {
        art(Modifier.size(wide.art))
        Box(Modifier.weight(1f).padding(start = wide.gap - TextInset)) { block() }
    }
}
