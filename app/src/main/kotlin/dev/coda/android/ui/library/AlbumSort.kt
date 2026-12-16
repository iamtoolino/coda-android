package dev.coda.android.ui.library

import dev.coda.core.library.AlbumSectionKind
import dev.coda.core.subsonic.AlbumListType

/** The sorts of the Albums list, in the chips' order. [sections]: the headings each has (BP-U-65). */
enum class AlbumSort(val label: String, val type: AlbumListType, val sections: AlbumSectionKind) {
    TITLE("Title", AlbumListType.ALPHABETICAL, AlbumSectionKind.TITLE),
    ADDED("Recently Added", AlbumListType.NEWEST, AlbumSectionKind.ADDED),
    RELEASED("Recent Releases", AlbumListType.RECENT_RELEASES, AlbumSectionKind.RELEASED),
    PLAYED("Recently Played", AlbumListType.RECENTLY_PLAYED, AlbumSectionKind.PLAYED),
    RATED("Top Rated", AlbumListType.TOP_RATED, AlbumSectionKind.RATED),
    FAVOURITES("Favourites", AlbumListType.FAVOURITES, AlbumSectionKind.NONE);
    companion object {
        fun from(type: AlbumListType) = entries.first { it.type == type }
        /** The sort saved as [name]; Title without one, or when this version has no such sort. */
        fun saved(name: String?) = entries.firstOrNull { it.name == name } ?: TITLE
    }
}
