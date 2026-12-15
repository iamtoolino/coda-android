package dev.coda.android.ui.shell

import org.junit.Assert.*
import org.junit.Test

class DockScrollPolicyTest {
    @Test fun thresholdsReverseAndAccessibilityGuard() {
        val state = DockScrollPolicy()
        state.scroll(-23f, true); assertFalse(state.collapsed)
        state.scroll(-1f, true); assertTrue(state.collapsed)
        state.scroll(7f, true); assertTrue(state.collapsed)
        state.scroll(1f, true); assertFalse(state.collapsed)
        state.scroll(-20f, true); state.scroll(1f, true); state.scroll(-5f, true)
        assertFalse(state.collapsed)
        state.scroll(-24f, true); assertTrue(state.collapsed)
        state.scroll(-100f, false); assertFalse(state.collapsed)
    }

    /** The dock that stands in for the rail rests folded after every tab tap, and a scroll up still opens it (BP-U-82). */
    @Test fun aShortWindowsDockRestsFolded() {
        val state = DockState().apply { rests = true; settle() }
        assertTrue(state.collapsed)
        state.scroll(8f, true); assertFalse(state.collapsed)
        state.settle(); assertTrue(state.collapsed)
        state.rests = false; state.settle(); assertFalse(state.collapsed)
    }

    /** Focus outlives a switch to touch: only a keyboard user in the row holds the dock open. */
    @Test fun leftoverFocusDoesNotHoldTheDockOpen() {
        var keyboard = false
        val state = DockState { keyboard }.apply { rests = true; settle() }
        state.focusChanged(true); assertTrue(state.collapsed)
        keyboard = true
        state.focusChanged(true); assertFalse(state.collapsed)
        state.settle(); state.scroll(-30f, true); assertFalse(state.collapsed)
    }
}
