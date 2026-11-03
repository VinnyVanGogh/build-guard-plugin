# Bug Log

Newest first. Each entry records what broke, how it was found, and the commit or PR that fixed or locked it against regression.

## No merged bug-fix PRs yet (up to `a805a68`)

No post-merge defect fixes have been merged on `main` yet (`3d63c52` scaffolded the repository; `a805a68` ported the initial rule, quest-verdict, and lamp-advisor engine).

### Upstream failure modes locked by tests during the initial engine port (`a805a68`)

The initial engine port (`a805a68`) carried across fixes and regression tests for three defects encountered in the upstream engine:

- **Trusting the serialized `blocking` field alone made `NO_XP` and `HARD_CAP` rules non-blocking (`a805a68`):**
  - **What broke:** Decoded rules without a `"blocking": true` JSON property defaulted to `false`. When `BuildRule.blocking()` returned only the field, 99 of 218 quest verdicts in `planner-vectors.json` disagreed with the planner (58 `BUILD_BLOCKED` and 41 `UNREACHABLE` quests were misclassified, with 13 returning `ELIGIBLE` for quests that ruin a pure).
  - **How it was found:** Reproduced in Phase 0.5 mutation testing (`BRIEF.md`) by replacing `BuildRule.blocking()` with `return blocking;` and running `PlannerVectorsTest`.
  - **Fix:** `BuildRule.blocking()` ORs the field with `NO_XP.equals(type()) || HARD_CAP.equals(type())`, covered by `BuildRuleTest` and `PlannerVectorsTest` (`a805a68`).
- **Boostable quest requirements ignored boost magnitude (`a805a68`):**
  - **What broke:** Checking only the `boostable` flag on a skill requirement treated any shortfall—even 50 levels—as `BOOSTABLE` without checking whether an in-game boost at the player's current level can cover the gap.
  - **How it was found:** Surfaced during upstream classifier verification and documented in `QuestClassifier.skillGaps`.
  - **Fix:** `QuestClassifier` checks both `requirement.boostable()` and `boosts.covers(skill, have, gap)` against the 300-entry boost table in `quests.json`, covered by `BoostsTest` and `PlannerVectorsTest` (`a805a68`).
- **Per-term integer division in the OSRS XP curve (`a805a68`):**
  - **What broke:** Dividing inside the loop at each level step rather than flooring the completed sum `floor(sum / 4)` agrees at low levels but drifts from the game's XP table at higher levels.
  - **How it was found:** Caught by anchor assertions in `XpTableTest` (e.g. level 2 = 83 XP, level 99 = 13,034,431 XP, level 126 = 188,884,740 XP).
  - **Fix:** `XpTable` accumulates the integer sum before dividing by 4, locked by `XpTableTest` (`a805a68`).
