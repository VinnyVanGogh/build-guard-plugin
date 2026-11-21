# Build Guard

Warns before a quest, lamp or activity gives XP that breaks a capped account's build

> **Status: early test build (0.1.0).** Not on the Plugin Hub yet. Today it
> covers attack-style warnings and party build sharing. Quest verdicts, the
> quest-start warning and lamp advice are planned, not wired up.

## Features

- **Your build rules, per skill:** no XP, a hard cap, a soft cap or a goal.
- **Attack-style warning:** a red chat line when your selected style trains a
  skill you capped (Controlled or Defensive on a 1 Defence pure, for example).
- **Build sharing over RuneLite Party**, opt-in and off by default, for a
  group with pures:
  - every member's caps and current levels in one side panel;
  - an "at risk" line when a member's style is about to give them capped XP;
  - a "who has what" list of the items members choose to share.
- **"What's new" notes in chat:** the first login after an update says what
  changed, once per version, local to you. Turn it off with *Show update notes
  in chat*, or re-read it any time with *Show what's new*.

The Group Ironman features (group banks, the storage log, group stats, "Who
has it?" and `::find`, drops, the world map) moved to the separate **GIM
Utilities** plugin. If you had any of them on, Build Guard says so once in
chat; your old settings are left alone and no longer read.

Build Guard only warns. It never blocks a click or acts for you, and it makes
no network connections of its own; party data goes through RuneLite's Party
service.

## Quick start

On Windows, double-click `tools/windows/Run-BuildGuard.cmd` (or the copy on
the release page). It fetches Java if needed and starts RuneLite with Build
Guard loaded. Elsewhere, run `./gradlew run`. Log in with RuneLite's Jagex
account panel, type your rules into Build Guard's settings (e.g.
`Defence: 1, Prayer: none`), and to share builds join the same
RuneLite Party as your friends and turn on *Share build with party*.

**Full steps, settings and what to test: [SETUP.md](SETUP.md).**

## Support

If Build Guard is useful to you, you can sponsor the author through the
**Sponsor** button on the GitHub repo. Entirely optional.

## License

BSD-2-Clause. See [LICENSE](LICENSE) and
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
