package dev.coda.android.ui.home

import dev.coda.core.subsonic.Album
import dev.coda.core.subsonic.Playlist
import org.junit.Assert.*
import org.junit.Test

class HomeShelvesTest {
    private val a = Album("a", "A")
    private val b = Album("b", "B")

    /** REQ-LIB-2 */
    @Test fun theShelvesInTheirOrder() {
        val state = HomeState(albums = listOf(a), recentlyPlayed = listOf(b), favourites = listOf(a), playlists = listOf(Playlist("p", "P")), loading = false)
        assertEquals(listOf("title", "handoff", "Recently Played", "Recently Added", "Favourites", "Playlists"), homeKeys(state))
    }

    /** BP-U-60 */
    @Test fun anEmptyShelfIsNotShown() {
        assertEquals(listOf("title", "progress", "handoff"), homeKeys(HomeState()))
        assertEquals("a refresh that fails adds no line", listOf("title", "handoff", "Recently Added"),
            homeKeys(HomeState(albums = listOf(a), loading = false, failed = true)))
        assertEquals("only the playing album was played", listOf("title", "handoff", "Recently Added"),
            homeKeys(HomeState(albums = listOf(a), recentlyPlayed = listOf(a), playingAlbumId = "a", loading = false)))
    }

    /** BP-U-62 */
    @Test fun thePlayingAlbumLeavesRecentlyPlayedOnly() {
        val state = HomeState(albums = listOf(a, b), recentlyPlayed = listOf(a, b), favourites = listOf(a), playingAlbumId = "a")
        assertEquals(listOf(b), state.recentlyPlayedShown)
        assertEquals(listOf("title", "handoff", "Recently Played", "Recently Added", "Favourites"), homeKeys(state.copy(loading = false)))
        assertTrue("nothing but the playing album was played", HomeState(recentlyPlayed = listOf(a), playingAlbumId = "a").isEmpty)
    }
}
