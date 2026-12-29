# Plan

## Constraints
- **Different from [Picture In Picture](https://github.com/elzerma/picture-in-picture):** that plugin mirrors the whole
  client while RuneLite is unfocused. This one leads with several purpose-built windows.
- **Display-only.** No click-to-focus and no input sent to the game. RuneLite lists plugins that manipulate the
  client's window or change focus as removed at Jagex's request.
- **RuneLite's notification flash draws inside the client**, so it can't be seen when the client is covered. Alerts
  must flash the PiP window itself.
- **No Agility** in skill watch (AFK agility aids are rejected), and no combat or boss alerts.
- **No user-entered animation IDs** (ID-based plugins are rejected). Ship a fixed list.
- **Leave other plugins' overlays alone.** RuneLite rejects plugins that manipulate overlays or infoboxes (rule added
  October 2026). Ask its developers before building anything that copies them.
- **No click-through windows:** they need native code, which the Hub forbids.

## Displays
| Display | Shows | Release |
|---|---|---|
| Inventory | Item grid or slot count; colour and alert when nearly full or full | v1 |
| Skill watch | Chosen skill, active or idle, idle time, XP gained | v1 |
| Chat | Latest messages, with filter tabs like the game's | v1 |
| Game view | Live client image, whole or cropped (minimap) | v1.1 |
| Vitals | HP, prayer, run energy, special attack | v1.2 |
| Session | XP per hour, actions to next level | v1.2 |
| Timers | Boosts and potion durations | Later |

## Skill watch
1. The user picks a skill from the window, or leaves it on auto-detect. It waits until it sees that skill start, so walking to the spot doesn't alert.
2. Active means a known animation for the skill, an XP drop in it or, for Fishing, still interacting with the spot.
3. When those stop, an adjustable grace period covers normal gaps between actions.
4. It alerts once, with a reason where known (e.g. inventory full), and re-arms when the skill starts again.

First skills: Woodcutting, Mining, Fishing, Cooking, Smithing, Fletching, Crafting, Herblore.

Alerts: a slow or solid flash on the window (photosensitivity), RuneLite's notification settings for sound and tray,
and an optional flashing border around the monitor edge.

## Build order
- [x] Repo setup
- [x] Prototype: window shell and basic inventory. Confirmed in-game 2026-12-28: keeps updating while RuneLite is
  minimized
- [ ] Inventory alerts (built, needs an in-game test)
- [ ] Skill watch for the first eight skills (built, needs an in-game test)
- [ ] Chat window with filter tabs (built, needs an in-game test)
- [ ] Sidebar panel, screenshots, icon
- [ ] v1 Hub submission
- [ ] Game view (v1.1), with a frame-rate limit
