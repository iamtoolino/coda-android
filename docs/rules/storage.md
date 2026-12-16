# Behaviour rules: formats and storage

## Which format

| ID | Rule |
|---|---|
| BP-S-1 | A lossy original of up to 320 kbit/s is always fetched as it is, on any network. |
| BP-S-2 | Everything else (lossless, above 320 kbit/s, or unknown bitrate) is fetched as the original on unmetered Wi-Fi, and as Opus at 128 kbit/s on mobile data or a metered network such as a hotspot. |
| BP-S-3 | A complete original on the phone always plays first. A complete Opus copy plays too, except on unmetered Wi-Fi with the server reachable. There the original streams. |
| BP-S-4 | An Opus copy can be replaced by the original on Wi-Fi. An original is never replaced by a smaller copy. |
| BP-S-5 | A song keeps the format it started in. A network change applies from the next song. |
| BP-S-6 | Low free space never changes the format. |

## What stays on the phone

| ID | Rule |
|---|---|
| BP-S-10 | The current song and the next 2 to 10 songs (Songs cached ahead) are cached before they play, on any network. |
| BP-S-11 | Prefer offline keeps an album or playlist on the phone. Its songs are downloaded only on unmetered Wi-Fi. On other networks they wait, without asking. |
| BP-S-15 | Turning Prefer offline off deletes nothing. The songs then follow the normal times, and songs never played get a new heard-once time from that moment. |
| BP-S-12 | Cache queue ahead downloads the current queue once, on any network. |
| BP-S-13 | Other music stays for a time that depends on whether it was heard once or more often. Playing it again restarts the time. |
| BP-S-14 | The times are always ordered: heard once ≤ heard again ≤ kept. Moving one setting moves the others along with it. |

| Preset | Prefer offline | Heard once | Heard again |
|---|---|---|---|
| Use less space | as long as possible | 12 hours | 12 hours |
| **Balanced** (default) | as long as possible | 3 days | 2 weeks |
| Stream less | as long as possible | as long as possible | as long as possible |

Custom times run from 12 hours to 1 year, or as long as possible.

## What leaves

| ID | Rule |
|---|---|
| BP-S-20 | Keep free space is 1, 2, 5, 10, 15, 20, 30 or 50 GB (default 5). Coda deletes music to stay above it. |
| BP-S-21 | Music past its time goes first, then other music that isn't kept, earliest end date first. Prefer offline sets go last, and only as whole albums or playlists. |
| BP-S-22 | Songs that are playing, coming up or being written are never deleted. |
| BP-S-23 | While the server can't be reached, music leaves only when space is needed. Its time running out isn't enough. |
| BP-S-24 | Before a storage setting deletes music, Coda shows what will go and asks. |
| BP-S-25 | Covers are never evicted. They count as used space, and music makes room for them. |
| BP-S-26 | Waveforms outlive their audio file. They leave after a year, or beyond 20,000 songs. |
| BP-S-27 | Nothing Coda stores is included in Android backups. |
| BP-S-28 | The phone keeps the music and library of one account. Signing in to another account deletes the previous account's music, saved pages, queue copy, covers and plays not yet sent to the server. Signing in again to the same account, in any letter case, keeps everything. |
