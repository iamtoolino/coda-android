package dev.coda.android.ui.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import dev.coda.android.ui.offline.LocalPhoneNotice
import dev.coda.core.subsonic.Album
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

/** What the heart reads live and changes (BP-U-52). [refused]: a change that went back. */
class AlbumFavourites(
    val has: (Album) -> Boolean = { it.starred != null },
    val set: (Album, Boolean) -> Unit = { _, _ -> },
    /** The favourites are known. Until then only an album loaded from the server or the phone tells its own. */
    val listed: () -> Boolean = { true },
    val refused: Flow<String> = emptyFlow(),
    /** Nothing can be changed (BP-U-53). */
    val offline: () -> Boolean = { false },
)

internal val LocalAlbumFavourites = staticCompositionLocalOf<AlbumFavourites?> { null }

/** The heart's answer to a tap while offline (BP-U-53). */
private const val NEEDS_SERVER = "Needs the server"

/** The heart's touch area; its icon stands in the middle, so the stars before it need no gap of their own. */
internal val HeartTouch = 48.dp

/** The heart that follows an album's stars (BP-U-52). [iconAt] moves the icon from the middle of its touch area. */
@Composable
internal fun FavouriteHeart(album: Album, tint: Color, modifier: Modifier = Modifier, icon: Dp = 20.dp, iconAt: DpOffset = DpOffset.Zero,
    /** The empty heart, as the empty stars before it. */
    offTint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val favourites = LocalAlbumFavourites.current ?: return
    val notice = LocalPhoneNotice.current
    val scope = rememberCoroutineScope()
    val pulse = remember(album.id) { Animatable(1f) }
    val on = favourites.has(album)
    val offline = favourites.offline()
    // Offline it still takes the tap, to say why nothing changes; TalkBack hears it as disabled.
    IconToggleButton(on, { value ->
        if (offline) notice(NEEDS_SERVER)
        else { favourites.set(album, value); scope.launch { pulse.animateTo(1.2f, tween(75)); pulse.animateTo(1f, tween(75)) } }
    }, modifier.size(HeartTouch).alpha(if (offline) .42f else 1f).testTag("favouriteHeart")
        .semantics { contentDescription = "Favourite album"; role = Role.Switch
            if (offline) { disabled(); stateDescription = (if (on) "On" else "Off") + ", needs the server" } },
        colors = IconButtonDefaults.iconToggleButtonColors(contentColor = offTint, checkedContentColor = tint)) {
        Icon(if (on) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder, null,
            Modifier.offset(iconAt.x, iconAt.y).size(icon).graphicsLayer { scaleX = pulse.value; scaleY = pulse.value })
    }
}
