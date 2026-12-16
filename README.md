# Coda for Android

Coda is a native Android player for your own music server. It connects to
[Navidrome](https://www.navidrome.org) and other OpenSubsonic servers and puts album artwork, albums and
the play queue first. Each cover sets the colours of the screen around it. Built with Kotlin, Jetpack
Compose and Media3.

Homepage: [coda-android.vercel.app](https://coda-android.vercel.app)

<p align="center">
  <img src="site/assets/shots/np-magenta.webp" width="24%" alt="Now Playing with a neon magenta cover">
  <img src="site/assets/shots/album-green.webp" width="24%" alt="An album page tinted dark green by its cover">
  <img src="site/assets/shots/queue.webp" width="24%" alt="The queue, grouped by album">
  <img src="site/assets/shots/storage.webp" width="24%" alt="Music storage settings">
</p>

- **Album first.** Discographies in release order, multi-disc albums and compilations, ratings and search.
- **A queue you can see and edit.** Reorder, remove, play next, and continue on another device through
  the server's play queue.
- **Plays your files as they are.** Original-format streaming with gapless playback, ReplayGain and
  scrobbling.
- **Offline library.** Coda keeps what you play on the phone, uses only the free space you allow, and
  gives the space back when the phone needs it.
- **Background playback.** Notification, lock screen, headset controls and Android Auto.
- **No tracking.** No analytics or ads. Coda talks only to your server.

## Install

Coda runs on arm64 phones, foldables and tablets with Android 16 or newer. Download the APK from the
[latest release](../../releases/latest) and follow the [install guide](docs/install.md). Coda isn't in an app store.

## Documentation

- [Requirements](docs/requirements.md) and [behaviour rules](docs/README.md)
- [Architecture decisions](docs/adr/README.md)
- [Building and developing](docs/development.md)
- [Release notes](docs/release-notes/1.1.0.md)

## License

Copyright 2026 The Coda authors. Licensed under the [Apache License, Version 2.0](LICENSE).

Third-party notices are in `app/src/main/assets/licenses` and `app/src/main/assets/notices`. In the
app they're under Settings → About → Licences.

MP3 decoding uses a self-built Media3 FFmpeg extension (`app/libs/media3-ffmpeg-mp3-1.11.1.aar`). It contains
FFmpeg 6.0 with only the MP3 decoders, licensed under the GNU LGPL 2.1 or later. To rebuild it or
swap in your own FFmpeg libraries, see [`tools/ffmpeg-ext/README.md`](tools/ffmpeg-ext/README.md).

Coda is an independent project and isn't affiliated with or endorsed by Navidrome.
