# ADR-011: The player is a layer

## Decision

- Now Playing is a layer above the library, not a screen in its navigation. The library stays composed underneath and
  is hidden from accessibility while the player is open.
- The queue is a Material 3 modal bottom sheet.
- The expansion progress is read only while drawing, so opening the player doesn't recompose the library.
- Swiping the mini player sideways skips. Left is next, and right follows BP-P-1. The rail in phone landscape has no swipe.
- Queue edits from the UI go through the media controller to `PlaybackController`. The UI holds no queue rules.
- Repeat is set in Now Playing and by media controllers. Shuffle is a one-time action in Now Playing (BP-P-4), not a
  mode that media controllers can set.

## Why

The player can be opened from everywhere and must return to exactly the same place. As a layer it needs no state to be
saved and restored.

## Consequences

Back has to be handled in order: queue sheet, player, library.
