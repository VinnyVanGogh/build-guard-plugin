# Changelog

## Unreleased

- **Removed: the Group Ironman features.** Group banks, the storage log and
  storage minimums, group stats, members online and on the world map, items,
  rune pouch / quiver / seed vault, drops and collection log, "Who has it?"
  and `::find` moved to the GIM Utilities plugin. Their settings (`group*`)
  are no longer declared, so they are ignored; the stored values are left in
  your profile untouched. Players who had any of them on get a one-time chat
  line: "Build Guard: Group Ironman features moved to the GIM Utilities plugin."
  `.runelite/build-guard/group-cache.json` is no longer read or written;
  delete it if you like.
- Kept: build rules, the attack-style warning, and build sharing over
  RuneLite Party (rules, at-risk line, gear list).
- Development: builds now use the newest RuneLite release, re-checked on
  every build, and print the resolved client version. Pin one with
  `-PruneLiteVersion=<version>`. No effect on Plugin Hub releases.

## Earlier (never released)

- `::find <item>` chat command and "Who has it?" storage history (since moved
  to GIM Utilities, see above).
