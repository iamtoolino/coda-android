package dev.coda.core.connectivity

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Whether a car is browsing (BP-U-42); [Reachability] counts it as attended, so in a dead zone the car moves to the phone's
 * music and back. Android Auto browses through Media3's legacy bridge, which never reports a disconnect, so a car counts
 * for [WINDOW_MS] after the car host's last request ([request]). One timer per burst of requests, no polling. [nowMs] is a
 * monotonic clock.
 */
class CarBrowsing(private val scope: CoroutineScope, private val nowMs: () -> Long) {
    private val mutable = MutableStateFlow(false)
    val browsing: StateFlow<Boolean> = mutable.asStateFlow()
    private var lastRequestAt = 0L
    private var expiry: Job? = null

    @Synchronized fun request() {
        lastRequestAt = nowMs()
        mutable.value = true
        // A running timer reads the new time.
        if (expiry == null) expiry = scope.launch {
            while (true) delay(left() ?: break)
        }
    }

    /** The rest of the window; null once it is over (the car no longer counts). */
    @Synchronized private fun left(): Long? {
        val left = lastRequestAt + WINDOW_MS - nowMs()
        if (left > 0) return left
        mutable.value = false
        expiry = null
        return null
    }

    companion object {
        const val WINDOW_MS = 5 * 60_000L
    }
}
