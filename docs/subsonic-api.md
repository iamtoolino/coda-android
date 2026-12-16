# Server API used by Coda

Coda uses the Subsonic API 1.16.1 with some OpenSubsonic fields.

## Every request

- Sent to `<server>/rest/<endpoint>.view` with user name, salt and token (`md5(password + salt)`), and a new salt each
  time. The client name is "Coda on" and the device name.
- Changes are sent as a form body, so long queues don't exceed the address length. `setRating` and `scrobble`, which
  carry only a few values, are sent in the address.
- Redirects follow BP-C-5 in [connection.md](rules/connection.md).
- Navidrome's `X-Total-Count` header is used for paging when the server sends it.

## Endpoints

| Endpoint | Used for |
|---|---|
| `ping` | Finding the server (without credentials), checking the sign-in, checking the connection |
| `getOpenSubsonicExtensions` | Whether the server supports `transcodeOffset` |
| `getAlbumList2` | Home shelves, album list and its sort orders, choosing music to start |
| `getArtists`, `getArtist`, `getAlbum`, `getSong` | Library pages and album resume |
| `search3` | Search, voice search and an artist's appearances on other albums |
| `getPlaylists`, `getPlaylist`, `createPlaylist`, `updatePlaylist`, `deletePlaylist` | Playlists |
| `setRating` | Album ratings |
| `star`, `unstar` | Album favourites |
| `scrobble` | Now playing and completed plays |
| `getPlayQueue`, `savePlayQueue` | Queue handoff |
| `getBookmarks`, `createBookmark`, `deleteBookmark` | Continue Listening |
| `getCoverArt` | Artwork |
| `stream` | Playback and downloads: `format=raw`, or `format=opus` with `maxBitRate=128` |

Coda doesn't use favourite songs and artists, lyrics, genres, similar songs, shares, podcasts or library scans.

## Server differences Coda handles

- A server may ignore the requested cover size. Coda scales the image down.
- An album without a cover may return a generic placeholder. Coda shows its own artwork instead.
- A server without a transcoder answers an Opus request with the original. Coda recognises this from the content and
  plays it as the original.
- A server may list favourites in another order. Coda sorts them by the time they were marked.
- `savePlayQueue` doesn't return the new change time. Coda reads the queue back once after saving.
- Playlist songs are removed by position. Coda loads the playlist again first and does nothing if it has changed.
- Album resume is stored as a bookmark at position 0 with a short JSON comment, in the format that Coda for macOS
  uses.
