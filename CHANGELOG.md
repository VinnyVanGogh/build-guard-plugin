# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Ported pure build-rule engine (`BuildRule`, `BuildRuleCodec`), experience curve (`XpTable`, `SkillXp`), and combat level math (`CombatMath`, `CombatStats`) with unit tests (`a805a68`).
- Ported quest prerequisite and build-restriction classifier (`QuestClassifier`, `QuestGraph`, `QuestStatus`, `PlayerState`, `Boosts`) bundled with `quests.json` (graph v12, 218 quests, 300 boosts) and verified against 218 golden quest verdicts in `PlannerVectorsTest` (`a805a68`).
- Ported experience lamp advisor (`LampAdvisor`, `LampCatalogue`, `Lamp`, `LampVerdict`) bundled with `lamps.json` and verified against 9 golden lamp vectors in `LampVectorsTest` (`a805a68`).
- Added UI-facing facade stubs (`BuildRules`, `QuestVerdictEngine`, `QuestStartWarning`, `LampAdvice`) and `SkeletonStubsTest` so unwired surfaces throw `UnsupportedOperationException` rather than returning false answers (`a805a68`).
- Added product specification (`docs/SPEC.md`), source porting map (`docs/SOURCE-MAP.md`), and architectural planning notes (`.claude/PLANNING.md`) (`a805a68`).
- Scaffolded RuneLite plugin project targeting Java 11 and `runelite-client` `1.12.39`, with `BuildGuardPlugin`, `BuildGuardConfig` (`build-guard` config group), GitHub Actions CI workflow, and Plugin Hub preflight and watcher scripts (`3d63c52`).
