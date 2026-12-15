# ADR-010: Own cover loader

## Decision

Covers are loaded by a small loader on OkHttp and `BitmapFactory` instead of an image library. `CoverArt` (id and
size), `CoverArtKeyer` and `CoverArtFetcher` are its whole interface. Decoded bitmaps use at most 32 MB of memory,
and cancelling a load cancels its request.

## Why

Coda loads images from one server in a few fixed sizes, and the accent needs the same bytes as the screen. The
durable store, the revalidation by cover id and the offline fallback ([ADR-006](006-artwork.md)) would have to be
built around an image library anyway.

## Consequences

Coda maintains memory limits, scaling and cancellation itself. Composables accept only a `CoverArt`, never an
image address.
