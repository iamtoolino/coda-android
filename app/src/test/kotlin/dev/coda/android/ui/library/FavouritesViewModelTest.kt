package dev.coda.android.ui.library

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import dev.coda.core.library.SnapshotStore
import dev.coda.core.subsonic.Album
import dev.coda.core.subsonic.SubsonicError
import dev.coda.core.testing.MemoryPageStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

/** The session's favourites (REQ-LIB-7, BP-U-50…53): one list for the menu, the Albums sort and the offline copy. */
@OptIn(ExperimentalCoroutinesApi::class)
class FavouritesViewModelTest {
    /** A server with favourites, newest first; [gate] holds its answers, [refuse] fails its writes. */
    private class Server(vararg start: Album) {
        var list = start.toList()
        var loads = 0
        var down = false
        var refuse: Exception? = null
        var listGate: CompletableDeferred<Unit>? = null
        var writeGate: CompletableDeferred<Unit>? = null
        val writes = mutableListOf<Pair<String, Boolean>>()
        suspend fun fetch(): List<Album> {
            loads++
            if (down) throw java.io.IOException()
            val answer = list
            listGate?.await()
            return answer
        }
        suspend fun write(id: String, on: Boolean) {
            writes += id to on
            writeGate?.await()
            refuse?.let { throw it }
            list = if (on) listOf(album(id)) + list.filter { it.id != id } else list.filter { it.id != id }
        }
    }
    private val store = SnapshotStore(MemoryPageStore())
    private var now = 0L
    private var unauthorized = 0
    private var signedIn = true

    private fun check(server: Server, recovered: Flow<Unit> = emptyFlow(), block: suspend TestScope.(FavouritesViewModel) -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val model = FavouritesViewModel({ signedIn }, { unauthorized++ }, server::fetch, server::write, store, recovered) { now }
        val owner = ViewModelStore().apply { put("favourites", model) }
        // A save still running on the IO dispatcher comes back to Main: wait for it before Main goes away.
        val work = model.viewModelScope.coroutineContext.job
        try { block(model) } finally { owner.clear(); withContext(NonCancellable) { work.join() }; Dispatchers.resetMain() }
    }
    /** The saved copy is read and written on the IO dispatcher: wait for real threads, then for the test's. */
    private suspend fun TestScope.settle(done: suspend () -> Boolean) {
        repeat(500) { advanceUntilIdle(); if (done()) return; withContext(Dispatchers.IO) { Thread.sleep(5) } }
        fail("not settled")
    }
    private val FavouritesViewModel.ids get() = state.value.albums?.map { it.id }

    /** BP-U-52: Now Playing knows only the album's id, so its heart waits for the list. */
    @Test fun theListTellsWhatAQueueItemDoesNot() = check(Server(album("a"))) { model ->
        assertFalse(model.state.value.listed)
        model.load(); settle { model.state.value.answers == 1 }
        assertTrue(model.state.value.listed); assertTrue(model.state.value.has(Album("a", "")))
    }

    /** BP-U-51, BP-U-52: a marked album leads the list at once, a removed one is gone at once, and the phone's copy follows the server. */
    @Test fun markingAndRemovingShowsAtOnceAndReachesTheServer() = check(Server(album("a"), album("b"))) { model ->
        model.load(); settle { model.state.value.answers == 1 }
        assertTrue(model.state.value.has(album("a"))); assertFalse(model.state.value.has(album("c")))
        model.set(album("c"), true); model.set(album("a"), false)
        runCurrent()
        assertEquals(listOf("c", "b"), model.ids)
        assertTrue(model.state.value.has(album("c"))); assertFalse(model.state.value.has(album("a")))
        settle { store.favourites()?.map { it.id } == listOf("c", "b") }
    }

    /** Marked again after a removal, it is the newest favourite, also before the list is loaded again. */
    @Test fun markingAgainMovesTheAlbumToTheFront() = check(Server(album("a"), album("b"))) { model ->
        model.load(); settle { model.state.value.answers == 1 }
        model.set(album("b"), false); advanceUntilIdle()
        model.set(album("b"), true); advanceUntilIdle()
        settle { model.ids == listOf("b", "a") }
    }

    /** BP-U-52: a refused change goes back to its old place and is reported once. */
    @Test fun aRefusedChangeGoesBack() {
        val server = Server(album("a"), album("b"), album("c"))
        check(server) { model ->
            val refused = mutableListOf<String>()
            val collector = launch { model.refused.collect { refused += it } }
            model.load(); settle { model.state.value.answers == 1 }
            server.refuse = java.io.IOException()
            model.set(album("b"), false); runCurrent()
            settle { refused == listOf("b") }
            assertEquals(listOf("a", "b", "c"), model.ids)
            model.set(album("d"), true)
            settle { refused == listOf("b", "d") }
            assertEquals(listOf("a", "b", "c"), model.ids)
            assertFalse(model.state.value.has(album("d")))
            collector.cancel()
        }
    }

    /** Quick taps: the writes go out one at a time, the last one wins, and another album's change isn't lost. */
    @Test fun quickChangesAreSentInOrder() {
        val server = Server(album("a"))
        check(server) { model ->
            model.load(); settle { model.state.value.answers == 1 }
            val gate = CompletableDeferred<Unit>(); server.writeGate = gate
            model.set(album("b"), true); runCurrent()
            model.set(album("b"), false); model.set(album("c"), true); model.set(album("b"), true); model.set(album("b"), false)
            gate.complete(Unit)
            settle { server.writes.size == 3 }
            assertEquals(listOf("b" to true, "b" to false, "c" to true), server.writes)
            settle { model.ids == listOf("c", "a") }
        }
    }

    /** BP-U-52: the failure of an older change neither reports nor undoes the newer one, which still goes out. */
    @Test fun aNewerChangeOutlivesTheOlderOnesFailure() {
        val server = Server(album("a"))
        check(server) { model ->
            val refused = mutableListOf<String>()
            val collector = launch { model.refused.collect { refused += it } }
            model.load(); settle { model.state.value.answers == 1 }
            val gate = CompletableDeferred<Unit>(); server.writeGate = gate; server.refuse = java.io.IOException()
            model.set(album("a"), false); runCurrent()
            model.set(album("a"), true); runCurrent()
            server.writeGate = null
            val first = server.refuse; server.refuse = null
            gate.completeExceptionally(first!!)
            settle { server.writes == listOf("a" to false, "a" to true) }
            advanceUntilIdle()
            assertEquals(emptyList<String>(), refused)
            assertEquals(listOf("a"), model.ids)
            collector.cancel()
        }
    }

    /** BP-U-53: changes made while the phone's copy is being written all reach it. */
    @Test fun thePhonesCopyEndsWithTheNewestList() {
        val server = Server(*Array(400) { album("a$it") })
        check(server) { model ->
            model.load(); settle { model.state.value.answers == 1 }
            repeat(40) { model.set(album("n$it"), true); runCurrent() }
            model.load(refresh = true)
            settle { server.writes.size == 40 && model.state.value.answers == 2 }
            settle { store.favourites()?.map { it.id } == model.ids }
            assertEquals(440, model.ids!!.size)
        }
    }

    /** A list that was on its way while an album was marked doesn't take the mark back; the next one settles it. */
    @Test fun aListAlreadyOnItsWayKeepsTheChange() {
        val server = Server(album("a"))
        check(server) { model ->
            model.load(); settle { model.state.value.answers == 1 }
            val gate = CompletableDeferred<Unit>(); server.listGate = gate
            model.load(refresh = true); settle { server.loads == 2 }
            model.set(album("b"), true); settle { server.list.size == 2 }
            gate.complete(Unit); settle { model.state.value.answers == 2 }
            assertEquals(listOf("b", "a"), model.ids)
            // Removed elsewhere since: the next answer is the truth.
            server.list = listOf(album("a"))
            model.load(refresh = true); settle { model.state.value.answers == 3 }
            assertEquals(listOf("a"), model.ids)
            assertFalse(model.state.value.has(album("b")))
        }
    }

    /** The saved list shows during an outage (BP-U-53), the way back loads it again, and a fresh list is reused. */
    @Test fun savedListShowsDuringAnOutageAndReloadsOnTheWayBack() {
        val server = Server(album("b")).apply { down = true }
        val back = MutableSharedFlow<Unit>()
        check(server, back) { model ->
            store.putFavourites(listOf(album("a")))
            model.load(); settle { model.state.value.failed }
            assertEquals(listOf("a"), model.ids)
            assertEquals(0, model.state.value.answers)
            server.down = false
            back.emit(Unit); settle { model.state.value.answers == 1 }
            assertEquals(listOf("b"), model.ids)
            assertFalse(model.state.value.failed)
            val loads = server.loads
            model.load(); advanceUntilIdle(); assertEquals(loads, server.loads)
            now += CollectionViewModel.FRESH_MS
            // Asked again each time: while the last list is still being saved, a load does nothing.
            settle { model.load(); model.state.value.answers == 2 }
        }
    }

    /** Without any list the album's own answer counts, and a change is not saved as if it were the whole list. */
    @Test fun beforeTheListIsKnownTheAlbumItselfTells() = check(Server().apply { down = true }) { model ->
        assertTrue(model.state.value.has(album("a").copy(starred = "2026-01-01T00:00:00Z")))
        assertFalse(model.state.value.has(album("a")))
        assertTrue(model.state.value.collection().loading)
        model.load(); settle { model.state.value.failed }
        assertFalse(model.state.value.collection().loading)
        model.set(album("a"), true); advanceUntilIdle()
        settle { model.state.value.has(album("a")) && model.state.value.edits.isNotEmpty() }
        assertNull(store.favourites())
    }

    @Test fun anExpiredSessionGoesBackAndAsksForTheLogin() {
        val server = Server(album("a"))
        check(server) { model ->
            model.load(); settle { model.state.value.answers == 1 }
            server.refuse = SubsonicError.Unauthorized()
            model.set(album("b"), true); settle { unauthorized == 1 }
            settle { model.ids == listOf("a") }
        }
    }

    /** An answer or a change that arrives after the account was left changes nothing and isn't saved. */
    @Test fun nothingLandsAfterSigningOut() {
        val server = Server(album("a"))
        check(server) { model ->
            model.load(); settle { store.favourites()?.map { it.id } == listOf("a") }
            val gate = CompletableDeferred<Unit>(); server.listGate = gate; server.list = listOf(album("b"))
            model.load(refresh = true); settle { server.loads == 2 }
            signedIn = false
            gate.complete(Unit); settle { !model.state.value.loading }
            assertEquals(listOf("a"), model.ids)
            model.set(album("c"), true); advanceUntilIdle()
            assertEquals(emptyList<Pair<String, Boolean>>(), server.writes)
            assertEquals(listOf("a"), store.favourites()?.map { it.id })
        }
    }

    /** A refresh during a load replaces it: one answer lands, the newer one. */
    @Test fun aSecondLoadReplacesTheFirst() {
        val server = Server(album("a"))
        check(server) { model ->
            val gate = CompletableDeferred<Unit>(); server.listGate = gate
            model.load(); settle { server.loads == 1 }
            server.list = listOf(album("b")); server.listGate = null
            model.load(refresh = true); settle { model.state.value.answers == 1 }
            gate.complete(Unit); advanceUntilIdle()
            assertEquals(listOf("b"), model.ids)
            assertEquals(1, model.state.value.answers)
            assertFalse(model.state.value.loading)
        }
    }

    companion object { fun album(id: String) = Album(id, "Album $id") }
}
