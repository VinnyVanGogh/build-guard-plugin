# Contributing to Build Guard

Build Guard is a RuneLite plugin that warns before a quest, lamp, or activity awards experience that breaks a deliberately capped account build.

## Prerequisites

- **JDK 11** (the RuneLite Plugin Hub builds against Java 11; `build.gradle` enforces `options.release.set(11)`).
- A Jagex account configured for the developer client if testing in-game: see [Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts).

## Commands

```sh
./gradlew build                 # compile and run the JUnit test suite
./gradlew test                  # run unit and vector tests only
./gradlew run                   # launch RuneLite in developer mode with Build Guard side-loaded
./gradlew run -PaltHome=/path   # launch with an isolated user.home (.runelite directory)
scripts/preflight.sh --build    # run mechanical Plugin Hub compliance checks and build
```

## Architecture & Rules

Read [`AGENTS.md`](AGENTS.md), [`BRIEF.md`](BRIEF.md), [`docs/SPEC.md`](docs/SPEC.md), and [`docs/SOURCE-MAP.md`](docs/SOURCE-MAP.md) before making changes:

1. **Build restrictions are about XP, not levels.** Never resolve a conflict by loosening a build rule. Unimplemented UI-facing facades must throw `UnsupportedOperationException` (verified by `SkeletonStubsTest`) rather than returning a default or empty verdict that could be mistaken for a safe answer.
2. **Golden vectors are authoritative.** `PlannerVectorsTest` (218 quest verdicts from `planner-vectors.json`) and `LampVectorsTest` (9 lamp cases from `lamp-vectors.json`) lock parity with the upstream Go planner. Do not edit expected values in the vector files by hand; a failing vector indicates a bug in the Java port.
3. **Zero network calls.** Quest and lamp catalogues (`quests.json`, `lamps.json`) are bundled at build time. Do not add HTTP clients or remote sync plumbing.
4. **Plugin Hub constraints (`AGENTS.md`):**
   - No reflection (`java.lang.reflect`, `Class.forName`, `getDeclared*`), JNI/JNA, Unsafe, or Java serialization.
   - Inject `Gson` via `@Inject Gson` (or `.newBuilder()`); never construct `new Gson()` or declare transitive dependencies (`gson`, `guice`, `okhttp`) directly in `build.gradle`.
   - Use `net.runelite.api.gameval` constants (`InterfaceID`, `ItemID`, `ObjectID`) instead of magic numbers.
   - `Quest#getState` reads varbits and must run on the `ClientThread`.
   - Keep `startUp()` and `shutDown()` symmetric and non-blocking (never call `Thread.sleep` or `awaitTermination`).
   - Do not rename `@ConfigGroup("build-guard")` or published `@ConfigItem` keys without a migration.
5. **Screenshots and captures (`docs/README.md`):** Redact all player names in chat, minimap, overhead text, and panels before committing any image under `docs/images/`. Keep raw client captures inside gitignored `docs/measurements/`.
