# ADR-009: Test infrastructure

## Decision

- **`FakeSubsonicServer`**, in the test fixtures of `:core`, implements the endpoints Coda uses on top of a
  synthetic library. It keeps state for the queue, bookmarks, ratings and playlists, and can simulate a lost server,
  broken transfers, errors and slow connections.
- **The synthetic library** contains only generated audio and covers.
- **Reference files** exported from the macOS code check every ported algorithm. Expected values for a port are
  never written by hand.
- **Time is injected**, so retries, backoff and expiry are tested in virtual time.
- There are no screenshot comparison tests and no coverage targets.

## Why

Losing the server exactly at a song boundary can't be reproduced reliably with a real server. Generated material
can be published with the source.

## Consequences

The fake server can drift from a real one. Behaviour that depends on the server, such as transcoding, must also be
checked against a real Navidrome.
