# Luk's Interesting PiP

A RuneLite plugin that opens small always-on-top windows, each showing one part of your game, so you can keep an eye
on it while doing something else.

**Status: early prototype. Not on the Plugin Hub yet.**

## Inventory window
- Shows every item, or just the number of used slots.
- Turns orange when nearly full (you choose the number) and red when full.
- Flashes when your inventory fills while RuneLite isn't focused (slow flash, solid colour or off). It stops when you
  click the window, return to RuneLite or free up a slot.
- Sends a RuneLite notification when full and, if you turn it on, when nearly full.
- Drag it to move it; drag the bottom right corner to resize it. Its position and size are remembered for each
  character.
- Can stay up all the time, or appear only while RuneLite isn't the focused window.

## Skill watch window
- Auto-detects the skill you're training, or click the skill's name in the window to pick one. The choice is remembered per character.
- Shows whether you're active or idle, for how long, and the XP gained.
- It waits until you start, then flashes and sends a RuneLite notification when you stop.
- "Idle after" sets how long to wait first (3 seconds by default); raise it if you get false alerts.
- Skills: Woodcutting, Mining, Fishing, Cooking, Smithing, Fletching, Crafting and Herblore.

The windows use the game's own interface graphics, so they look like part of Old School RuneScape.

Each window has your character's name at the top, so you can tell them apart with several clients open. Turn it off with
"Show character name".

The windows are display-only: they never send input to the game or change which window is focused.

## Planned
- **More skills** for skill watch.
- **Game view:** the live game, or just part of it.

See [docs/plan.md](docs/plan.md) for details.

## Development
Needs Java 11. `./gradlew build` builds and tests; `./gradlew run` starts a development client with the plugin loaded.

## License
[BSD 2-Clause](LICENSE)
