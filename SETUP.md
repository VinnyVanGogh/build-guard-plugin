# Build Guard: setup and reference

Everything needed to configure, verify and build Build Guard. For an overview of what the plugin does, see the [README](README.md).

- [Getting started](#getting-started)
- [Settings](#settings)
  - [Display](#display)
  - [Build rules syntax](#build-rules-syntax)
  - [Group (RuneLite Party)](#group-runelite-party)
  - [Group Ironman migration note](#group-ironman-migration-note)
- [Party side panel](#party-side-panel)
- [What to verify](#what-to-verify)
- [Limitations](#limitations)
- [Building and tests](#building-and-tests)
  - [Windows checkout launcher](#windows-checkout-launcher)

## Getting started

1. Build Guard is **not on the RuneLite Plugin Hub yet**, so run it from source: install a JDK 11–21, clone the repository and run `./gradlew run` in it (details, Jagex Account sign-in and the Windows launcher are under [Building and tests](#building-and-tests)). This starts a RuneLite developer client with Build Guard loaded.
2. In that client, open **Configure Build Guard** and type your account's caps into **Build rules** (for example `Defence: 1, Prayer: none`).
3. **Optional — share builds with a group:**
   - Open RuneLite's built-in **Party** sidebar panel (enable **Party** in the plugin list if it is hidden). One person clicks **Create party** and shares the passphrase; everyone else clicks **Join party** and enters that passphrase.
   - In **Configure Build Guard → Group (RuneLite Party)**, each member turns on **Share build with party** (plus **Tell party when at risk** and **Share gear list** if wanted).
   - Open the **Build Guard: party** sidebar panel (orange shield icon) to see everyone's rules and status.

## Settings

Settings live in **Configure Build Guard** under two sections (`build-guard` config group).

### Display

| Setting | Default | What it does |
| --- | --- | --- |
| **Enabled** | On | Turns the warnings, overlays and optional style hiding on and off without disabling the plugin. |
| **Build rules** | *(empty)* | Your per-skill limits, one `Skill: limit` per line or separated by commas (see [Build rules syntax](#build-rules-syntax)). |
| **Warn on attack style** | On | Shows a top-center banner, compact overlay line and red chat warning when your selected attack style trains a capped skill near or at its safe limit, or at a quest lockout level. |
| **XP buffer** | `2000` | Keep at least this much XP below `cap + 1` on hard caps. Safe limit is `xpFor(cap + 1) - buffer` (for example cap 65 -> safe up to `494,254` XP; level 66 is `496,254` XP). Overridden per rule with `buffer N`. Ignored by `no xp` rules. |
| **Hide capped attack styles** | Off | Opt-in: hides combat style buttons that train a `no xp` skill or a hard-capped skill at or past its safe limit (same mechanism as RuneLite's built-in Attack Styles plugin). |
| **Show update notes in chat** | On | Prints what changed in the chat console (local only) once on your first login after an update, or a one-line welcome when installed while already logged in. Turning this off still marks the version as seen so old notes do not replay later. |
| **Show what's new** | Off | Tick while logged in to post the current version's update notes to the chat console immediately. Unticks itself right after posting. |
| **Sidebar position** (`build-guard.sidebarPosition`) | `9` | Order of the Build Guard sidebar button, from -99 to 99. Lower numbers sit nearer the top. The button only shows while *Share build with party* is on. |

### Build rules syntax

Enter one rule per line, or separate rules with commas:

```text
Defence: 1
Attack: 65 buffer 1500
Prayer: none
Strength: goal 99
Ranged: soft
```

| You type | Rule type | Panel label | Warns on attack style? |
| --- | --- | --- | --- |
| `Defence: 1` (or `Defence: cap 1`, levels `1`-`99`) | Hard cap | `capped at 1` | Amber near safe limit (`xpFor(cap + 1) - buffer`), red at/past safe limit |
| `Attack: 65 buffer 1500` (or `cap 65 buffer 1500`) | Hard cap + buffer | `capped at 65 (buffer 1,500 xp)` | Same, using `1,500` instead of the global `XP buffer` |
| `Prayer: none` (or `no xp`, `noxp`) | No XP | `no xp at all` | Always (ignores XP buffer) |
| `Strength: goal 99` (levels `1`-`99`) | Goal | `goal 99` | Never (informational only) |
| `Ranged: soft` | Soft cap | `warns, never blocks` | Never (informational only) |

- Skill names are case-insensitive and use Old School RuneScape spelling (`Defence`, not `Defense`).
- If the same skill appears more than once, the later entry wins.
- Entries that do not parse (unknown skill, missing colon, level outside `1`–`99`, or `0` instead of `none`) are ignored rather than guessed at.
- Attack-style checks inspect your equipped weapon category, selected combat mode and defensive autocast (`Accurate`, `Aggressive`, `Defensive`, `Controlled`, `Ranging`, `Longrange`, `Casting`, `Defensive casting`). Warnings fire on the transition into risk: `Build Guard: Controlled trains Defence (capped at 1). Change attack style before attacking.`

### Group (RuneLite Party)

Every party setting is opt-in and **Off** by default:

| Setting | Default | What it sends to your party |
| --- | --- | --- |
| **Share build with party** | Off | Sends your parsed build rules and your real levels in **only** the skills those rules name, and shows the **Build Guard: party** sidebar panel. When off, this client sends nothing and ignores builds from other members. |
| **Tell party when at risk** | Off | Requires **Share build with party**. Sends which capped skills your current attack style threatens and why (for example `GIM1 is at risk of Defence XP (Controlled attack style)`). |
| **Share gear list** | Off | Requires **Share build with party**. Sends the canonical names of items you are wearing and carrying in your inventory for **Who has what**. Nothing from your bank is read or sent. |

Each member must turn sharing on in their own client; nobody's client can read another's. Updates are sent over RuneLite's built-in `PartyService` (throttled to at most once every 5 game ticks when state changes, plus when a party member syncs). Build Guard makes no direct HTTP or third-party network connections.

If you turn **Share build with party** off while in a party, your panel closes and your client stops sending; other members keep the last snapshot they received from you until you leave the party.

### Group Ironman migration note

Group banks, the storage log, storage minimums, group stats, online presence, world map markers, rune pouch / quiver / seed vault snapshots, drops, "Who has it?" and `::find` moved to the **GIM Utilities** plugin.

If your RuneLite profile still has one of those retired `group*` switches enabled (or storage minimums set) from an earlier test build, Build Guard prints one chat line on login: `Build Guard: Group Ironman features moved to the GIM Utilities plugin.` It does not print again. Your old `group*` profile entries are left untouched and unread, and `.runelite/build-guard/group-cache.json` is no longer read or written.

## Party side panel

The **Build Guard: party** button (orange shield icon on the sidebar) is added when **Share build with party** is on and removed when it is off.

- When you are not in a party, it prompts you to join one from RuneLite's **Party** panel.
- When you are in a party with no shared payloads yet, it shows `Nothing shared yet.`
- Once members share, it renders up to three sections:
  - **Builds** — one line per member (sorted alphabetically), ordering blocking rules first (`no xp at all`, `capped at N`), then `warns, never blocks` and `goal N`, with current real levels: `GIM1: Prayer no xp at all (now 1), Defence capped at 1 (now 1)` (or `GIM2: no build rules` if sharing with empty rules).
  - **At risk** — shown when any sharing member with **Tell party when at risk** on has a blocking rule threatened by their selected style: `GIM1 is at risk of Defence XP (Controlled attack style)`.
  - **Who has what** — shown when at least one member has **Share gear list** on and carries or wears items; groups holders alphabetically under each item name, for example `Rune scimitar: GIM1, GIM2`.

## What to verify

- Set `Defence: 1` in **Build rules** with **Warn on attack style** on, then switch your weapon to **Controlled** or **Defensive** (or **Longrange** / defensive autocast): a red top-center banner, compact overlay line and red chat warning appear. Switch back to **Accurate** or **Aggressive**: banner and overlay disappear.
- Set a hard cap near your current XP (for example `Attack: 65` or `Attack: 65 buffer 1500` when approaching `494,254` / `494,754` XP): amber near-cap banner and overlay appear within the buffer window before the safe limit, turning red at or past the safe limit.
- Enable **Hide capped attack styles** (off by default): combat style buttons that train a `no xp` skill or a hard-capped skill at or past its safe limit disappear; turning the setting off or disabling the plugin restores them.
- Tick **Show what's new** while logged in: the update notes print in the chat console and the switch unticks itself.
- Join a RuneLite Party with **Share build with party** on: your row under **Builds** reads `GIM1: Defence capped at 1 (now 1)`, alongside any party mates (`GIM2`, etc.) with sharing enabled.
- Enable **Tell party when at risk** and switch to **Controlled**: **At risk** appears in every sharing member's panel.
- Enable **Share gear list** and equip or pick up an item: it appears under **Who has what** within a few seconds.
- Turn **Share build with party** off: your **Build Guard: party** sidebar icon disappears and friends' panels stop receiving new updates from you.
- On a profile that previously enabled a retired `group*` setting, log in once: `Build Guard: Group Ironman features moved to the GIM Utilities plugin.` appears once and does not repeat on later logins.

## Limitations

- **Attack styles and lockout messages.** XP lamp overlays, quest-start dialogs and Tears of Guthix checks are not wired up yet. Quest-lockout banner lines appear when another plugin posts `build-guard` / `quest-lockouts` on RuneLite's `PluginMessage` bus.
- **No click blocking or style switching.** Build Guard never blocks clicks, alters menu entries or switches styles for you. Hiding capped combat style buttons is opt-in and off by default.
- **Who has what is not a build-safety check.** It lists shared worn and carried item names without checking whether an item requires Defence or another capped skill to equip.
- **Opt-in per member.** Party members without Build Guard (or with **Share build with party** off) do not appear in the panel.

## Building and tests

Install a JDK from 11 to 21 (`build.gradle` compiles with `--release 11`), then run:

```sh
./gradlew build     # compiles and runs the JUnit test suite
./gradlew test      # runs unit tests only
./gradlew run       # launches a developer client with Build Guard and Scenarios (dev) side-loaded
```

Jagex Accounts cannot sign in with a username and password on a developer client; use the **Jagex account** button on RuneLite's sidebar instead ([RuneLite wiki: Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts)).

Development builds float on `latest.release` and re-check `repo.runelite.net` on every run so the developer client and Hub plugins stay current. Both `test` and `run` print the resolved client version first (for example `RuneLite client: 1.13.7 (requested latest.release)`), and dev builds stamp the short git commit (`0.1.0+<commit>`) so update notes re-post whenever `HEAD` changes. To bisect against a specific RuneLite release:

```sh
./gradlew build -PruneLiteVersion=1.13.5
```

This affects local development only; the Plugin Hub uses `build=standard` and replaces `build.gradle` when packaging releases.

To test RuneLite Party sharing across two logged-in accounts on one machine, pass `-PaltHome` so the second client uses a separate `.runelite` directory:

```sh
./gradlew run -PaltHome=/path/to/alt-home
```

`./gradlew run` also loads the test-only **Scenarios (dev)** sidebar (`src/test`, excluded from Plugin Hub builds) for firing synthetic `stat`, `varbit`, `varp`, `container` and `chat` events without playing; see [SCENARIOS.md](SCENARIOS.md).

### Windows checkout launcher

If you are running from a local clone or source archive on Windows without a JDK installed, double-click `tools\windows\Run-BuildGuard.cmd` inside the checkout. It requires no admin rights and keeps everything under `%LOCALAPPDATA%\BuildGuard`: if no JDK 11–21 is found, it downloads Eclipse Temurin JDK 11, verifies its pinned SHA-256 checksum before unpacking, and runs `gradlew.bat run` from that checkout. (Keep `Run-BuildGuard.cmd` inside a checkout: running it standalone tries to download the retired `gim-test-1` source tag, which is not published on this repository.)

To run the launcher's SHA-256 checksum tests (requires PowerShell 7 on any OS):

```sh
pwsh -NoProfile -File tools/windows/tests/Checksum.Tests.ps1
```
