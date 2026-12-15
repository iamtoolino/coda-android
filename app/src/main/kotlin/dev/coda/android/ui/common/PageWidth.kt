package dev.coda.android.ui.common

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// One set of window and width rules for every page (BP-U-80, BP-U-90, BP-U-91). Plain dp thresholds, not
// WindowSizeClass: its height classes don't separate these shapes, and pure Dp functions are unit-tested without a window.

/**
 * The four window shapes. Under 600 dp wide (split screen included) is phone portrait; from 600, under 480 dp tall is
 * phone landscape (BP-U-80), else a large window, landscape when wider than tall or nearly square (BP-U-90).
 */
enum class WindowShape {
    PhonePortrait, PhoneLandscape, TabletPortrait, TabletLandscape;

    val isTablet get() = this == TabletLandscape || this == TabletPortrait
}

/**
 * A large window whose long side is at most this times its short side keeps the landscape layout, so a foldable's inner
 * screen (851 × 883 dp, 1.04) has one layout whichever way it is held. A tablet in portrait (800 × 1280) is 1.6.
 */
private const val NearSquareRatio = 1.15f

fun windowShape(width: Dp, height: Dp): WindowShape = when {
    width < 600.dp -> WindowShape.PhonePortrait
    height < 480.dp -> WindowShape.PhoneLandscape
    width > height || height / width <= NearSquareRatio -> WindowShape.TabletLandscape
    else -> WindowShape.TabletPortrait
}

/** The [WindowShape] of the window this composition is in. */
@Composable
fun windowShape(): WindowShape = LocalWindowInfo.current.containerDpSize.let { windowShape(it.width, it.height) }

/** Start and end padding of a page's content. */
@Immutable
data class PageSides(val start: Dp, val end: Dp) {
    /** Both sides plus [margin]. */
    operator fun plus(margin: Dp) = PageSides(start + margin, end + margin)
    /** Each side plus the [other]'s. */
    operator fun plus(other: PageSides) = PageSides(start + other.start, end + other.end)
}

/** Lists and settings are a centred column of at most this (BP-U-91); the backdrop runs to the edges. */
val PageColumnMax = 720.dp

/** The side gutter that centres a [PageColumnMax] column in a page [width] wide; 0 on a phone in portrait. */
fun pageColumnInset(width: Dp): Dp = ((width - PageColumnMax) / 2).coerceAtLeast(0.dp)

/** True where the pages sit beside the rail (BP-U-82). The shell provides it; Now Playing covers the rail and never sees it. */
val LocalRail = compositionLocalOf { false }

/** The rail's room at the start: 8 and its 64. */
val RailClearance = 72.dp

/** A page's own margins inside the [pageSafeSides] for a window [shape]; 16 after the [rail], 88 from the edge. */
fun pageMargins(shape: WindowShape, rail: Boolean): PageSides {
    val margin = when (shape) {
        WindowShape.PhonePortrait -> 16.dp
        WindowShape.PhoneLandscape -> 24.dp
        WindowShape.TabletPortrait, WindowShape.TabletLandscape -> 40.dp
    }
    return PageSides(if (rail) 16.dp else margin, margin)
}

/** [system] with the rail counted at the start: the one place it is, so nothing adds it twice. */
fun pageSides(system: PageSides, rail: Boolean): PageSides = if (rail) system.copy(start = system.start + RailClearance) else system

/** The system's side insets: a cutout or a three-button bar at the side in landscape, none on a phone in portrait. */
@Composable
fun systemSafeSides(): PageSides {
    val direction = LocalLayoutDirection.current
    val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    return PageSides(safe.calculateStartPadding(direction), safe.calculateEndPadding(direction))
}

/** The side insets a page's content keeps clear of: the [systemSafeSides], plus the rail at the start beside it. */
@Composable
fun pageSafeSides(): PageSides = pageSides(systemSafeSides(), LocalRail.current)

/** Where a full-width page's content starts and ends: the [pageSafeSides] and the window's [pageMargins]. */
@Composable
fun pageContentSides(): PageSides = pageSafeSides() + pageMargins(windowShape(), LocalRail.current)

/** [pageColumnSides] of a page [width] wide whose content starts and ends [content] from its edges. */
fun columnSides(width: Dp, content: PageSides, inset: Dp): PageSides {
    val gutter = pageColumnInset(width)
    return PageSides(maxOf(gutter, content.start - inset), maxOf(gutter, content.end - inset))
}

/**
 * Content padding that puts a list of a page [width] wide, whose rows keep their own [inset], in the centred
 * [PageColumnMax] column, clear of the [pageContentSides]. Pages pad their lists with it rather than narrowing the page, so
 * the backdrop runs to the edges and a drag beside the column still scrolls.
 */
@Composable
fun pageColumnSides(width: Dp, inset: Dp = 16.dp): PageSides = columnSides(width, pageContentSides(), inset)

/** The status bar's height (0 where there is none). */
@Composable
internal fun statusBarTop(): Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

/** The navigation bar's height at the bottom (0 where it is hidden or at the side). */
@Composable
internal fun navBarBottom(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** What the system bars and a cutout take at the window's bottom. */
@Composable
internal fun systemBottom(): Dp = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues().calculateBottomPadding()
