# ADR-005: Persistence

## Decision

| Data | Where |
|---|---|
| Library pages, offline catalogue with search, accents, waveforms, cover and cache index | Room database `library.db`, one per account |
| Settings | Preferences DataStore |
| Sign-in | AES-256-GCM file, key in the Android Keystore |
| This phone's queue | One JSON file per account, replaced atomically |
| Plays waiting for the server | One JSON file, replaced atomically |

- **Cache tables are authoritative.** They say what is on the phone and what the user wants to keep.
- **Catalogue tables can be rebuilt** from the server.
- Every schema version is exported to `store/schemas` and needs a real migration with a test. The database is never
  dropped to change its schema.
- Saved library pages are limited to 20 MB. Pages of Prefer offline albums and playlists don't count as removable.
- Everything is excluded from Android backup.

## Why

Offline browsing needs search, sorting and joins between songs, albums and cached files. Coda needs the password
itself, because Subsonic's token is derived from it with a new salt for each request.

## Consequences

- The Keystore key doesn't move to a new phone, so the user signs in again there.
- Signing in to another account starts with that account's own database and files.
