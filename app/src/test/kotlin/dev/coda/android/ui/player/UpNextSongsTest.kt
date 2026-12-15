package dev.coda.android.ui.player

import dev.coda.core.playback.QueueEntry
import org.junit.Assert.*
import org.junit.Test

/** Which songs stand beside the cover (BP-U-92). */
class UpNextSongsTest {
    private fun album(id: String, n: Int) = List(n) { QueueEntry("$id$it", albumId = id) }
    private val queue = album("a", 3) + album("x", 1) + album("y", 1) + album("b", 4)

    @Test fun anAlbumGroupShowsWhole() {
        for (current in 5..8) assertEquals(UpNextSongs(5, queue.slice(5..8), album = true), upNextSongs(queue, current))
        assertEquals(0, upNextSongs(queue, 2)!!.start)
    }

    @Test fun aSingleSongShowsWithAllThatFollow() {
        assertEquals(UpNextSongs(3, queue.drop(3), album = false), upNextSongs(queue, 3))
        assertEquals("the last song", listOf("z0"), upNextSongs(album("a", 2) + album("z", 1), 2)!!.entries.map { it.songId })
    }

    @Test fun anEmptyQueueAndAnIndexOutOfRange() {
        assertNull(upNextSongs(emptyList(), 0))
        assertEquals(0, upNextSongs(queue, -1)!!.start)
        assertEquals(5, upNextSongs(queue, 99)!!.start)
    }
}
