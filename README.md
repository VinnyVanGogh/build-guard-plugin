# Build Guard

Warns in chat when your selected attack style trains a skill your build rules cap, with optional build sharing over RuneLite Party for groups with pures, zerkers or skillers.

## Features

- **Per-skill build rules** (*Build rules*): declare `no xp` (`Prayer: none`), hard level caps (`Defence: 1`), soft caps (`Ranged: soft`) or goals (`Strength: goal 99`).
- **Attack-style warning** (*Warn on attack style*): prints a red line in game chat when you switch to an attack style (including Longrange and defensive autocast) that trains a `no xp` skill or a hard-capped skill at or above its cap.
- **Party build sharing** (*Share build with party*, *Tell party when at risk*, *Share gear list* — all off by default): adds the **Build Guard: party** side panel over RuneLite's built-in Party service:
  - **Builds:** each sharing member's rules and real levels in those skills;
  - **At risk:** a line when a member's selected attack style threatens one of their caps;
  - **Who has what:** worn and inventory item names shared by members (never bank items).
- **Update notes in chat** (*Show update notes in chat*, *Show what's new*): posts a short local summary once after an update, with a toggle to print it again on demand.

## Limits and privacy

Build Guard only warns. It never blocks clicks, hides buttons or changes styles for you, and today it checks **selected attack styles only** (not quest rewards, XP lamps or item equip requirements). It makes no third-party network connections; party messages travel only through RuneLite's Party service when you turn sharing on.

Group Ironman banks, storage logs, group stats and `::find` live in the separate **GIM Utilities** plugin.

## Quick start

Build Guard is **not on the RuneLite Plugin Hub yet**, so for now you run it from source:

1. Install a JDK 11–21, clone this repository and run `./gradlew run` in it. That starts a RuneLite developer client with Build Guard loaded (Jagex Accounts need the **Jagex account** sign-in button; see [SETUP.md](SETUP.md#building-and-tests)). On Windows without a JDK, double-click `tools\windows\Run-BuildGuard.cmd` instead.
2. In that client, open **Configure Build Guard** and enter your rules in **Build rules** (for example `Defence: 1, Prayer: none`).
3. To share builds with your group, join the same party in RuneLite's **Party** panel and turn on **Share build with party**.

Full settings reference, party details, limitations and source builds: **[SETUP.md](SETUP.md)**.

## Support

If Build Guard is useful to you, you can sponsor the author through the
**Sponsor** button on the GitHub repo. Entirely optional.

## License

BSD-2-Clause. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
