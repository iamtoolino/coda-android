package dev.coda.android.ui.shell

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.coda.android.ui.common.WindowShape
import dev.coda.android.ui.common.statusBarTop
import dev.coda.android.ui.common.systemBottom
import dev.coda.android.ui.common.systemSafeSides
import dev.coda.android.ui.common.windowShape
import dev.coda.android.ui.theme.AccentState
import kotlin.math.roundToInt

private val RailWidth = 64.dp
/** The tabs: 4 and five of 48. */
private val RailTabs = 244.dp
/** With the hairline (8), the cover (44), its gap and progress line (8 in the 52 target), play/pause (48) and 4 at the foot. */
private val RailFull = 356.dp
/** Without play/pause. */
private val RailNoPause = 304.dp

/**
 * The rail of a phone in landscape (BP-U-82), in dp from the window's top and start edges: a capsule 8 dp after the system's
 * start inset, centred between the status bar and the bottom inset. With less than 372 dp there play/pause drops out;
 * with less than 304 there is no rail ([railGeometry] is null) and the dock stays.
 */
@Immutable
internal data class RailGeometry(val statusTop: Dp, val safeBottom: Dp, val start: Dp, val height: Dp, val pause: Boolean) {
    /**
     * The cover's rect in root px, mirrored in right-to-left layouts: where Now Playing opens from and closes onto (ADR-013).
     * Computed as [SideRail] and [dev.coda.android.ui.player.RailPlayer] lay it out, every fixed size rounded to whole px
     * on its own, so it lands on the cover at any density. Not measured: the slide-out, the queue's arrival and a rotation
     * while Now Playing is open move or clip the measured one.
     */
    fun cover(windowWidth: Dp, rtl: Boolean, density: Density): Rect = with(density) {
        val tabs = 4.dp.roundToPx() + 5 * 48.dp.roundToPx()
        val capsuleHeight = tabs + (height - RailTabs).roundToPx()
        val top = statusTop.roundToPx() + ((safeBottom.roundToPx() - statusTop.roundToPx() - capsuleHeight) / 2f).roundToInt()
        // The hairline (4 above, 1, 3 below), then the touch target with the cover at its top.
        val coverTop = top + tabs + 4.dp.roundToPx() + 1.dp.roundToPx() + 3.dp.roundToPx()
        val capsule = RailWidth.roundToPx(); val target = 52.dp.roundToPx(); val edge = 44.dp.roundToPx()
        val inset = ((capsule - target) / 2f).roundToInt() + ((target - edge) / 2f).roundToInt()
        val left = if (rtl) windowWidth.roundToPx() - start.roundToPx() - capsule + inset else start.roundToPx() + inset
        Rect(left.toFloat(), coverTop.toFloat(), (left + edge).toFloat(), (coverTop + edge).toFloat())
    }
}

/** The rail between [statusTop] and [safeBottom], or null where it doesn't fit. */
internal fun railGeometry(statusTop: Dp, safeBottom: Dp, safeStart: Dp): RailGeometry? {
    val room = safeBottom - statusTop
    if (room < RailNoPause) return null
    val pause = room >= RailFull + 16.dp
    return RailGeometry(statusTop, safeBottom, safeStart + 8.dp, if (pause) RailFull else RailNoPause, pause)
}

/** The one place that decides between rail and dock: this window's rail, or null for the dock. */
@Composable
internal fun railGeometry(): RailGeometry? {
    val size = LocalWindowInfo.current.containerDpSize
    if (windowShape(size.width, size.height) != WindowShape.PhoneLandscape) return null
    return railGeometry(statusBarTop(), size.height - systemBottom(), systemSafeSides().start)
}

/**
 * Slides the [rail] out past the start edge as Now Playing opens ([progress] 0 to 1, read in the graphics layer): by its
 * own start inset and width, so a cutout or side bar before it leaves none of it on screen.
 */
internal fun Modifier.railSlide(rail: RailGeometry, rtl: Boolean, progress: () -> Float) = graphicsLayer {
    translationX = (rail.start + RailWidth).toPx() * progress() * if (rtl) 1f else -1f
}

/**
 * The dock turned on its side (BP-U-82): the five tabs as icons, a hairline, then the [player]. With an empty queue the
 * player part folds away. Hand-built because Material's NavigationRail has no place for a player, and its five items with
 * one are taller than a phone in landscape.
 */
@Composable
internal fun SideRail(geometry: RailGeometry, tab: Int, select: (Int) -> Unit, hasItem: Boolean, playback: AccentState,
    modifier: Modifier = Modifier, tintAmount: Float = .12f, player: @Composable () -> Unit) {
    val queued by animateFloatAsState(if (hasItem) 1f else 0f,
        tween(if (hasItem) 400 else 300, easing = CubicBezierEasing(.05f, .7f, .1f, 1f)), label = "Rail queue")
    val tint by animateFloatAsState(tintAmount, tween(450), label = "Rail courtesy")
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Bottom))) {
        // RailGeometry.cover computes the cover's place from these sizes, in this order.
        DockSurface(dockTint(playback, tint), modifier.align(Alignment.CenterStart).padding(start = geometry.start).width(RailWidth).testTag("rail")) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.padding(top = 4.dp).selectableGroup()) {
                    labels.forEachIndexed { index, label ->
                        val press = rememberDockPress { index == tab }
                        Box(Modifier.size(RailWidth, 48.dp)
                            .selectable(index == tab, press.source, indication = null, role = Role.Tab, onClick = { select(index) })
                            .dockFeedback(press, focusRing(press), playback.text, disc = true, width = 52.dp)
                            .semantics { contentDescription = label }.testTag("navLabel-$index"), contentAlignment = Alignment.Center) {
                            if (index == tab) Box(Modifier.size(52.dp, 40.dp).selectedWash(playback, press))
                            Icon(icons[index], null, Modifier.size(24.dp), tint = if (index == tab) playback.text else TabIcon)
                        }
                    }
                }
                // With an empty queue 4 dp stay under the tabs.
                Box(Modifier.height((geometry.height - RailTabs) * queued + 4.dp * (1 - queued)).clipToBounds()
                    .graphicsLayer { alpha = queued }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.padding(top = 4.dp, bottom = 3.dp).size(40.dp, 1.dp).background(Color.White.copy(alpha = .08f)))
                        player()
                    }
                }
            }
        }
    }
}
