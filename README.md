# PiP Windows

A RuneLite plugin that opens small always-on-top windows, each showing one part of your game, so you can keep an eye
on it while doing something else.

**Status: early prototype. Not on the Plugin Hub yet.**

## Inventory window
- Shows every item, or just the number of used slots.
- Turns orange when nearly full (you choose the number) and red when full.
- Drag it to move it; drag the bottom right corner to resize it. Its position and size are remembered.
- Can stay up all the time, or appear only while RuneLite isn't the focused window.

The windows are display-only: they never send input to the game or change which window is focused.

## Planned
- **Alerts:** a flashing window and RuneLite notifications when your inventory fills.
- **Skill watch:** pick a skill and get alerted when you stop doing it.
- **Game view:** the live game, or just part of it.

See [docs/plan.md](docs/plan.md) for details.

## Development
Needs Java 11. `./gradlew build` builds and tests; `./gradlew run` starts a development client with the plugin loaded.

## License
[BSD 2-Clause](LICENSE)
