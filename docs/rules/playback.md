# Behaviour rules: playback and queue

## Playing

| ID | Rule |
|---|---|
| BP-P-1 | Previous restarts the song after 3 seconds or at the first queue entry. Otherwise it goes to the previous entry. |
| BP-P-2 | Pause and resume fade over about 150 ms. Unplugging headphones stops the sound at once. |
| BP-P-3 | The same song can be in the queue more than once. Each entry is its own occurrence, and edits never confuse two of them. |
| BP-P-4 | Shuffle is a one-time action that reorders songs. There is no shuffle mode. |
| BP-P-5 | An original stream and a file on the phone are always seekable. An Opus transcode is seekable once the whole file is on the phone, or when the server supports `transcodeOffset`. |
| BP-P-6 | A song that can't be played is skipped if it is missing, unreadable or keeps failing while the server answers. After 5 such songs in a row, Coda stops on the error. |
| BP-P-7 | When the server doesn't answer, Coda waits ([BP-C-8](connection.md)). It doesn't skip. |
| BP-P-8 | A rejected sign-in stops playback and asks for the password. It never counts as a broken song. |

## ReplayGain

| ID | Rule |
|---|---|
| BP-P-10 | Album gain applies when the song is played as part of an album run and has album gain. Otherwise track gain applies. |
| BP-P-11 | A song without a usable gain value plays at −9 dB while ReplayGain is on. |
| BP-P-12 | The gain is limited by the peak value, so it never causes clipping. |
| BP-P-13 | The gain is fixed when a song starts. Later queue edits don't change its volume. |

## Queue handoff

| ID | Rule |
|---|---|
| BP-P-20 | A queue this phone saved is restored silently, also when the server can't be reached, but only into an empty queue. |
| BP-P-21 | A queue from another device is offered on Home as "Continue from …". It is never applied without a tap, or an explicit voice request under BP-P-30. |
| BP-P-22 | Coda saves the queue on pause, stop, skip, track change, queue edit and exit, and every 15 seconds while playing with the screen on. |
| BP-P-23 | Each save also writes a copy on the phone. With the screen off, the position is copied there every 60 seconds without a request. |
| BP-P-24 | If another device saved while this phone was offline, Coda keeps its own queue and stops saving to the server until the user takes the other queue, dismisses the offer or edits the queue. |
| BP-P-25 | Conflicts are detected with the server's clock only. |

## Starting without a title

| ID | Rule |
|---|---|
| BP-P-30 | "Play music on Coda" uses the first of these that exists: this phone's own queue, another device's queue, the 4 newest unrated albums, albums rated 4 stars or more and added in the last year (only with at least 10 rated albums), random albums. |
| BP-P-31 | Android's own resume control uses the same order but never plays another device's queue. |
| BP-P-32 | A queue started this way is saved to the server only once it is audibly playing. A failed start leaves the server's queue untouched. |

## Scrobbling and Continue Listening

| ID | Rule |
|---|---|
| BP-P-40 | A completed play is written to the phone first, then sent oldest first with its original time. Up to 500 plays are kept for up to 14 days. |
| BP-P-41 | Plays are only sent to the account that played them. |
| BP-P-42 | "Now playing" is a hint for other clients. It isn't stored, and it isn't sent with the screen off. |
| BP-P-43 | Continue Listening changes only when a song ends naturally in an album run. It holds the 20 newest albums. |
| BP-P-44 | Bookmarks written by other apps are never changed or deleted. |
