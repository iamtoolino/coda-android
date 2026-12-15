# Requirements

What Coda for Android must do. The exact behaviour is in the [behaviour rules](README.md), and the technical
choices are in the [ADRs](adr/README.md).

Coda has the same product semantics as Coda for macOS. It doesn't copy its interface.

## Identity

These five define the product and aren't traded against other goals.

| ID | Requirement | Accepted when |
|---|---|---|
| REQ-ID-1 | **Accent colour from the artwork.** The macOS selection algorithm is ported 1:1. AndroidX Palette and Material You are not used. | With the same pixels, the colour is within ±1/255 per channel and has the same kind. With Android's own JPEG decoder it is within ±2/255 and has the same kind. |
| REQ-ID-2 | **Sample-exact gapless playback** for FLAC, MP3 with a LAME/Xing header, AAC in M4A, Opus and Ogg Vorbis. It holds for original streams, Opus transcodes, cached files and transitions between them. | Tracks cut from one continuous signal play with exactly the encoded number of samples, and nothing is inserted, lost or shifted at a transition. |
| REQ-ID-3 | **Artwork first, dark design.** Large covers lead Home, album pages and Now Playing. The accent colours links, progress, play buttons and selection. | Screens match the rules in [interface.md](rules/interface.md). |
| REQ-ID-4 | **Fast and calm.** Motion is restrained, and cached content shows without a blocking spinner. | Home appears from cached data in under 1.5 s after a cold start. Scrolling a 2,000-album grid doesn't stutter. |
| REQ-ID-5 | **A native Android app that is still recognisably Coda.** | Adaptive and themed launcher icon, splash screen, media notification and predictive back all work. |

## Library and playback

| ID | Requirement |
|---|---|
| REQ-LIB-1 | Sign in to one Navidrome or OpenSubsonic server with address, user name and password. |
| REQ-LIB-2 | Home shows Recently Played, Recently Added, Favourites and Playlists, in that order. |
| REQ-LIB-3 | Browse albums, artists and playlists. Discographies are chronological, and multi-disc albums, compilations and per-track artist credits are shown correctly. |
| REQ-LIB-4 | Search artists, albums and songs. |
| REQ-LIB-5 | Rate albums. Songs are not rated. |
| REQ-LIB-6 | Create, rename and delete playlists, and add or remove their songs. |
| REQ-LIB-7 | Mark albums as favourites, and find them on Home, in Albums and in Android Auto. Songs and artists have no favourites. |
| REQ-PLAY-1 | The queue is visible and editable: reorder, remove, play next, add to the end, clear, and save as a playlist. It is grouped by album. |
| REQ-PLAY-2 | Stream the original file and seek in it. Use a smaller format on mobile data where that saves data ([BP-S-1](rules/storage.md)). |
| REQ-PLAY-3 | ReplayGain can be on or off. Coda chooses album or track gain itself. |
| REQ-PLAY-4 | Report now playing and completed plays to the server. |
| REQ-PLAY-5 | Restore the queue and position after a restart. |
| REQ-PLAY-6 | Hand the queue over between devices through the server's play queue. Another device's queue is offered and never applied on its own. |
| REQ-PLAY-7 | Continue Listening resumes albums through the album-resume bookmarks that Coda for macOS also uses. |

## Mobile

| ID | Requirement |
|---|---|
| REQ-MOB-1 | Play in the background with notification, lock screen, headset and Bluetooth controls. Handle audio focus, and pause when headphones are unplugged. |
| REQ-MOB-2 | Survive a switched-off screen, process death and an unreliable network without crashing or losing the queue. |
| REQ-MOB-3 | Keep playing from the phone when the server can't be reached. If the next song isn't on the phone, wait and continue without user action when the server answers. |
| REQ-MOB-4 | Keep music on the phone within the free space the user allows, and cache upcoming songs. Albums and playlists can be set to Prefer offline. |
| REQ-MOB-5 | Android Auto: browse Home shelves, albums, artists and playlists, search, use voice, and control the queue. |
| REQ-MOB-6 | A mini player on every library screen opens Now Playing. The queue is a sheet. |
| REQ-MOB-7 | Edge-to-edge layout, predictive back, system font scaling and TalkBack. |
| REQ-MOB-8 | Use little battery: no polling without a reason, and no background requests while paused. |
| REQ-MOB-9 | Every screen works in portrait and landscape and follows the system's rotation setting. |

## Settings

REQ-SET-1: Coda has only these settings. A new one needs a requirement first.

| Setting | Values | Default |
|---|---|---|
| ReplayGain | on, off | off |
| Only complete albums | on, off | off |
| Songs cached ahead | 2 to 10 | 4 |
| Music storage | a preset or three custom times, and Keep free space ([storage.md](rules/storage.md)) | Balanced, 5 GB free |
| Account | sign out | |

## Quality

| ID | Requirement |
|---|---|
| REQ-Q-1 | Android 16 (API 36) or newer on phones, foldables and tablets, arm64. |
| REQ-Q-2 | No analytics, ads or tracking. Coda talks only to the configured server. |
| REQ-Q-3 | Credentials are encrypted on the phone and never appear in logs, file names, cache keys or other apps. |
| REQ-Q-4 | Apache-2.0. Licences of bundled libraries are included in the app, and nothing under the GPL is shipped. |
| REQ-Q-5 | Automated tests use a synthetic library only. |

## Out of scope

Downloading the whole library, several servers at once, Wear OS, Chromecast, a light theme, lyrics,
podcasts, audiobooks and app stores.
