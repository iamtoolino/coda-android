package dev.coda.android.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The sizes of Home's and Now Playing's backdrops. Every height is measured on [tall], at least 800 dp, so a short window (a
 * phone in landscape) shows the top of the same picture instead of a squashed one.
 */
internal data class BackdropGeometry(val width: Dp, val height: Dp) {
    val tall: Dp get() = maxOf(height, 800.dp)

    /** Home's corner light: an oval on the top edge. */
    val homeGlowCenterX: Dp get() = width * .18f
    val homeGlowRadiusX: Dp get() = width * .85f
    val homeGlowRadiusY: Dp get() = tall * .34f

    /** Home's darkening: 35 % [Base] at [fadeMiddle], [Base] from [fadeEnd]. */
    val fadeMiddle: Dp get() = tall * .4f
    val fadeEnd: Dp get() = tall * .78f

    /** Home's blurred cover. */
    val homeCoverWidth: Dp get() = width * 1.3f
    val homeCoverHeight: Dp get() = tall * .62f
    val homeCoverX: Dp get() = width * -.3f
    val homeCoverY: Dp get() = tall * -.12f

    /** Now Playing's glow: an oval on the top edge, gone by 70 % of its radii. */
    val playerGlowCenterX: Dp get() = width * .2f
    val playerGlowRadiusX: Dp get() = width * .9f
    val playerGlowRadiusY: Dp get() = tall * .5f
}
