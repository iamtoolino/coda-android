# ADR-006: Artwork

## Decision

- A cover is identified by account, cover id and size. The address with credentials is built only for the request,
  so it never reaches a cache key or a file name.
- Coda asks for 472 pixels in grids, rows and the mini player, and 1440 pixels for album pages and Now Playing.
  Android Auto, the media session and the Home background use 288, 1024 and 64 pixels.
- Every fetched size is kept in one durable store per account. It is never evicted (BP-S-25).
- A cover is fetched again when the server reports a new cover id for the album. The old one stays visible until
  the new one is ready.
- Other apps get artwork through a content provider that isn't exported. Trusted media controllers receive a
  read permission, and each address is signed with a key made on the phone.
- Covers are always loaded from the configured server. Artist image addresses on other hosts are ignored.

## Why

The notification, lock screen and car display need artwork but must not receive an address with credentials.
Keeping covers makes the offline library look complete, and they are small compared with the music.

## Consequences

Some servers ignore the requested size. Coda scales oversized covers down while decoding, so they don't use
excessive memory.
