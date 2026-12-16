package dev.coda.android.ui.library

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.coda.android.session.Session
import dev.coda.android.session.SessionRepository
import kotlinx.coroutines.flow.Flow

/** Session-scoped optimistic ratings shared by album rows and the player. */
class LibraryActions internal constructor(
    current: () -> Boolean,
    unauthorized: suspend () -> Unit,
    writeRating: suspend (String, Int) -> Unit,
) : ViewModel() {
    constructor(session: Session, sessions: SessionRepository) : this(
        { sessions.isCurrent(session.token) }, { sessions.unauthorized(session.token) }, session.client::setRating)
    private val edits = OptimisticEdits(viewModelScope, current, unauthorized, writeRating)
    val ratings = edits.state
    /** A rating the server refused; the stars have already gone back (BP-U-52). Told once, by the menu host's snackbar. */
    val refused: Flow<String> = edits.refused
    fun rate(id: String, value: Int) = edits.set(id, value.coerceIn(0, 5))
}

internal val LocalLibraryActions = staticCompositionLocalOf<LibraryActions?> { null }
internal val LocalLibrarySession = staticCompositionLocalOf<Session?> { null }
internal val LocalOpenPlaylist = staticCompositionLocalOf<(String) -> Unit> { {} }
internal val LocalOpenAlbum = staticCompositionLocalOf<(String) -> Unit> { {} }
/** Opens the artist page of a playing track, given its album and song IDs. */
internal val LocalOpenTrackArtist = staticCompositionLocalOf<(albumId: String, songId: String) -> Unit> { { _, _ -> } }
/** Opens an artist page by id (Now Playing's per-artist taps; the player collapses first). */
internal val LocalOpenArtist = staticCompositionLocalOf<(artistId: String) -> Unit> { {} }
/** The artists (ids and names) credited on a playing track, from its album page; empty when unknown. */
internal val LocalTrackArtists = staticCompositionLocalOf<suspend (albumId: String, songId: String) -> List<dev.coda.core.subsonic.ArtistReference>> { { _, _ -> emptyList() } }
