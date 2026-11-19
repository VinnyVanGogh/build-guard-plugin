# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added

- Opt-in build sharing over RuneLite Party (per-member build rules, current levels in ruled skills, at-risk attack-style line, and shared gear list), local chat warnings when the selected attack style trains a capped skill, and the Windows launcher (`tools/windows/Run-BuildGuard.cmd`) with SHA-256 checksum tests (#2).
- Group Ironman party tracking for member banks, group storage activity log, member stats with boost/drain tracking, "Who has it?" search, low-stock storage minimums, and `.runelite/build-guard/group-cache.json` persistence (#3; moved to GIM Utilities in #6).
- Group Ironman party tracking for member inventory and equipment, rune pouch / Dizana's quiver / seed vault snapshots, notable drops and collection log notifications, online presence with world and region names, and world map markers (#4; moved to GIM Utilities in #6).
- `::find <item>` local chat command and panel storage history showing current item holders and recent group storage changes (#5; moved to GIM Utilities in #6).

- "What's new" update notes: the first login after an update posts what changed to the chat console (local only, once per version; setting "Show update notes in chat", default on), a one-line welcome on a fresh install, a "Show what's new" switch in the settings, and dev builds show the notes again whenever the build's git commit changes. Plugin version is now `0.1.0` in `runelite-plugin.properties` (RUNELITE-449).

### Changed

- Development builds now resolve the newest RuneLite release (`latest.release`) on every build (`cacheDynamicVersionsFor 0, 'seconds'`), print the resolved client version before `test` and `run`, and support pinning with `-PruneLiteVersion=<version>` (#7).

### Fixed

- Developer client launch crash (`./gradlew run` exiting with code 255 after ~12s on RuneLite 1.12.39) by updating the RuneLite client version to 1.13.5 (#6).

### Removed

- Group Ironman features (group banks, storage log and minimums, group stats, online presence and world map markers, items and containers, drops and collection log, "Who has it?", `::find`, and `.runelite/build-guard/group-cache.json`) moved to the GIM Utilities plugin; retired `group*` config keys are no longer declared, stored profile values are left untouched, and players who had any enabled receive a one-time in-game chat notice (#6).
