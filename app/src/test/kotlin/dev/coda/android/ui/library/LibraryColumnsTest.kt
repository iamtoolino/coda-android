package dev.coda.android.ui.library

import androidx.compose.ui.unit.dp
import dev.coda.android.ui.common.WindowShape
import org.junit.Assert.assertEquals
import org.junit.Test

/** Grids gain columns, not gaps or larger covers (BP-U-91). */
class LibraryColumnsTest {
    @Test fun albumColumnsPerWidth() {
        fun columns(dense: Boolean) = listOf(328, 380, 720, 771, 803, 1200).map { albumGridColumns(it.dp, dense) }
        assertEquals(listOf(2, 2, 4, 4, 4, 6), columns(dense = false))
        assertEquals(listOf(3, 3, 6, 6, 6, 9), columns(dense = true))
    }

    @Test fun artistColumnsPerShape() {
        assertEquals(listOf(1, 2, 2, 3), WindowShape.entries.map { artistColumns(it, 1f) })
        assertEquals(listOf(1, 1, 1, 2), WindowShape.entries.map { artistColumns(it, 1.5f) })
    }
}
