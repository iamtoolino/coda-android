# ADR-001: Audio engine

Requirement: REQ-ID-2.

## Decision

Coda plays audio with Media3 ExoPlayer and three additions:

1. **Exact end trimming.** Media3 plays the encoder padding at the end of Ogg Opus, Ogg Vorbis and M4A files
   with an edit list. Coda reads the exact decoded length and cuts each queue item there.
2. **An own FFmpeg decoder for MP3 only.** Android's MP3 decoder shifts every track by 529 frames. Coda builds
   the Media3 FFmpeg extension itself, with only the LGPL MP3 decoders. See
   [`tools/ffmpeg-ext`](../../tools/ffmpeg-ext/README.md).
3. **Gain per queue item.** An audio processor switches the ReplayGain value on the first frame of the next song.

## Why

Tracks cut from one continuous signal were played through each engine and compared sample by sample. Frames
inserted at the two transitions of a three-track queue:

| Engine | FLAC | MP3 | M4A, edit list | M4A, iTunSMPB | Vorbis | Opus |
|---|---|---|---|---|---|---|
| ExoPlayer, unchanged | exact | shifted by 529 | +283 / +877 | exact | +27 / +109 | +487 / +935 |
| **ExoPlayer with the additions** | exact | exact | exact | exact | exact | exact |
| libmpv, prebuilt | exact | exact only with a known length | +283 / +877 | +219 / +813 | exact | exact |

The result holds for local files, HTTP with and without a known length, and cached to streamed transitions.

ExoPlayer also fits the media session, Android Auto and audio focus directly. libmpv would need an own native
build, a bridge to the media session and about 25 MB more native code.

## Consequences

- The additions depend on Media3 internals. A Media3 update needs the gapless measurement again.
- The FFmpeg extension is rebuilt for each Media3 version. Prebuilt community versions are GPL and can't be used.
