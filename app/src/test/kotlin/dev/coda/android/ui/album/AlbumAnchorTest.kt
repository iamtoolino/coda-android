package dev.coda.android.ui.album

import dev.coda.android.ui.offline.ScrollAnchor
import dev.coda.core.library.AlbumSections
import dev.coda.core.subsonic.Song
import org.junit.Assert.assertEquals
import org.junit.Test

/** The album page's phone/live cross-fade keeps the visible track by key, not by index. */
class AlbumAnchorTest {
    private fun rows(vararg ids: String, discs: Map<String, Int> = emptyMap()) =
        AlbumSections.rows(ids.mapIndexed { i, id -> Song(id, "t", track = i + 1, discNumber = discs[id]) })
    private fun anchor(keys: List<Any>, index: Int, offset: Int) = ScrollAnchor().also { it.keys = keys; it.index = index; it.offset = offset }

    @Test fun theSameTrackStaysInView() {
        val offline = rows("a", "b", "c", "d", "e")
        assertEquals(3 to 30, anchor(listOf("c", "d", "e"), 3, 30).start { albumListIndex(offline, it) })
    }

    @Test fun aTrackThePhoneLacksFallsToTheNextOneInView() {
        val offline = rows("a", "b", "d", "e")
        assertEquals(3 to 0, anchor(listOf("c", "d"), 4, 7).start { albumListIndex(offline, it) })
    }

    @Test fun theHeaderAndDiscHeadingsKeepTheirPlace() {
        val online = rows("a", "b", "c", discs = mapOf("a" to 1, "b" to 2, "c" to 2))
        // Rows: disc-1, a, disc-2, b, c.
        assertEquals(0 to 100, anchor(listOf("header", "disc-1"), 0, 100).start { albumListIndex(online, it) })
        assertEquals(3 to 12, anchor(listOf("disc-2", "b"), 3, 12).start { albumListIndex(online, it) })
    }
}
