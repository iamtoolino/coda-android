# Development

## Build

You need JDK 17 and the Android SDK with platform 36 and build-tools 37.0.0. Set `ANDROID_HOME`, or put `sdk.dir=...`
in `local.properties`.

```sh
./gradlew :app:assembleDebug      # debug build
./gradlew :app:assembleRelease    # release build
```

Without a signing key, the release APK is `app/build/outputs/apk/release/app-release-unsigned.apk`. Sign it with
`apksigner`, or let Gradle do it: create `~/.coda-release.properties` with `storeFile`, `storePassword`, `keyAlias` and
`keyPassword`. Keep keys and this file outside the repository.

To have debug builds sign in to a test server automatically, create `~/.coda-dev.properties` with
`coda.qa.serverUrl`, `coda.qa.username` and `coda.qa.password`. These values are compiled into the debug APK, so don't
share that APK. Release builds never contain them.

## Test

```sh
./gradlew :core:test :app:testDebugUnitTest :store:jvmTest
```

The tests run on the JVM and need no phone or server. They use the synthetic library and the fake server from
[ADR-009](adr/009-test-infrastructure.md).

## Where things are

| Path | Contents |
|---|---|
| `app/` | Android app: UI, playback service, storage and network adapters |
| `core/` | Subsonic client, queue, playback, accent, storage and connection logic |
| `store/` | Room database and its exported schemas |
| `design/tokens.json` | Colours and sizes used by the UI |
| `tools/ffmpeg-ext/` | Build of the MP3 decoder |
| `site/` | Homepage: static files without a build step |

The module boundaries are explained in [ADR-002](adr/002-modules-and-build.md), and the playback structure in
[ADR-003](adr/003-playback-architecture.md).

## MP3 decoder

`app/libs/media3-ffmpeg-mp3-1.11.1.aar` is committed, so a normal build doesn't need the Android NDK. To rebuild it or use
your own FFmpeg libraries, see [`tools/ffmpeg-ext/README.md`](../tools/ffmpeg-ext/README.md).

## Changing the database

Add a version, a migration and a migration test, and commit the exported schema. Never edit a released version.

## Documentation rules

- Documents describe the current state. They contain no dates, change notes or plans. Git keeps the history.
- Each fact has one owner, listed in [docs/README.md](README.md). Other places link to it.
- A change in behaviour updates its document in the same commit.
- Requirements have REQ ids, behaviour rules BP ids and decisions ADR numbers. New code comments and test names cite
  them. An id is never reused.
- Nothing private goes into the repository: no server names or addresses, credentials, personal paths or data from a
  real music library.
