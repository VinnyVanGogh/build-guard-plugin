# Bug Log

Merged bug fixes, newest first.

## Developer client launch crash on outdated RuneLite pin (#6, #7)

- **What broke:** `./gradlew run` exited with code 255 after ~12 seconds when `build.gradle` was pinned to RuneLite `1.12.39`, which was no longer compatible with current game/client startup.
- **How it was found:** Launching the developer client during review of the Group Ironman removal branch.
- **Fix:** Bumped `runeLiteVersion` in `build.gradle` from `1.12.39` to `1.13.5` (#6), and subsequently switched development builds to resolve `latest.release` on every build with `-PruneLiteVersion=<version>` override support (#7).

## Group cache write before initial disk load completed (#4)

- **What broke:** Early party/group state changes could trigger a cache save before the asynchronous startup load of `.runelite/build-guard/group-cache.json` had finished, risking overwriting stored state on disk.
- **How it was found:** Code and test review while adding persistent drops and presence caching in Group Ironman part 3.
- **Fix:** Gated `GroupCache` writes until the initial load completed (#4; `GroupCache` was later moved out of Build Guard to the GIM Utilities plugin in #6).
