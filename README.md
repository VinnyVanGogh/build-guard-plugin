# Build Guard

Warns with an on-screen banner, compact overlay and chat line when your selected attack style pushes a capped skill close to or past its XP safe limit, with optional style hiding, quest-lockout warnings and RuneLite Party build sharing.

## Features

- **Per-skill build rules** (*Build rules*, *XP buffer*): declare `no xp` (`Prayer: none`), hard level caps (`Defence: 1`, `Attack: 65`, or per-rule XP buffer overrides like `Attack: 65 buffer 1500`), soft caps (`Ranged: soft`) or goals (`Strength: goal 99`).
  - **XP buffer safe limit:** hard caps keep at least `XP buffer` XP (default `2,000`, overridden per rule with `buffer N`) below the next level: `safe limit = xpFor(cap + 1) - buffer`. For example, `Attack: 65` with the default 2,000 XP buffer is safe up to `494,254` XP (level 66 is `496,254` XP); `Attack: 65 buffer 1500` is safe up to `494,754` XP.
  - **`No XP` rules** (`none`, `no xp`, `noxp`) ignore the XP buffer and always warn.
  - Quest Route reads the same rule syntax (`Skill: cap` and `Skill: cap buffer N`).
- **Near-cap banner, overlay and chat warning** (*Warn on attack style*): shows an amber top-center banner and compact overlay line as your XP approaches a hard cap's safe limit, escalating to a stronger red banner, overlay line and red chat warning at or past the safe limit (or on any `no xp` rule). Covers melee styles, Longrange and defensive autocast.
- **Optional attack-style hiding** (*Hide capped attack styles*, off by default): hides combat style buttons that train a `no xp` skill or a hard-capped skill at or past its safe limit, matching RuneLite's built-in Attack Styles plugin.
- **Quest-lockout warnings** (`PluginMessage` receiver): listens on RuneLite's `PluginMessage` bus (namespace `build-guard`, name `quest-lockouts`, data `{skill, level, quests}`) and displays `one more level locks out <quest>` in the banner when your selected style trains that skill at that level.
- **Party build sharing** (*Share build with party*, *Tell party when at risk*, *Share gear list* -- all off by default): adds the **Build Guard: party** side panel over RuneLite's built-in Party service:
  - **Builds:** each sharing member's rules and real levels in those skills;
  - **At risk:** a line when a member's selected attack style threatens one of their caps;
  - **Who has what:** worn and inventory item names shared by members (never bank items).
- **Update notes in chat** (*Show update notes in chat*, *Show what's new*): posts a short local summary once after an update, with a toggle to print it again on demand.
- **Sidebar position** (`build-guard.sidebarPosition`, default `9`): sets where the Build Guard sidebar button sits among the other plugin buttons.

## Limits and privacy

Build Guard never blocks clicks, modifies menu entries or switches attack styles for you. Hiding capped combat style buttons is strictly opt-in (off by default) and uses RuneLite's standard widget visibility flag on the player's own combat tab. Today it checks **selected attack styles** (plus quest-lockout messages posted by companion plugins), not XP lamps or item equip requirements. It makes no third-party network connections; party messages travel only through RuneLite's Party service when you turn sharing on.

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
