package dev.coda.android.playback

import dev.coda.core.playback.PlaybackController
import dev.coda.core.subsonic.SubsonicError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * One recovery probe per due retry, on the controller's thread. The session and recovery target
 * are captured with the request; a result that arrives after either changed is discarded, so a stale
 * Unauthorized can neither stop newer playback nor invalidate a newer login.
 */
internal class ConnectionProbe(
    private val controller: PlaybackController,
    private val session: () -> Session?,
    private val unauthorized: suspend (UUID) -> Unit,
    private val nowMs: () -> Long,
) {
    class Session(val token: UUID, val ping: suspend () -> Unit)

    /**
     * The service's probe loop (BP-C-9, BP-C-10; runs until cancelled). It acts only while a wait has a retry scheduled, once
     * that retry is due; no polling. Not collectLatest: a state change inside [runIfDue] (the stop on Unauthorized) must not
     * cancel the sign-out that follows it; only the sleep before a probe is cut short.
     */
    suspend fun run() {
        while (true) {
            // A paused wait has no probe scheduled (Play, Retry or a network switch schedules one).
            val waiting = controller.state.first { it.waiting?.scheduled == true }.waiting!!
            // Sleep until the retry is due; a changed wait (Retry, Play, a network switch, its end) wakes it early.
            val untilDueMs = waiting.retryAtMs - nowMs()
            if (untilDueMs > 0) { withTimeoutOrNull(untilDueMs) { controller.state.first { it.waiting != waiting } }; continue }
            dev.coda.android.diag.BatteryLog.count(dev.coda.android.diag.BatteryIds.PROBE_LOOP)
            runIfDue()
            // A due probe that left the wait as it was (the session changed during the ping) runs again, but not in a hot loop.
            if (controller.state.value.waiting == waiting) delay(REPEAT_MS)
        }
    }

    suspend fun runIfDue() {
        val waiting = controller.recovery.waiting ?: return
        if (!controller.recovery.due(nowMs())) return
        val requested = session()
        if (requested == null) { controller.probeFailed(); return }
        fun sameSession() = session()?.token == requested.token
        fun sameTarget() = controller.recovery.waiting?.target == waiting.target
        try {
            requested.ping()
            if (sameSession()) controller.probeSucceeded(waiting.target)
        } catch (e: CancellationException) { throw e }
        catch (_: SubsonicError.Unauthorized) {
            if (!sameSession() || !sameTarget()) return
            controller.stop()
            unauthorized(requested.token)
        } catch (_: Exception) {
            if (sameSession() && sameTarget() && controller.recovery.waiting?.retryAtMs == waiting.retryAtMs) controller.probeFailed()
        }
    }

    private companion object { const val REPEAT_MS = 200L }
}
