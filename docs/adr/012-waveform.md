# ADR-012: Waveform seek bar

Rules: BP-S-26, BP-C-34.

## Decision

- A waveform is computed from a **complete cached file** with Android's own decoder, on one low-priority thread that is
  separate from playback.
- It has 200 bars of average energy, normalised to the loudest. Channels are combined by energy, so opposite
  channels don't cancel out.
- Waveforms are stored in the account's database and outlive the audio file.
- Until the waveform is ready, the seek bar shows a placeholder of the same size.
- The waveform is display only. Position and seeking never depend on it.

## Why

Analysing a stream would need a second download. The server doesn't supply waveforms. Decoding only while the screen is
on keeps the battery cost out of background playback.

## Consequences

A song has no waveform the first time it is heard until its download is complete.
