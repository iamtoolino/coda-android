# ADR-007: Accent parity with macOS

Requirement: REQ-ID-1.

## Decision

The accent is computed in the same four steps as on macOS:

1. **Decode** the 472-pixel cover at reduced size.
2. **Scale** it to 32×32 the way CoreGraphics does.
3. **Remove premultiplied alpha** exactly as the Swift code does.
4. **Select** the colour with a 1:1 port of the Swift selector.

For the decode step, with `s` the shorter and `l` the longer side in pixels:

- If `s ≤ 64`, or the image isn't a JPEG, decode at full size.
- Otherwise use the largest factor of 8, 4 and 2 for which `floor(s / factor) ≥ ceil(32 · s / l)`.

For the scaling step:

- Shrinking is an exact area average per axis, rounded half up to whole numbers after each axis.
- Horizontal goes first when both axes shrink. Shrinking goes before enlarging. Vertical goes first when both axes
  enlarge.
- Enlarging uses CoreGraphics' eight-step phase table, not ordinary bilinear interpolation.

## Why

The selector is sensitive to its 32×32 input. An ordinary bilinear scaler changed the colour of 23 out of 26
covers. The rules above were measured against CoreGraphics on more than 7,000 images and reproduce its output
exactly for the same decoded pixels.

## Verification

Reference files exported from the Swift code are in `core/src/testFixtures/resources/accent-golden`.

| Check | Tolerance |
|---|---|
| CoreGraphics pixels through the selector | ±1/255, same kind |
| Reduced image through scaling and selector | ±1/255, same kind |
| JPEG through Android's decoder to the end | ±2/255, same kind |

## Consequences

- Android and macOS rebuild JPEG colour channels differently. That explains the wider last tolerance and can't be
  configured on Android.
- Changing the pipeline needs a new algorithm version, so stored accents are computed again.
