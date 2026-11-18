# Contributing to Build Guard

## Prerequisites

- **JDK 11–21** (the build compiles with `--release 11`).
- **PowerShell 7 (`pwsh`)** (optional, to run the Windows launcher checksum tests on any OS).

## Build, test, and run

```sh
./gradlew build     # compiles and runs the JUnit test suite
./gradlew test      # runs unit tests only
./gradlew run       # launches the RuneLite developer client with Build Guard loaded
```

### RuneLite client version

Development builds float on `latest.release` and re-check `repo.runelite.net` on every build (`cacheDynamicVersionsFor 0, 'seconds'`). Both `test` and `run` run `printRuneLiteVersion` first so build logs show the exact RuneLite client version resolved.

To bisect or test against a specific RuneLite release, pin it on the command line:

```sh
./gradlew build -PruneLiteVersion=1.13.5
```

This only affects local and CI development builds; the Plugin Hub uses `build=standard` in `runelite-plugin.properties` and replaces `build.gradle` when packaging releases.

### Running two clients for party testing

RuneLite derives `.runelite` from `user.home`. To test RuneLite Party build sharing across two logged-in accounts on one machine, pass `-PaltHome` for the second client:

```sh
./gradlew run -PaltHome=/path/to/alt-home
```

### Windows launcher tests

If you change `tools/windows/Run-BuildGuard.cmd` or `tools/windows/Checksum.ps1`, run the PowerShell checksum test suite:

```sh
pwsh -NoProfile -File tools/windows/tests/Checksum.Tests.ps1
```

`Checksum.Tests.ps1` verifies that the embedded `Get-FileSha256Hex` / `Assert-FileSha256` block inside `Run-BuildGuard.cmd` stays identical to `tools/windows/Checksum.ps1`.

## Guidelines and constraints

- **Java 11 & Plugin Hub compliance:** Keep all code Java 11 compatible. Do not use reflection, JNI/JNA, Java serialization, or external process execution.
- **No duplicate transitive dependencies:** Do not add `gson`, `guice`, `okhttp`, or other libraries already provided by `runelite-client` to `build.gradle`. Inject them with `@Inject`.
- **Client thread safety:** Never perform disk I/O, network I/O, or blocking waits (`Thread.sleep()`) on the client thread. Clean up listeners, overlays, and scheduled tasks in `shutDown()`.
- **Warn-only design:** Build Guard only warns and informs. Never block or consume user clicks, modify menus, or open direct network connections (party features use RuneLite's built-in `PartyService` and must remain opt-in and disabled by default).
- **Config compatibility:** Do not rename `@ConfigGroup("buildguard")` or published `@ConfigItem` keys without a migration.
