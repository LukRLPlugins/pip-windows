# Luk's Odd Pop-out Window

A RuneLite plugin that opens a small always-on-top window with your inventory, skilling and chat, arranged how you
like, so you can keep an eye on the game while doing something else.

**Status: early prototype. Not on the Plugin Hub yet.**

## The window
- Use the menu at the right of the title bar to show or hide each part, arrange them or reset the layout.
- **Arrange and resize:** drag a part to move it, or drag its bottom right corner to resize it. Parts line up with each
  other and never overlap. Click "Done" when you're finished.
- Drag anywhere else to move the whole window, or its bottom right corner to resize everything.
- The position, size and layout are remembered for each character.
- It can stay up all the time, or appear only while RuneLite isn't the focused window.
- Your character's name is at the top, so you can tell windows apart with several clients open. Turn it off with "Show
  character name".

## Inventory
- Shows every item, or just the number of used slots.
- Turns orange when nearly full (you choose the number) and red when full.
- Flashes when your inventory fills while RuneLite isn't focused (slow flash, solid colour or off). It stops when you
  click the window, return to RuneLite or free up a slot.
- Sends a RuneLite notification when full and, if you turn it on, when nearly full.

## Skill watch
- Auto-detects the skill you're training, or click the skill's name to pick one. The choice is remembered per character.
- Shows whether you're active or idle, for how long, and the XP gained.
- It waits until you start, then flashes and sends a RuneLite notification when you stop.
- "Idle after" sets how long to wait first (3 seconds by default); raise it if you get false alerts.
- Skills: Woodcutting, Mining, Fishing, Cooking, Smithing, Fletching, Crafting and Herblore.

## Chat
- Shows your latest messages in the game's colours. It's hidden until you turn it on from the window's menu. Choose how
  many lines in the plugin's settings.
- Tabs along the bottom filter it like the game's: All, Game, Public, Private, Channel, Clan and Trade. The choice is
  remembered per character. Clicking a tab only changes this window, not the chatbox in the game.
- "Only for new messages" hides the chat until a message arrives, then shows it for 15 seconds.
- **Privacy:** the window stays on top of other programs, so private messages can be seen if you stream or share your
  screen.
- Messages you hide in the game, such as with its filtered or friends-only options or the Chat Filter plugin, can still
  appear here.
- It only shows messages; you can't type in it.

The window uses the game's own interface graphics, so it looks like part of Old School RuneScape.

The window is display-only: it never sends input to the game or changes which window is focused.

## Planned
- **More skills** for skill watch.
- **Game view:** the live game, or just part of it.

See [docs/plan.md](docs/plan.md) for details.

## Development
Needs Java 11. `./gradlew build` builds and tests; `./gradlew run` starts a development client with the plugin loaded.

## License
[BSD 2-Clause](LICENSE)
