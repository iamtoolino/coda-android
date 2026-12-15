package dev.coda.core.connectivity

import dev.coda.core.connectivity.Reachability.Link
import dev.coda.core.library.CarFallback
import dev.coda.core.subsonic.SubsonicError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BP-U-42: with the screen off and nothing playing, a browsing car still notices a lost server, and its return. */
@OptIn(ExperimentalCoroutinesApi::class)
class CarBrowsingTest {
    private fun TestScope.at(ms: Long) { advanceTimeBy(ms - testScheduler.currentTime); runCurrent() }
    private fun TestScope.car() = CarBrowsing(backgroundScope) { testScheduler.currentTime }

    private class Server { var up = true; var probes = 0; var answersAfterMs = 0L }
    private fun TestScope.machine(server: Server, car: CarBrowsing) = Reachability(backgroundScope, { testScheduler.currentTime }, {
        server.probes++
        kotlinx.coroutines.delay(server.answersAfterMs)
        server.up.also { if (!it) throw SubsonicError.Network(java.io.IOException("down")) }
    }, attended = car.browsing)

    @Test fun aCarCountsForTheWindowAfterItsLastRequest() = runTest {
        val car = car()
        assertFalse(car.browsing.value)
        car.request()
        assertTrue(car.browsing.value)
        at(CarBrowsing.WINDOW_MS - 1_000)
        car.request()
        at(2 * CarBrowsing.WINDOW_MS - 1_001)
        assertTrue("the second request extended it", car.browsing.value)
        at(2 * CarBrowsing.WINDOW_MS - 1_000)
        assertFalse("over", car.browsing.value)
        car.request()
        assertTrue("and again", car.browsing.value)
    }

    @Test fun aBrowsingCarMovesToThePhoneAndBack() = runTest {
        val server = Server().apply { up = false }
        val car = car()
        val r = machine(server, car)
        runCurrent()
        car.request()
        at(20_000)
        r.failed()
        at(20_000 + Reachability.CONFIRM_MS)
        assertEquals(Link.UNREACHABLE, r.state.value.link)
        assertTrue(CarFallback.phoneFirst(r.state.value))
        // No car request reaches the server now: the shared state's own probes find it again.
        server.up = true
        at(120_000)
        assertEquals(Link.ONLINE, r.state.value.link)
        assertFalse(CarFallback.phoneFirst(r.state.value))
    }

    /** Every car request meanwhile goes to the phone at once; after a pause without probes the server is asked again. */
    @Test fun anUnreachableVerdictHoldsWhileProbedAndAgesAfterwards() = runTest {
        // Every probe runs into its full timeout: the longest gaps.
        val server = Server().apply { up = false; answersAfterMs = 2 * Reachability.PROBE_TIMEOUT_MS }
        val car = car()
        val r = machine(server, car)
        runCurrent()
        assertFalse("online", r.surelyDown())
        car.request()
        at(20_000)
        r.failed()
        at(20_000 + Reachability.CONFIRM_MS + Reachability.PROBE_TIMEOUT_MS)
        for (s in 40L..300L) { at(s * 1_000); assertTrue("probed, at $s s", r.surelyDown()) }
        // The window is over: no more probes, the verdict gets old.
        at(CarBrowsing.WINDOW_MS + 2 * Reachability.RECENT_MS)
        assertEquals(Link.UNREACHABLE, r.state.value.link)
        assertFalse(r.surelyDown())
        // A request asked in vain: the next ones don't wait for the server.
        r.failed()
        assertTrue(r.surelyDown())
        // An answer, before the state is back online.
        r.succeeded()
        assertEquals(Link.UNREACHABLE, r.state.value.link)
        assertFalse(r.surelyDown())
    }

    @Test fun offlineIsSurelyDownWithoutAFailure() = runTest {
        val r = machine(Server(), car())
        runCurrent()
        r.network(Reachability.Network.NONE)
        at(Reachability.OFFLINE_AFTER_MS + 1_000)
        assertEquals(Link.OFFLINE, r.state.value.link)
        assertTrue(r.surelyDown())
    }

    @Test fun withoutACarAnIdleCodaCountsNothing() = runTest {
        val server = Server().apply { up = false }
        val r = machine(server, car())
        at(1_000)
        r.failed()
        at(60_000)
        assertEquals(Link.ONLINE, r.state.value.link)
        assertEquals(0, server.probes)
    }
}
