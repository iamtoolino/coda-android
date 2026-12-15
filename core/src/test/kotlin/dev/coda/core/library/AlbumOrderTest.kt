package dev.coda.core.library

import dev.coda.core.subsonic.Album
import dev.coda.core.subsonic.AlbumListType
import java.time.Instant
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

/** The client-side sorts (DS-9 ds-9b): keys are computed once per album, and the order is what the per-comparison version gave. */
class AlbumOrderTest {
    private val now = Instant.parse("2026-10-20T12:00:00Z")
    private fun library(n: Int, seed: Int = 3): List<Album> {
        val random = Random(seed)
        return (0 until n).map { i ->
            Album("a$i", listOf("Zed", "alpha", "Beta", "gamma")[random.nextInt(4)] + " ${random.nextInt(30)}",
                created = when (random.nextInt(6)) { 0 -> null; 1 -> "garbage"; 2 -> now.minus(random.nextLong(40), ChronoUnit.DAYS).toString()
                    3 -> OffsetDateTime.parse("2026-09-01T10:00:00+02:00").plusDays(random.nextLong(30)).toString()
                    else -> now.minus(random.nextLong(900_000), ChronoUnit.MINUTES).toString() },
                year = if (random.nextInt(5) == 0) null else 1990 + random.nextInt(35),
                played = if (random.nextBoolean()) now.minus(random.nextLong(5000), ChronoUnit.HOURS).toString() else null,
                playCount = if (random.nextInt(3) == 0) null else random.nextInt(8), userRating = if (random.nextBoolean()) random.nextInt(6) else null)
        }
    }
    private fun instant(value: String?): Instant? = AlbumSectioner.parseDate(value, java.time.ZoneId.of("UTC"))?.toInstant()

    @Test fun derivedOrdersMatchTheReferenceComparators() {
        val albums = library(600)
        val reference = mapOf(
            AlbumListType.NEWEST to albums.sortedWith(compareByDescending<Album, Instant?>(nullsFirst()) { instant(it.created) }.thenBy { it.id }),
            AlbumListType.RECENT_RELEASES to albums.sortedWith(compareByDescending<Album, Int?>(nullsFirst()) { it.releaseYear }
                .thenBy { it.name.lowercase() }.thenBy { it.id }),
            AlbumListType.RECENTLY_PLAYED to albums.filter { instant(it.played) != null }
                .sortedWith(compareByDescending<Album, Instant?>(nullsFirst()) { instant(it.played) }.thenBy { it.id }),
            AlbumListType.MOST_PLAYED to albums.filter { (it.playCount ?: 0) > 0 }
                .sortedWith(compareByDescending<Album> { it.playCount ?: 0 }.thenBy { it.name.lowercase() }.thenBy { it.id }),
            AlbumListType.TOP_RATED to albums.filter { (it.userRating ?: 0) > 0 }
                .sortedWith(compareByDescending<Album> { it.userRating ?: 0 }.thenBy { it.name.lowercase() }.thenBy { it.id }),
        )
        reference.forEach { (type, expected) ->
            assertEquals(type.name, expected.map { it.id }, AlbumOrder.derive(type, albums).map { it.id })
            assertTrue(type.name, expected.isNotEmpty())
        }
        assertEquals(albums, AlbumOrder.derive(AlbumListType.RANDOM, albums))
    }

    /** BP-U-51: by the time they were marked, whatever order and time zone the server answers in; without a time, last. */
    @Test fun favouritesAreNewestFirst() {
        val listed = listOf(Album("x", "X"), Album("old", "Old", starred = "2026-01-01T00:00:00Z"), Album("y", "Y", starred = "garbage"),
            Album("new", "New", starred = "2026-03-01T12:00:00+02:00"), Album("mid", "Mid", starred = "2026-03-01T09:00:00Z"))
        assertEquals(listOf("new", "mid", "old", "x", "y"), AlbumOrder.favourites(listed).map { it.id })
        assertEquals(listOf("new", "mid", "old", "y"), AlbumOrder.derive(AlbumListType.FAVOURITES, listed).map { it.id })
    }

    /** The order needs the whole list, so every page is read; a server that ignores the offset ends it. */
    @Test fun allFavouritesReadsEveryPage() = kotlinx.coroutines.runBlocking {
        val all = (0 until 1200).map { Album("a$it", "A$it", starred = Instant.EPOCH.plusSeconds(it.toLong()).toString()) }
        val offsets = mutableListOf<Int>()
        val list = allFavourites { size, offset -> offsets += offset; dev.coda.core.subsonic.AlbumListPage(all.drop(offset).take(size), null) }
        assertEquals(listOf(0, 500, 1000), offsets)
        assertEquals(all.reversed().map { it.id }, list.map { it.id })
        assertEquals(500, allFavourites { size, _ -> dev.coda.core.subsonic.AlbumListPage(all.take(size), null) }.size)
    }
}
