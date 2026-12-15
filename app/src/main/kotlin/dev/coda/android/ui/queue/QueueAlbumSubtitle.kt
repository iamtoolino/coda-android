package dev.coda.android.ui.queue

import dev.coda.core.library.CollectionLength
import dev.coda.core.playback.QueueEntry

private const val NBSP = " "

/** The part of the album header subtitle after the artist: " · 2026 · 53m" (year and length, each with its separator, are left out when unknown). Non-breaking spaces keep the dots attached. */
internal fun albumSubtitleTail(year: Int?, totalMs: Long): String =
    (if (year != null && year > 0) "$NBSP·$NBSP$year" else "") + (CollectionLength.ofMs(totalMs)?.let { "$NBSP·$NBSP$it" } ?: "")

internal fun albumSubtitle(artist: String, year: Int?, totalMs: Long): String = artist + albumSubtitleTail(year, totalMs)

internal fun albumSubtitleSpoken(artist: String, year: Int?, totalMs: Long): String =
    listOfNotNull(artist, year?.takeIf { it > 0 }?.toString(), CollectionLength.spokenMs(totalMs)).joinToString(", ")

internal fun albumYear(entries: List<QueueEntry>): Int? = entries.firstNotNullOfOrNull { it.year?.takeIf { y -> y > 0 } }
