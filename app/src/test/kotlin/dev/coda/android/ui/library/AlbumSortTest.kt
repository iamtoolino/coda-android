package dev.coda.android.ui.library

import dev.coda.android.ui.home.HomeList
import org.junit.Assert.*
import org.junit.Test

class AlbumSortTest {
    @Test fun selectorUsesServerSemanticsAndMacLabels() {
        assertEquals(listOf("Title", "Recently Added", "Recent Releases", "Recently Played", "Most Played", "Top Rated", "Favourites", "Random"), AlbumSort.entries.map { it.label })
        assertEquals(listOf("alphabeticalByName", "newest", "byYear", "recent", "frequent", "highest", "starred", "random"), AlbumSort.entries.map { it.type.apiValue })
        HomeList.entries.filter { it.type != null }.forEach { assertEquals(it.type, AlbumSort.from(it.type!!).type) }
        // REQ-LIB-2: a shelf and the sort its heading opens share their name.
        assertEquals(listOf("Recently Played", "Recently Added", "Favourites", "Playlists"), HomeList.entries.map { it.title })
        HomeList.entries.filter { it.type != null }.forEach { assertEquals(it.title, AlbumSort.from(it.type!!).label) }
    }
}
