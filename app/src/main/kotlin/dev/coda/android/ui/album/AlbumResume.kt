package dev.coda.android.ui.album

/**
 * The one rule for offering Resume album, on the album page (its Continue button) and in the album ⋮ sheet. Returns
 * the position of [resumeSongId] in [songIds], or -1 when there is nothing to resume: no resume point, it is the album's
 * first track, the album is the one playing now ([currentMediaId] is one of its tracks), or offline ([here] non-null) the
 * resume track isn't on the phone.
 */
internal fun albumResumeIndex(songIds: List<String>, resumeSongId: String?, currentMediaId: String?, here: ((String) -> Boolean)?): Int {
    if (resumeSongId == null) return -1
    if (currentMediaId != null && songIds.any { "song/$it" == currentMediaId }) return -1
    if (here != null && !here(resumeSongId)) return -1
    return songIds.indexOf(resumeSongId).takeIf { it > 0 } ?: -1
}

/** The album's one button, in one footprint for every state (BP-U-64). */
internal enum class AlbumButton { PLAY, CONTINUE, PAUSE }

internal fun albumButton(playing: Boolean, resumeIndex: Int): AlbumButton = when {
    playing -> AlbumButton.PAUSE
    resumeIndex >= 0 -> AlbumButton.CONTINUE
    else -> AlbumButton.PLAY
}
