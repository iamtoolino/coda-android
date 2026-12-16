package dev.coda.android.net

import android.content.Context
import android.net.*
import dev.coda.core.connectivity.NetworkState
import dev.coda.core.connectivity.Reachability
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * ADR-008: the process's one network watch (CodaApp owns it, never closed): one default-network callback and one
 * [UnderlyingNetwork], both on [NetworkPresence.handler], read from callbacks only. Its readings differ on purpose:
 * - [state], [switches], [changes]: the default network as the cache and playback see it (metered flag and transport,
 *   the underlying one under a VPN). LAN reachability deliberately does not depend on VALIDATED (internet access).
 * - [network], [blocked], [onServerNetworkChanged]: the server side's reading, see [usable].
 * - [available], [recovered]: events for "try again now" (the scrobble outbox; screens and accents).
 */
class NetworkMonitor(
    context: Context,
    /**
     * Runs on another default network or when one becomes usable again (it resets the server backoff), and when the network under a VPN default is handed over.
     */
    private val onServerNetworkChanged: () -> Unit,
) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    /** The underlying network decides whether a VPN counts, and gives its metered flag and transport. */
    private val underlying = UnderlyingNetwork(manager)

    /** The default network and its capabilities: read once at start, then from the callbacks only. */
    private var current: Network? = manager.activeNetwork
    private var caps: NetworkCapabilities? = current?.let { manager.getNetworkCapabilities(it) }

    // --- The cache and playback reading. From the callbacks' own values: while Android blocks the network for Coda,
    // `activeNetwork` is null, so asking the system would turn every block and unblock into a network switch.
    private fun read(): NetworkState = NetworkPresence.state(NetworkPresence.link(caps), underlying.link)
    /** Handovers of the network under a VPN default: one is a real switch even between networks with equal links (BP-C-9). */
    private var underlayHandovers = 0
    /**
     * Identifies the default network and its transports, and under a VPN the handovers beneath it; changes only on a real
     * switch, not on RSSI or bandwidth updates.
     */
    private fun readIdentity(): String {
        val network = current ?: return "none"
        val transports = listOf(NetworkCapabilities.TRANSPORT_WIFI, NetworkCapabilities.TRANSPORT_CELLULAR, NetworkCapabilities.TRANSPORT_ETHERNET,
            NetworkCapabilities.TRANSPORT_VPN).filter { caps?.hasTransport(it) == true }
        return "${network.networkHandle}/$transports/$underlayHandovers"
    }
    @Volatile var identity: String = readIdentity(); private set
    private val mutable = MutableStateFlow(read())
    val state = mutable.asStateFlow()
    /** Every callback, signal and bandwidth updates included. */
    val changes = signal()
    /** Real network switches only ([NetworkSwitch]); emitted before [changes]. */
    val switches = signal()
    private val switch = NetworkSwitch(identity, mutable.value)
    private fun changed() {
        identity = readIdentity(); mutable.value = read()
        if (switch.update(identity, mutable.value)) switches.tryEmit(Unit)
        changes.tryEmit(Unit)
    }

    // --- The server side's reading: the default network can carry background requests ([usable]). Not
    // VALIDATED: a Wi-Fi that reaches a LAN server without internet, or a blocked validation probe, must not close the
    // gate for good. A network that is up but unusable is left to the shared backoff. Read once at start, then from the
    // callbacks only.
    private fun usable(caps: NetworkCapabilities?) = caps == null || // unknown counts as online
        usable(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET), caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL))
    /** A VPN with no non-VPN network underneath (a VPN app in airplane mode) is no network. */
    private fun present() = NetworkPresence.present(
        current?.let { NetworkPresence.link(caps) ?: NetworkPresence.Link(vpn = false, unmetered = false, cellular = false) },
        underlying.link)
    private var online = present() && usable(caps)
    private val mutableNetwork = MutableStateFlow(level(present(), online))
    /** The reading for the shared state (Reachability), which also tells "no network" from "a network that can't be used". */
    val network = mutableNetwork.asStateFlow()
    private val mutableBlocked = MutableStateFlow(false)
    /**
     * Android blocks the default network for Coda (Doze, app standby, Battery Saver, Data Saver, the background
     * block). Not a network state: failures meanwhile just don't count (Reachability.blocked).
     */
    val blocked = mutableBlocked.asStateFlow()
    /**
     * Diagnostics only: the Data Saver state for Coda (`RESTRICT_BACKGROUND_STATUS_*`: 1 off, 2 allowed, 3 on).
     * Cached from the network callbacks, so the log line never calls the system under Reachability's lock.
     */
    @Volatile var restrictBackground: Int = manager.restrictBackgroundStatus
        private set
    private fun level(present: Boolean, usable: Boolean) = when {
        !present -> Reachability.Network.NONE
        usable -> Reachability.Network.USABLE
        else -> Reachability.Network.BLOCKED
    }
    /** True on another default network, or when one becomes usable again. */
    private fun update(switched: Boolean): Boolean {
        val present = present()
        val was = online
        online = present && usable(caps)
        mutableNetwork.value = level(present, online)
        val came = online && (switched || !was)
        if (came) onServerNetworkChanged()
        return came
    }

    // --- Events.
    /** A usable network came: another default one, one that became usable, or the one under a VPN (the scrobble outbox tries now). */
    val available = signal()
    /**
     * [available], and each time the default network becomes VALIDATED: a network is often there before it
     * carries traffic (after airplane mode, behind a VPN); once it is validated, everything waiting tries again at once.
     */
    val recovered = signal()
    private val validation = Validation<Network>()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        // No onAvailable: its capabilities follow at once, and the events must come after the readings they are about.
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            val switched = network != current
            current = network
            caps = capabilities
            restrictBackground = manager.restrictBackgroundStatus
            val came = update(switched)
            changed()
            val validated = validation.update(network, capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
            if (came) available.tryEmit(Unit)
            if (came || validated) recovered.tryEmit(Unit)
        }
        override fun onLost(network: Network) {
            if (network != current) return
            current = null
            caps = null
            mutableBlocked.value = false
            validation.lost()
            update(false)
            changed()
        }
        override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
            // Delivered after onCapabilitiesChanged for a new default network, so [current] is already set.
            restrictBackground = manager.restrictBackgroundStatus
            if (network == current) mutableBlocked.value = blocked
        }
    }
    init {
        underlying.start {
            // Under a VPN default the underlay's handover is the real network change (the VPN itself stays): playback and
            // the read-ahead retry at once ([switches]), also between two networks with equal links (BP-C-9, BP-C-10).
            val handover = switched(it, NetworkPresence.link(caps)?.vpn == true)
            if (handover) underlayHandovers++
            val came = update(handover)
            if (it.link || handover) changed()
            if (came) { available.tryEmit(Unit); recovered.tryEmit(Unit) }
        }
        manager.registerDefaultNetworkCallback(callback, NetworkPresence.handler)
    }

    companion object {
        /** An event without a value. DROP_OLDEST: one slow collector never makes the others miss the latest event. */
        private fun signal() = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        /** The capability rule (pure, unit-tested): internet, and no captive portal detected. VALIDATED does not matter. */
        fun usable(internet: Boolean, captivePortal: Boolean): Boolean = internet && !captivePortal
        /** Pure, unit-tested: an underlying-network update is a network change when the default is a VPN. */
        fun switched(update: Underlay.Update, activeVpn: Boolean): Boolean = activeVpn && update.handover
    }
}

/**
 * A real network switch is a new active network or transports ([NetworkMonitor.identity])
 * or a new [NetworkState] (available, metered, cellular: e.g. the network under a VPN handed over
 * from Wi-Fi to mobile data). A capability update of the same network with the same state (signal strength,
 * bandwidth, validation) is not one. Not thread-safe; the monitor calls it on its callback handler.
 */
class NetworkSwitch(private var identity: String, private var state: NetworkState) {
    /** True when [identity] or [state] differs from the last call (or the initial values). */
    fun update(identity: String, state: NetworkState): Boolean {
        val switched = identity != this.identity || state != this.state
        this.identity = identity; this.state = state
        return switched
    }
}

/** Tells when the default network becomes validated: a new one, or the same one after it had lost its validation. */
class Validation<N : Any> {
    private var validated: N? = null
    fun update(network: N, isValidated: Boolean): Boolean {
        val became = isValidated && network != validated
        validated = network.takeIf { isValidated }
        return became
    }
    fun lost() { validated = null }
}
