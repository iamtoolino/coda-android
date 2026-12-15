package dev.coda.android.ui.library

import dev.coda.core.subsonic.SubsonicError
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** [overrides]: the edited values by item id, over whatever a list or page still says. */
data class EditState<T>(val overrides: Map<String, T> = emptyMap(), val busy: Boolean = false, val failed: Boolean = false, val failedId: String? = null)

/**
 * "Change now, go back if the server refuses" for album ratings and favourites (BP-U-52). An edit shows at once; the
 * writes go out one at a time, and of several edits to one item only the latest waits. Used on the main thread only.
 */
class OptimisticEdits<T>(
    private val scope: CoroutineScope,
    private val current: () -> Boolean,
    private val unauthorized: suspend () -> Unit,
    private val write: suspend (String, T) -> Unit,
    /** The server has this value now ([state] already says so). */
    private val written: suspend (String, T) -> Unit = { _, _ -> },
) {
    private val mutable = MutableStateFlow(EditState<T>())
    val state = mutable.asStateFlow()
    private val refusals = MutableSharedFlow<String>(extraBufferCapacity = 8)
    /** The id of each edit that went back, once. */
    val refused = refusals.asSharedFlow()
    /** What the server has of the edits so far. */
    var confirmed: Map<String, T> = emptyMap()
        private set
    private val waiting = LinkedHashMap<String, T>()
    private var job: Job? = null

    fun set(id: String, value: T) {
        if (!current()) return
        waiting[id] = value
        mutable.value = EditState(confirmed + waiting, busy = true)
        if (job?.isActive != true) job = scope.launch { send() }
    }

    /** Drops confirmed edits the loaded data now includes, except [keep]. */
    fun settle(keep: Set<String>) {
        confirmed = confirmed.filterKeys { it in keep }
        mutable.value = mutable.value.copy(overrides = confirmed + waiting)
    }

    private suspend fun send() {
        while (true) {
            val (id, value) = waiting.entries.firstOrNull()?.toPair() ?: break
            try {
                write(id, value)
                currentCoroutineContext().ensureActive()
                if (!current()) return
                confirmed = confirmed + (id to value)
                // Edited again meanwhile: the newer value goes out next.
                if (waiting[id] == value) waiting.remove(id)
                mutable.value = mutable.value.copy(overrides = confirmed + waiting, busy = waiting.isNotEmpty())
                written(id, value)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (!current()) return
                // Edited again meanwhile: the newer value decides, the older one's failure says nothing.
                if (e !is SubsonicError.Unauthorized && waiting[id] != value) continue
                if (e is SubsonicError.Unauthorized) waiting.clear() else waiting.remove(id)
                mutable.value = EditState(confirmed + waiting, busy = waiting.isNotEmpty(), failed = true, failedId = id)
                if (e is SubsonicError.Unauthorized) { unauthorized(); return }
                refusals.tryEmit(id)
            }
        }
    }
}
