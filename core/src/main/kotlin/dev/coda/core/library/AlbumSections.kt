package dev.coda.core.library

import dev.coda.core.subsonic.Song

/** One entry of an album's track list: a disc heading (multi-disc albums only) or a track row. */
sealed interface AlbumRow {
    data class Disc(val disc: Int, val title: String?, val trackCount: Int, val seconds: Int) : AlbumRow {
        /** "DISC 1 · 7 SONGS · 43M" (BP-U-16). */
        val label: String get() = listOfNotNull("Disc $disc", songCount(trackCount), CollectionLength.of(seconds)).joinToString(" · ").uppercase()
        /** [label] as TalkBack says it: "Disc 1, 7 songs, 43 minutes". */
        val spokenLabel: String get() = listOfNotNull("Disc $disc", songCount(trackCount), CollectionLength.spoken(seconds)).joinToString(", ")
    }
    data class Track(val index: Int, val song: Song) : AlbumRow
}

object AlbumSections {
    private fun discOf(song: Song) = maxOf(1, song.discNumber ?: 1)

    fun discCount(songs: List<Song>): Int = songs.map(::discOf).distinct().size

    /** [songs] in canonical order (disc, then track). A single-disc album gets no heading at all. */
    fun rows(songs: List<Song>): List<AlbumRow> {
        if (discCount(songs) < 2) return songs.mapIndexed { index, song -> AlbumRow.Track(index, song) }
        val rows = mutableListOf<AlbumRow>()
        var start = 0
        while (start < songs.size) {
            val disc = discOf(songs[start])
            var end = start
            while (end < songs.size && discOf(songs[end]) == disc) end++
            val group = songs.subList(start, end)
            rows += AlbumRow.Disc(disc, group.firstNotNullOfOrNull { it.discSubtitle?.takeIf(String::isNotBlank) },
                group.size, group.sumOf { it.duration ?: 0 })
            group.forEachIndexed { offset, song -> rows += AlbumRow.Track(start + offset, song) }
            start = end
        }
        return rows
    }
}
