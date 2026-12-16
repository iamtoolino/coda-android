# Behaviour rules: interface

## Colour

| ID | Rule |
|---|---|
| BP-U-1 | One cover has one accent, and every screen uses it. It is always taken from the 472-pixel copy. |
| BP-U-2 | A cover without a usable colour gives a neutral accent. A missing cover gives Coda's own colour and artwork, never the server's placeholder. |
| BP-U-3 | A page waits up to 150 ms for its colour before it appears. A colour that arrives later fades in. |

## Motion and layout

| ID | Rule |
|---|---|
| BP-U-10 | The library keeps its screen and scroll position under Now Playing. |
| BP-U-11 | Now Playing grows out of the playing cover in the mini player or rail. Opened from the playing album's page, it grows out of that page's cover. |
| BP-U-12 | Loading, errors and waiting states never move the rest of the page. |
| BP-U-13 | Motion follows the system animation setting. With animations off, states change directly. |
| BP-U-14 | Colours and sizes come from `design/tokens.json`. |
| BP-U-15 | Standard Material 3 and platform components come first. A custom control needs a reason, stated where it is built. |
| BP-U-16 | Album, playlist and queue lengths are rounded to the nearest minute and written "1h 18m". |

## Accessibility

| ID | Rule |
|---|---|
| BP-U-20 | Touch targets are at least 48 dp. |
| BP-U-21 | With TalkBack, each row is one stop, pages announce their title, and queue and mini player actions are in the actions menu. |
| BP-U-22 | Screens stay usable at 200% font size. |

## Offline presentation

| ID | Rule |
|---|---|
| BP-U-30 | Offline, lists show what is on the phone, and Play takes only those songs. |
| BP-U-31 | Only complete albums hides albums with missing songs from offline lists, in the app and in Android Auto. An album whose song total is unknown counts as incomplete. |
| BP-U-33 | Offline, a playlist Coda has opened before shows as soon as one of its songs is on the phone. With Only complete albums on, it needs at least half of its songs and at least 3. Prefer offline playlists always show. |
| BP-U-34 | If a refresh fails while a list is on screen, the list stays and Coda tries again later without a message. |
| BP-U-32 | Cached content stays visible while it refreshes. |

## Home

| ID | Rule |
|---|---|
| BP-U-60 | A shelf's heading opens the full list in the same order. An empty shelf isn't shown. |
| BP-U-61 | Shelves move by whole pages, at most four, and fill the width in every layout, as the card for another device's queue does. No cover is cut off. Favourites and Playlists may end on a partly filled page; a later page keeps the shelf's height. Recently Played and Recently Added leave an incomplete last page or second row to the full list, and have a gap only when there are too few albums to fill them. |
| BP-U-62 | The playing album isn't shown in Home's Recently Played. Other shelves keep it and mark it. |
| BP-U-63 | An album that can be resumed shows its progress on its cover in Recently Played, on Home and in Albums. |

## Album page

| ID | Rule |
|---|---|
| BP-U-64 | On the page of an album that can be resumed, Play becomes Continue with a ring that shows the progress, and the song it continues with is marked "Continue here". The album menu offers Play from start. While the album plays, the button is Pause. |

## Albums

| ID | Rule |
|---|---|
| BP-U-65 | The Albums list has headings that follow the sort: letters for Title, periods for Recently Added and Recently Played, years for Recent Releases, stars for Top Rated. Favourites has none. |

## Now Playing

| ID | Rule |
|---|---|
| BP-U-70 | Nothing moves when the song changes. Long titles and names are cut off. |
| BP-U-71 | The album's stars and heart show only while the song is part of an album group in the queue. Their space stays. |
| BP-U-72 | The format line names the file that plays: lossless with bit depth and sample rate ("FLAC 24/96"), lossy with its bitrate ("MP3 320"). It shows a cloud while the song is streamed. Waiting and error messages use the same line. |

## Landscape

| ID | Rule |
|---|---|
| BP-U-80 | The window's size chooses the layout, not the device. A window at least 600 dp wide and less than 480 dp tall uses the phone landscape layout. |
| BP-U-81 | Every layout has the same pages, controls and menus, arranged differently. |
| BP-U-82 | In phone landscape a rail at the start edge replaces the bottom dock and holds the tabs and the playing cover. If the window is too short for it, the dock stays. |
| BP-U-83 | Rotating, folding and resizing keep playback, page, scroll position, open sheets and typed text. |
| BP-U-84 | In Now Playing, Up next and the cover give way before any playback control does. Where little would be left of the cover above the controls, they stand beside it. |

## Large screens

| ID | Rule |
|---|---|
| BP-U-90 | A window at least 600 dp wide and 480 dp tall uses a large-screen layout: landscape if it is wider than tall or nearly square, otherwise portrait. |
| BP-U-91 | Pages that are one list, and settings, are at most 720 dp wide. Shelves and grids gain columns instead of larger gaps. The sign-in page is a narrow column in the middle with its logo and name centred. |
| BP-U-92 | In the large landscape layout Now Playing shows the songs of the playing group beside the cover. Editing the queue stays in the queue sheet. |

## Favourites

| ID | Rule |
|---|---|
| BP-U-50 | A favourite is an album with a heart on the server (a "star" in the Subsonic API). Coda shows it as a heart. Favourites and ratings don't affect each other. |
| BP-U-51 | Favourites are listed by the time they were marked, newest first. |
| BP-U-52 | A heart follows the album's stars in Now Playing, on the album page and in the album menu, which is the same wherever it opens. It changes at once and goes back with a message if the server refuses. |
| BP-U-53 | Offline, favourites on the phone are listed. The heart is dimmed and says that it needs the server. |

## Android Auto

| ID | Rule |
|---|---|
| BP-U-40 | Artwork reaches the car as a content address without a server address or credentials. |
| BP-U-41 | The car display controls its own colours. Coda's accent isn't used there. |
| BP-U-42 | While the server is unreachable, the car's lists and voice requests use the music on the phone at once, without asking the server. While the car is in use, they return to the server within about a minute of it answering again; after a longer pause the first request asks the server itself. A failed voice request is reported. |
| BP-U-43 | The car's Home also has Continue Listening, after Recently Played; a tap resumes the album. It is left out while the car's lists come from the phone. |

## Notification

| ID | Rule |
|---|---|
| BP-U-100 | The media notification shows Coda's own icon in the status bar. |
