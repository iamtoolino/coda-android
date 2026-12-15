package dev.coda.core.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Album, disc, playlist and queue lengths, and the song count (BP-U-16). */
class CollectionLengthTest {
    @Test fun songsAreCounted() {
        val us = java.util.Locale.US
        assertEquals("0 songs", songCount(0, us)); assertEquals("1 song", songCount(1, us))
        assertEquals("24 songs", songCount(24, us)); assertEquals("1,204 songs", songCount(1204, us))
    }

    @Test fun nothingWithoutALength() {
        assertNull(CollectionLength.of(0)); assertNull(CollectionLength.of(-5))
        assertNull(CollectionLength.ofMs(0)); assertNull(CollectionLength.spokenMs(0))
    }

    @Test fun underAMinuteIsOneMinute() {
        assertEquals("1m", CollectionLength.of(1))
        assertEquals("1m", CollectionLength.of(29))
        assertEquals("1m", CollectionLength.of(30))
        assertEquals("1m", CollectionLength.of(59))
        assertEquals("1m", CollectionLength.ofMs(400))
    }

    @Test fun roundsToTheNearestMinute() {
        assertEquals("1m", CollectionLength.of(89))
        assertEquals("2m", CollectionLength.of(90))
        assertEquals("53m", CollectionLength.of(53 * 60 + 29))
        assertEquals("54m", CollectionLength.of(53 * 60 + 30))
    }

    @Test fun hourBoundaries() {
        assertEquals("59m", CollectionLength.of(59 * 60 + 29))
        assertEquals("1h 0m", CollectionLength.of(59 * 60 + 30))
        assertEquals("1h 0m", CollectionLength.of(60 * 60))
        assertEquals("1h 1m", CollectionLength.of(61 * 60))
        assertEquals("1h 18m", CollectionLength.of(3600 + 18 * 60 + 29))
        assertEquals("1h 19m", CollectionLength.of(3600 + 18 * 60 + 30))
        assertEquals("2h 0m", CollectionLength.of(2 * 3600 + 20))
    }

    @Test fun longCollections() {
        assertEquals("10h 5m", CollectionLength.of(605 * 60))
        assertEquals("100h 0m", CollectionLength.of(100 * 3600))
        assertEquals("1h 12m", CollectionLength.ofMs(72 * 60_000L + 29_999))
        assertEquals("1h 13m", CollectionLength.ofMs(72 * 60_000L + 30_000))
    }

    @Test fun spokenFormSaysTheShownNumber() {
        assertEquals("1 minute", CollectionLength.spoken(20))
        assertEquals("53 minutes", CollectionLength.spoken(53 * 60 + 29))
        assertEquals("1 hour 0 minutes", CollectionLength.spoken(3600))
        assertEquals("1 hour 19 minutes", CollectionLength.spoken(3600 + 18 * 60 + 30))
        assertEquals("1 hour 1 minute", CollectionLength.spokenMs(61 * 60_000L))
        assertEquals("2 hours 0 minutes", CollectionLength.spoken(7200))
        assertEquals("3 hours 5 minutes", CollectionLength.spokenMs(185 * 60_000L + 29_000))
    }
}
