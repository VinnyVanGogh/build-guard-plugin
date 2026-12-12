# Build Guard: Plugin Hub readiness

Checked 2026-11-29 against `main` at `97b1a3f` (RUNELITE-570). Prep only: nothing
has been submitted and nobody has been contacted. Hub freeze applies: no
features changed.

Legend: **done** = already fine, **fixed** = fixed in this PR, **BOARD** = only
the Board can do it.

## Checklist

| Item | Status | Notes |
| --- | --- | --- |
| `runelite-plugin.properties` (name, author, plugins class, `build=standard`) | done | `version=` is empty on purpose: the Hub fills it in; update notes key on the version/commit (`UpdateNotes`). |
| Manifest description and tags match what ships | fixed | Said "before a quest, lamp or activity gives XP"; quest and lamp checks are not wired. Now describes attack-style warnings and party sharing. Same change in `@PluginDescriptor` and the properties file. |
| README and SETUP match what ships | done | Both state attack styles only, no quest/lamp checks. README says "not on the Plugin Hub yet": **BOARD** to update after it is live. |
| LICENSE (BSD-2) at repo root | done | |
| Third-party attribution | fixed | `THIRD_PARTY_NOTICES.md` cited a deleted `regions.txt` and a RuneLite licence block for it; removed. Added a notice for the bundled quest/lamp JSON (OSRS Wiki, CC BY-NC-SA). |
| OSRS Wiki data provenance | **BOARD** | `quests.json` (1.38 MB) and `lamps.json` came from the sibling questpath plugin and were compiled from the Wiki. The notice is worded cautiously because provenance could not be verified from this repo. The data is unused at runtime (only tests read it). Decide: keep with the notice, or drop the JSON in a later non-freeze change. CC BY-NC-SA is non-commercial: confirm that is acceptable for a sponsor-linked plugin. |
| No reflection, process exec, JNI, serialization, class loading | done | Grep of `src/main` finds none. |
| HTTP / Gson / threading rules | done | No HTTP client, no `new Gson`, no `Thread.sleep`, no `awaitTermination`, no `log.info`. Plugin makes no third-party network calls, so no `warning=` is needed. |
| File I/O | done | No `java.io.File`, `RUNELITE_DIR` or `getResource(` in `src/main`. Resources load through `getResourceAsStream`. |
| Config group / keys | done | Group `build-guard` is specific. Retired `group*` keys are not reused. Nothing renamed since the last release. |
| Config names fit the settings panel | done | Two sections, short names. Party options all default off. Party sharing uses RuneLite's Party service, not a third-party server. |
| Menu, widget and input rules | done | No menu entry or widget changes; the plugin only prints chat lines. No input injection. |
| Size vs 200k-token limit | done | `src/main/java` is 147,247 bytes, roughly 37k tokens at 4 bytes/token. JSON resources do not count. |
| `./gradlew build` and tests | done | `BUILD SUCCESSFUL` on RuneLite client 1.13.8: 18 test classes, 153 tests, 0 failures, 0 errors, 0 skipped. Re-run after this PR's edits (see PR). |
| Java 11 | done | `options.release.set(11)`; CI builds on JDK 11. |
| Dependencies on other plugins | done | None. GIM Utilities is mentioned in docs only; nothing calls it. See blockers. |
| `icon.png` | **BOARD** | Currently a 1x1 transparent placeholder (67 bytes). The Hub needs a real icon, max 48x72 px, real PNG, optimised. Needs art. |
| Screenshots in README/SETUP | **BOARD** | `docs/images/` is empty (`.gitkeep`). Retake with placeholder names only (`GIM1`, `GIM2`): the party panel with at least two members, and the config panel. |
| Repo is public | **BOARD** | Confirm `https://github.com/VinnyVanGogh/build-guard-plugin` is public before submitting. |
| Slug not taken on the Hub | **BOARD** | Check the Hub index for `build-guard` (command in the runelite-hub-submit skill, section 5). |
| Agent scaffolding kept out of the published repo | done | `AGENTS.md` and `.claude/` are untracked and ignored (Board, 2026-12-11). `BRIEF.md` is still tracked. `quests.json` and `lamps.json` moved from `src/main/resources` to `src/test/resources`: nothing loads them at runtime, only tests do, so they no longer ship in the jar. |
| Dead stub classes | note | `QuestStartWarning`, `QuestVerdictEngine`, `LampAdvice`, `BuildRules` throw `UnsupportedOperationException` and are not called from the plugin. Harmless, left alone under the freeze. |

## In-game tests the Board must run before submitting

Run `./gradlew run` and sign in with the Jagex account button (see
https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts). Do not
automate any input.

1. Enable Build Guard. Open its settings; confirm the Display and Group (RuneLite Party) sections, and that all three party options start off.
2. Enter `Defence: 1, Prayer: none` in **Build rules**. Switch attack style to one that trains Defence: expect a red chat warning. Switch to one that trains Prayer-free skills only: expect none.
3. Try a hard cap at or above your level (for example `Strength: 10` on a higher-Strength account) and a soft rule (`Ranged: soft`): the soft rule must not warn. Try Longrange and defensive autocast if you have them.
4. Turn **Warn on attack style** off: no warnings. Turn **Enabled** off: nothing at all.
5. Fresh-install behaviour: clear `lastSeenVersion` (or use a fresh profile) and log in: one welcome/update-notes line in chat. Tick **Show what's new**: notes post once and the box unticks.
6. Party, with a second account or friend: both join the same RuneLite Party, turn on **Share build with party**. The **Build Guard: party** sidebar button appears; each member's rules and levels show. Turn on **Tell party when at risk** and trigger a warning: the other client shows the at-risk line. Turn on **Share gear list**: worn and carried item names appear, no bank items. Turn each option off: the panel stops updating and the sidebar button goes away when sharing is off.
7. Log out and in; world hop: no errors, no duplicate warnings, nothing in the log at WARN or above from `com.vinnyvangogh.buildguard`.
8. Disable then re-enable the plugin: the sidebar button and panel are removed and restored cleanly.

## Manifest for plugin-hub

File `plugins/build-guard` in the `runelite/plugin-hub` fork, no extension:

```
repository=https://github.com/VinnyVanGogh/build-guard-plugin.git
commit=<full 40-char sha of main after this PR is merged>
```

The commit is the merge commit of this PR on `main` (or later, if the icon and
screenshots land first). Take it from `git rev-parse origin/main` after
merging. The packager replaces `build.gradle` and `settings.gradle`, so the
local `latest.release` and macOS `--add-exports` settings do not matter. No
`warning=` line is needed: there are no non-RuneLite hosts.

## Blockers

1. **Icon** is a placeholder (BOARD).
2. **Screenshots** not taken (BOARD).
3. **Wiki data licensing** decision (BOARD, see above).
4. **Companion plugin:** Build Guard does not depend on GIM Utilities; it only points Group Ironman users to it. Group Ironman features were removed from Build Guard and a one-time chat note tells users they moved. If GIM Utilities is not on the Hub, that note points to something users cannot install. Ship GIM Utilities first or together, or reword `GimMoved` text later. Not checked from here (no network).
5. Not-yet-run: in-game test list above.
