# ADR-002: Modules and build

## Decision

| Module | Contents |
|---|---|
| `:app` | Everything that needs the Android SDK: UI, playback service, storage and network adapters |
| `:core` | Plain Kotlin on the JVM: Subsonic client, queue and playback logic, accent pipeline, storage and connection rules. Its test fixtures hold the synthetic library and the fake server. |
| `:store` | The Room database (Kotlin Multiplatform, JVM and Android) |

- Objects are created and connected by hand in `CodaApp`. There is no dependency injection framework.
- Annotation processing (KSP) is used only in `:store`, for Room.
- Versions are pinned in `gradle/libs.versions.toml`. The app is built for `arm64-v8a` only.

## Why

Product rules in `:core` can't reach Android APIs, so they run in fast JVM tests and can be compared with the
macOS reference. Android facts such as the network state enter through interfaces. Keeping Room in its own module
confines the annotation processor, and database tests run on the JVM too.

Feature modules and a layered module split would add build time and structure without a second user of either.

## Consequences

A change in `:app` recompiles more than a finer split would. At this size that stays cheap.
