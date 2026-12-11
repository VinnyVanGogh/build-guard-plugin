# Plugin messages

Build Guard talks to other plugins only over RuneLite's `PluginMessage` event
bus. No reflection, no compile-time link. Code: `QuestRouteRules.java`.

## Quest Route -> Build Guard: `questroute` / `build-rules` (v1)

Quest Route's build rules. Sent on Quest Route's startup, whenever its rules
change, and in reply to the request below.

```
namespace: "questroute"
name:      "build-rules"
data:      {
  "v": 1,
  "rules": [
    { "skill": "Attack", "cap": 65, "buffer": 1500, "noXp": false }
  ]
}
```

| Field | Type | Notes |
| --- | --- | --- |
| `v` | number | Optional. If present it must be `1`; any other value ignores the message. |
| `rules` | list | The complete list, every time. It replaces what Build Guard held. An empty list clears it. At most 40 are read. |
| `rules[].skill` | string | A RuneLite skill name, case-insensitive (`"Attack"`). Required. |
| `rules[].cap` | number | Level cap, 1 to 99. Required unless `noXp` is true. |
| `rules[].buffer` | number | Optional XP buffer for this rule, 0 or more. Beats Build Guard's global buffer. |
| `rules[].noXp` | boolean | Optional. True means no XP at all in this skill; `cap` is ignored. |

A message that is malformed (unknown skill, cap out of range, negative buffer,
a rule that is not an object, `rules` missing) is ignored whole. Build Guard
keeps the rules it already held.

## Build Guard -> Quest Route: `build-guard` / `build-rules-request`

```
namespace: "build-guard"
name:      "build-rules-request"
data:      none
```

Asks Quest Route to send `questroute` / `build-rules` now. Build Guard sends it
when it starts, and every time the player ticks **Import from Quest Route**.

## What Build Guard does with it

- **Rules from Quest Route** on and Quest Route has sent rules: the rules list
  is read-only and labelled "from Quest Route"; the Build rules box is ignored.
- **Import from Quest Route** (works with sync off): sends the request, and on
  the reply copies the rules into the Build rules box. If nothing replies within
  1.5 seconds, the panel and chat say "Quest Route not answering" and the box is
  left alone.
- Quest Route absent: Build Guard uses its own Build rules box, as always.

Quest Route needs to listen for the request and reply with the message above.
That sender lives in the Quest Route plugin, not here.
