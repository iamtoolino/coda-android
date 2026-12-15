# ADR-008: Connection recovery

Rules: [connection.md](../rules/connection.md).

## Decision

- **`ConnectivityRecovery`** is a state machine in `:core` with two states: normal, and waiting for one queue
  occurrence at a position. Coda enters the waiting state itself and doesn't depend on when the engine reports an error.
- If there is no network and the next song isn't on the phone, the engine gets no next item. Playback then always ends
  cleanly at the song boundary.
- **`Reachability`** is the one connection state for the whole app. It is fed by the network, by the result of
  every server request and by its own `ping`.
- **`NetworkMonitor`** is the app's one watch on Android's networks. The connection state, the cache, playback, the
  scrobble outbox and the screens all read from it, and nothing else registers a network callback.
- **`ServerGate`** holds back background requests while offline or during a shared backoff, so a pending queue save
  and pending plays go out together.
- The media session reports buffering while waiting.
- Android's "validated" network flag doesn't decide whether a network is usable, because a server on a local network works
  without internet. It only tells waiting screens to try again.

## Why

Engines report a lost connection at different moments. An explicit state gives the same behaviour each time, can be
tested in virtual time and gives the UI something to show. Separate retry timers in each feature would keep the mobile
radio awake.

## Consequences

- A slow server isn't offline. The 30-second request timeout decides.
- A wrong password, a missing song and a damaged file are not connection errors and never lead to waiting.
