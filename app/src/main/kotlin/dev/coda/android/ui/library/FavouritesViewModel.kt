package dev.coda.android.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.coda.android.session.Session
import dev.coda.android.session.SessionRepository
import dev.coda.android.ui.common.retryWhenBack
import dev.coda.core.library.SnapshotStore
import dev.coda.core.library.allFavourites
import dev.coda.core.subsonic.Album
import dev.coda.core.subsonic.AlbumListType
import dev.coda.core.subsonic.SubsonicError
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** [albums]: every favourite, newest first (BP-U-51), null until the server or the phone has told; [edits]: the switch's own changes. */
data class FavouritesState(val albums: List<Album>? = null, val edits: Map<String, Boolean> = emptyMap(),
    val loading: Boolean = false, val failed: Boolean = false, val answers: Int = 0) {
    val listed: Boolean get() = albums != null
    private val ids = albums.orEmpty().mapTo(HashSet()) { it.id }
    /** While the list isn't known yet, what the [album] itself says. */
    fun has(album: Album): Boolean = edits[album.id] ?: if (listed) album.id in ids else album.starred != null

    /** The list as the Albums tab shows it: whole, without sections. */
    fun collection() = CollectionState(albums = albums.orEmpty(), loading = loading || (albums == null && !failed), failed = failed,
        freshCount = albums.orEmpty().size, complete = true, answers = answers)
}

/**
 * The session's favourite albums (REQ-LIB-7): one list for the album menu, the Albums sort and the offline copy.
 * The list is always whole, so "is this a favourite" has one answer everywhere.
 */
class FavouritesViewModel internal constructor(
    private val isCurrent: () -> Boolean,
    private val unauthorized: suspend () -> Unit,
    private val fetch: suspend () -> List<Album>,
    write: suspend (String, Boolean) -> Unit,
    private val snapshots: SnapshotStore? = null,
    recovered: Flow<Unit> = emptyFlow(),
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    constructor(session: Session, sessions: SessionRepository, snapshots: SnapshotStore?, recovered: Flow<Unit>) : this(
        { sessions.isCurrent(session.token) }, { sessions.unauthorized(session.token) },
        { allFavourites { size, offset -> session.client.getAlbumList2(size, offset, AlbumListType.FAVOURITES) } },
        session.client::setFavourite, snapshots, recovered)

    private data class Loaded(val albums: List<Album>? = null, val loading: Boolean = false, val failed: Boolean = false, val answers: Int = 0)
    private val loaded = MutableStateFlow(Loaded())
    /** Albums marked here, latest last: they lead the list until it is loaded again. */
    private val marked = LinkedHashMap<String, Album>()
    private val writtenWhileLoading = HashSet<String>()
    private val edits = OptimisticEdits(viewModelScope, isCurrent, unauthorized, write) { id, _ ->
        writtenWhileLoading += id
        save()
    }
    val state: StateFlow<FavouritesState> = combine(loaded, edits.state) { list, edit ->
        FavouritesState(list.albums?.let { apply(it, edit.overrides) }, edit.overrides, list.loading, list.failed, list.answers)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, FavouritesState())
    /** A change the server refused; the switch has already gone back (BP-U-52). */
    val refused: Flow<String> = edits.refused
    private val saving = Mutex()
    private var job: Job? = null
    private var loadedAt: Long? = null

    init { viewModelScope.retryWhenBack(recovered, { loaded.value.failed }, { load(refresh = true) }) }

    /** Reuses a list loaded within [CollectionViewModel.FRESH_MS] unless [refresh] (pull-to-refresh, retry). */
    fun load(refresh: Boolean = false) {
        if (!refresh && (job?.isActive == true || loadedAt?.let { clock() - it < CollectionViewModel.FRESH_MS } == true)) return
        job?.cancel()
        job = viewModelScope.launch {
            loaded.update { it.copy(loading = true, failed = false) }
            if (loaded.value.albums == null) saved()?.let { list -> loaded.update { it.copy(albums = list) } }
            writtenWhileLoading.clear()
            try {
                val list = fetch()
                ensureActive()
                if (!isCurrent()) { loaded.update { it.copy(loading = false, failed = true) }; return@launch }
                loadedAt = clock()
                loaded.update { Loaded(list, answers = it.answers + 1) }
                // The answer includes every edit the server had before the request.
                edits.settle(keep = writtenWhileLoading.toSet())
                marked.keys.retainAll(edits.state.value.overrides.keys)
                save()
            } catch (e: CancellationException) { throw e }
            catch (_: SubsonicError.Unauthorized) { unauthorized(); loaded.update { it.copy(loading = false, failed = true) } }
            catch (_: Exception) { loaded.update { it.copy(loading = false, failed = true) } }
        }
    }

    fun set(album: Album, on: Boolean) {
        if (on) { marked.remove(album.id); marked[album.id] = album }
        edits.set(album.id, on)
    }

    private fun apply(list: List<Album>, overrides: Map<String, Boolean>): List<Album> {
        if (overrides.isEmpty()) return list
        val added = marked.values.filter { overrides[it.id] == true }.reversed()
        val addedIds = added.mapTo(HashSet()) { it.id }
        return added + list.filter { overrides[it.id] != false && it.id !in addedIds }
    }

    private suspend fun saved(): List<Album>? = onPhone { it.favourites() }

    /**
     * Keeps what the server has for the offline views (BP-U-53); a list never loaded isn't saved as if it were whole. Each
     * save takes the list as it is when its turn comes, so the last one written is the newest.
     */
    private suspend fun save() {
        saving.withLock {
            val now = loaded.value.albums?.let { apply(it, edits.confirmed) } ?: return
            onPhone { it.putFavourites(now) }
        }
    }

    /** The phone's copy is a convenience: a failed read or write leaves the list on screen as it is. */
    private suspend fun <T> onPhone(use: suspend (SnapshotStore) -> T): T? = snapshots?.let { store ->
        withContext(Dispatchers.IO) { try { use(store) } catch (e: CancellationException) { throw e } catch (_: Exception) { null } }
    }
}
