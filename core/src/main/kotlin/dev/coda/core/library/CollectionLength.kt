package dev.coda.core.library

import java.text.NumberFormat
import java.util.Locale

/** "1 song", "24 songs", "1,204 songs": the one way to count songs. */
fun songCount(count: Int, locale: Locale = Locale.getDefault()): String =
    NumberFormat.getIntegerInstance(locale).format(count) + if (count == 1) " song" else " songs"

/**
 * The length of an album, disc, playlist or queue (BP-U-16): the nearest minute, at least "1m"; "45m", "1h 18m", "1h 0m".
 * Null when there is no length, so the caller leaves it out. A song's own time ("3:46") is not this.
 */
object CollectionLength {
    fun of(seconds: Int): String? = ofMs(seconds * 1000L)

    fun ofMs(ms: Long): String? = minutes(ms)?.let { m -> if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m" }

    /** [ofMs] for TalkBack, the same number: "45 minutes", "1 hour 18 minutes". */
    fun spokenMs(ms: Long): String? = minutes(ms)?.let { m ->
        if (m >= 60) "${count(m / 60, "hour")} ${count(m % 60, "minute")}" else count(m, "minute")
    }

    fun spoken(seconds: Int): String? = spokenMs(seconds * 1000L)

    private fun minutes(ms: Long): Long? = if (ms <= 0) null else maxOf(1, (ms + 30_000) / 60_000)

    private fun count(n: Long, unit: String) = "$n $unit" + if (n == 1L) "" else "s"
}
