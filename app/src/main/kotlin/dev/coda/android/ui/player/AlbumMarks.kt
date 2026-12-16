package dev.coda.android.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.media3.common.MediaMetadata
import dev.coda.android.playback.intOrNull
import dev.coda.android.ui.library.FavouriteHeart
import dev.coda.android.ui.library.HeartTouch
import dev.coda.android.ui.library.LocalAlbumFavourites
import dev.coda.android.ui.library.LocalLibrarySession
import dev.coda.android.ui.library.RatingControl
import dev.coda.android.ui.library.RatingStar
import dev.coda.core.subsonic.Album
import kotlinx.coroutines.CancellationException

/** The width of [AlbumMarks], with or without an album in them. */
internal val AlbumMarksWidth = RatingStar * 5 + HeartTouch

/**
 * The playing album's stars and heart (BP-U-52), never the song's. The queue item carries the rating when the album was known
 * where the queue was built; otherwise (search, playlists) the album is asked from the server once. The heart reads the
 * session's favourites, so it needs no request; its place stays empty until they are known.
 */
@Composable
internal fun AlbumMarks(song: MediaMetadata, tint: Color, modifier: Modifier = Modifier) {
    val extras = song.extras
    val albumId = extras?.getString("albumId")?.takeIf { it.isNotEmpty() } ?: return
    val known = extras.intOrNull("albumRating")
    val session = LocalLibrarySession.current
    val fetched by produceState<Int?>(null, albumId, known) {
        value = null
        if (known == null && session != null) value = try { session.client.getAlbum(albumId).album.userRating ?: 0 }
            catch (e: CancellationException) { throw e } catch (_: Exception) { null }
    }
    // What a list of favourites shows of it until it is loaded again.
    val album = Album(albumId, song.albumTitle?.toString().orEmpty(), artist = (song.albumArtist ?: song.artist)?.toString(),
        coverArt = extras.getString("coverArtId"), year = song.releaseYear, userRating = known ?: fetched)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(RatingStar * 5).testTag("npsRating")) { RatingControl(albumId, known ?: fetched ?: 0, "Album rating", tint) }
        Box(Modifier.size(HeartTouch)) { if (LocalAlbumFavourites.current?.listed?.invoke() == true) FavouriteHeart(album, tint) }
    }
}
