# ADR-004: Track cache

Rules: [storage.md](../rules/storage.md).

## Decision

- One cache holds **complete files** for playback, read-ahead and Prefer offline. Downloads go to a partial file
  and are renamed when complete. A partial file never counts as cached.
- Files are named by a hash of song id and format, inside a folder per account. They are stored in Android's
  no-backup storage, because the system may clear the normal cache folder at any time.
- The index is in the account's database ([ADR-005](005-persistence.md)).
- One pure planner decides what is deleted. The preview in Settings and the actual deletion both use it, so they
  always agree.
- Prefer offline and Cache queue ahead run as a user-initiated data transfer job with one notification. The
  read-ahead runs in the playback service.
- The unmetered rule is checked by Coda itself. Android's own unmetered constraint also needs a validated
  internet connection, and a server on a local network doesn't have one.

## Why

Complete files can be played by any engine, analysed for waveforms and counted exactly. Media3's `SimpleCache`
stores fragments that only ExoPlayer can read.

## Consequences

- A song streamed while it isn't cached can be fetched twice: once by the stream and once by the read-ahead.
- Opus transcodes have no length in advance. Their size is estimated until the download ends.
