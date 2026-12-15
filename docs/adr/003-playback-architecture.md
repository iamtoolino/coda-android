# ADR-003: Playback architecture

## Decision

```
UI, notification, headset, Android Auto
        │  Media3 controller commands
   CodaPlayer (:app, SimpleBasePlayer, in the MediaLibraryService)
        │
   PlaybackController (:core: queue, occurrences, recovery)
        │  current and next item only
   AudioEngine (:core interface) ── ExoAudioEngine (:app)
```

- **`PlaybackController`** owns the queue. Every entry is an occurrence with its own UUID, and ReplayGain and album
  context are fixed when the occurrence starts (BP-P-3, BP-P-13).
- **`AudioEngine`** sees only the current and the next item. Queue edits replace the next item and never
  reload the current one.
- **`CodaPlayer`** shows the whole queue to the media session. It is the only player other apps and the UI see.
- **Audio focus, headphone unplugging and locks** are handled once, in `AudioSessionGuard`. Focus must be granted
  before the engine starts.
- **Playback events** go through one dispatcher, which hands every event in order to scrobbling and album resume.
- Addresses with credentials are built when a stream is opened. They never enter a `MediaItem` or a log.

## Why

Format choice, cached or streamed source, waiting at a song boundary and fixed gain are all decided per
occurrence. Putting the whole queue into ExoPlayer would spread those decisions over engine callbacks. With the
narrow interface, the queue logic is tested on the JVM with a fake engine.

## Consequences

- `CodaPlayer` is adapter code that a plain ExoPlayer session wouldn't need.
- Media3 addresses queue items by index, and Coda by UUID. The adapter translates between the two.
