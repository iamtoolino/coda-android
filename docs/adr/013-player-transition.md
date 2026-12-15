# ADR-013: Transition into Now Playing

Rules: BP-U-10, BP-U-11.

## Decision

- Now Playing has one layout. Opening it moves the cover from a **measured start position** to its place with
  graphics transforms. Layout sizes aren't animated.
- The start position is the mini player, or the cover on the playing album's page when that page is at the top.
- Both end positions are fixed when a transition starts from rest and kept until it ends, so reversing it or
  changing the song midway never causes a jump.
- If the album page goes away during the transition, the player closes into the mini player.
- The navigation bar slides out of the way while the player opens.

## Why

Compose's shared elements would need visibility scopes around the existing dock and player. Measured transforms fit the
layer design ([ADR-011](011-player-layer.md)) without changing either layout, and a drag can drive them directly.

## Consequences

Pages that take part must publish the position of their cover and play button.
