package dev.coda.android.ui.library

import dev.coda.core.library.AlbumSectionKind
import dev.coda.core.subsonic.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

/** Item 1 (paged album lists) and item 7 (reload when the network is back). */
@OptIn(ExperimentalCoroutinesApi::class)
class CollectionPagingTest {
    private fun library(count: Int) = (0 until count).map { Album("a%04d".format(it), "Album %04d".format(it)) }
    private fun check(block: suspend TestScope.() -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try { block() } finally { Dispatchers.resetMain() }
    }
    private class Server(val all: List<Album>) {
        val requests = mutableListOf<Triple<AlbumListType, Int, Int>>()
        /** Requests from this offset on fail. */
        var downFrom = Int.MAX_VALUE
        suspend fun page(type: AlbumListType, offset: Int, size: Int): AlbumListPage {
            requests += Triple(type, offset, size)
            if (offset >= downFrom) throw SubsonicError.Network(java.io.IOException())
            return AlbumListPage(all.drop(offset).take(size), null)
        }
    }
    private fun TestScope.model(server: Server, recovered: kotlinx.coroutines.flow.Flow<Unit> = kotlinx.coroutines.flow.emptyFlow()) =
        CollectionViewModel({ true }, {}, server::page, { emptyList() }, { error("unused") }, null, 100, recovered, StandardTestDispatcher(testScheduler))

    @Test fun aRetryCarriesOnWhereThePagingFailedWithoutDuplicates() = check {
        val server = Server(library(250)).also { it.downFrom = 100 }
        val model = model(server)
        model.albums(AlbumListType.ALPHABETICAL, AlbumSectionKind.TITLE); advanceUntilIdle()
        assertTrue(model.state.value.moreFailed); assertEquals(100, model.state.value.albums.size)
        server.downFrom = Int.MAX_VALUE; server.requests.clear()
        model.loadMore(); model.loadMore(); advanceUntilIdle() // a second call while one is running adds no request
        assertEquals(listOf(100, 200), server.requests.map { it.second })
        assertTrue(model.state.value.complete); assertFalse(model.state.value.moreFailed)
        assertEquals(server.all.map { it.id }, model.state.value.albums.map { it.id })
    }

    @Test fun anExactMultipleEndsWithAnEmptyPage() = check {
        val server = Server(library(600))
        val model = model(server)
        model.albums(AlbumListType.ALPHABETICAL, AlbumSectionKind.TITLE); advanceUntilIdle()
        assertEquals(listOf(0, 100, 600), server.requests.map { it.second })
        assertTrue(model.state.value.complete); assertEquals(600, model.state.value.albums.size)
        model.loadMore(); advanceUntilIdle()
        assertEquals("A complete list asks for nothing more", 3, server.requests.size)
    }

    @Test fun eachPagedSortRequestsItsOwnListType() = check {
        for (sort in AlbumSort.entries - AlbumSort.FAVOURITES) {
            val server = Server(library(30))
            val model = model(server)
            model.albums(sort.type, sort.sections); advanceUntilIdle()
            assertEquals(listOf(Triple(sort.type, 0, 100)), server.requests)
            assertTrue(model.state.value.complete)
        }
    }

    @Test fun aFailedFirstPageReloadsItselfWhenTheNetworkIsBack() = check {
        val server = Server(library(10)).also { it.downFrom = 0 }
        val recovered = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val model = model(server, recovered)
        model.albums(AlbumListType.ALPHABETICAL, AlbumSectionKind.TITLE); advanceUntilIdle()
        assertTrue(model.state.value.failed)
        server.downFrom = Int.MAX_VALUE
        recovered.tryEmit(Unit); advanceUntilIdle()
        assertFalse(model.state.value.failed)
        assertEquals(10, model.state.value.albums.size)
    }
}
