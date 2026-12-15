# Architecture decisions

Each record states a decision as it stands, with the reason and what it costs. When a decision changes, its
record is rewritten. An id is never reused.

| ADR | Decision |
|---|---|
| [001](001-audio-engine.md) | Media3 ExoPlayer with exact end trimming and an own MP3 decoder |
| [002](002-modules-and-build.md) | Three modules, manual wiring |
| [003](003-playback-architecture.md) | Queue logic in pure Kotlin above a narrow engine interface |
| [004](004-track-cache.md) | One cache of complete files, independent of the engine |
| [005](005-persistence.md) | One Room database per account, DataStore for settings, Keystore for credentials |
| [006](006-artwork.md) | Credential-free artwork keys, one durable store, a private content provider |
| [007](007-accent-parity.md) | Accent pipeline that reproduces CoreGraphics sampling |
| [008](008-connection-recovery.md) | Explicit waiting state and one shared connection state |
| [009](009-test-infrastructure.md) | Synthetic library and a fake Subsonic server |
| [010](010-cover-loader.md) | A small own cover loader instead of an image library |
| [011](011-player-layer.md) | The player is a layer over the library, not a screen |
| [012](012-waveform.md) | Waveforms decoded from complete cached files |
| [013](013-player-transition.md) | Measured transitions into Now Playing |
