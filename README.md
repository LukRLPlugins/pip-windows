# Luk's Odd Pop-out Window

A RuneLite plugin that opens a small always-on-top window with your inventory, skilling and chat, arranged how you
like, so you can keep an eye on the game while doing something else.

Install it from RuneLite's Plugin Hub: search for "Luk's Odd Pop-out Window".

<table>
  <tr>
    <td align="center" valign="top">
      <img src="docs/images/alert.png" alt="The window with three accounts, the title bar and one skill watch red because that account stopped mining" height="420"><br>
      <sub>Luk3 stopped mining, so its skill watch and the title bar turn red</sub>
    </td>
    <td align="center" valign="top">
      <img src="docs/images/edit.png" alt="Edit mode, with a cross on each part and buttons along the bottom" height="420"><br>
      <sub>Edit mode: move, resize, hide and add parts</sub>
    </td>
  </tr>
</table>

These show three accounts in one window, which is [optional](#several-accounts). Normally each client has its own.

## The window
- **Resize:** drag any edge or corner of the window. The parts along that edge get the extra room, which shows more, such
  as longer and extra lines of chat. The text stays the same size.
- **Edit:** click it at the left of the title bar, then drag parts to move them, or drag their edges and corners to change
  their shape. They line up with each other and never overlap. Click "Done" when you're finished. While editing you can also:
  - click a part's cross to hide it, and its "+" button below the parts to add it again;
  - make everything bigger or smaller with "Text +" and "Text -".
- **Right-click a part** to edit or hide it without looking for a button.
- **Roll up:** click the button at the right of the title bar to leave only the title bar, and again to get the rest back. The
  title bar still turns red for alerts.
- **Hide the whole window:** right-click its title and pick "Hide window". The button in RuneLite's title bar hides it too, and
  brings it back, or set a "Show/hide hotkey", which works while RuneLite is focused. You still get RuneLite's notifications.
- **Reset:** in Edit mode, puts the parts, their sizes, the text size and the window's position back to how they started. It
  asks first. Characters with their own layout keep theirs, and your settings in RuneLite don't change.
- Drag anywhere else to move the whole window.
- The position, size and layout are remembered for each character.
- It can stay up all the time, or appear only while RuneLite isn't the focused window.
- Your character's name is at the top, so you can tell windows apart with several clients open. Turn it off with "Show
  character name".

<table>
  <tr>
    <td align="center" valign="top">
      <img src="docs/images/on-top.png" alt="The whole window in Edit mode, on top of a text editor" width="400"><br>
      <sub>On top of another program, in Edit mode</sub>
    </td>
    <td align="center" valign="top">
      <img src="docs/images/rolled-up.png" alt="The window rolled up to a red title bar, on top of a text editor" width="400"><br>
      <sub>Rolled up, with the title bar red for an alert</sub>
    </td>
  </tr>
</table>

## Inventory
- Shows every item, or just the number of used slots. The number of items in a row changes to fit the space.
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
- Shows your latest messages in the game's colours. It's hidden until you add it: click "Edit", then "+ Chat".
  Make it taller to see more lines.
- Tabs along the bottom filter it like the game's: All, Game, Public, Private, Channel, Clan and Trade, which is
  Group for group ironmen. The choice is
  remembered per character. Clicking a tab only changes this window, not the chatbox in the game.
- Shows clan and friends chat ranks next to names, and when each message arrived. Turn the times off with "Timestamps";
  they use the format set in RuneLite's own Timestamps plugin.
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
- **Saved layouts:** keep several arrangements and switch between them.

See [docs/plan.md](docs/plan.md) for details.

## Several accounts
Turn on "Combine accounts" in each client. The first one you opened shows every account in its window, and the others hide
theirs. If it closes, another takes over with the same layout.

<table>
  <tr>
    <td align="center" valign="top">
      <img src="docs/images/accounts.png" alt="Three accounts in one window, each with an inventory and skill watch, and one chat" height="420"><br>
      <sub>Three accounts in one window</sub>
    </td>
    <td align="center" valign="top">
      <img src="docs/images/chat-account.png" alt="The menu from right-clicking the chat, listing three accounts" height="220"><br>
      <sub>Right-click the chat to pick whose it shows</sub>
    </td>
  </tr>
</table>

- Each account has its own inventory and skill watch, with its character's name above. Move, resize and hide them like any
  other part. Accounts that leave come back to the same place.
- You can hide or show the window from any of the clients.
- Combining accounts, and how that window is arranged, stay the same when RuneLite switches profiles, such as when one is linked
  to an account. Your other settings follow the profile, and the plugin has to be on in each profile you use.
- Alerts flash the account they're about, until you look at that account's client or click the window.
- There's one chat, and you choose whose it shows: right-click it and pick an account, or click the name above it.
  The tabs then filter that account's chat. Until you choose, or while that account is logged out, it shows the account in
  the client that has the window. If that one is logged out too, it shows another account that isn't.
  An account's chat is only shared while the window is showing it.

Your clients share small files in `.runelite/plugin-data/pip-windows/accounts`, and don't use the network. Each one saves its
character's name, inventory and skill, and its chat only while it's shown. The window's client saves which skill to watch,
whose chat to show, how the window is arranged and whether it's hidden. The files are deleted when a client
closes, and what a crash leaves behind is deleted the next time you combine accounts. Nothing you do in the window reaches
the game.

Whether accounts are combined and how the window is arranged are kept in `shared-window.json`, in the folder above that one.

## Sharing alerts with other programs
Turn on "Share alerts" to save which characters are waiting for you to a file, so that something like a Stream Deck key can
show it. It's off until you turn it on, the file stays on your computer, and the plugin never reads it back.

It's `alerts.json` in `.runelite/plugin-data/pip-windows`, or `alerts-<character>.json` when accounts aren't combined. It's
saved whenever an alert starts or stops, and every 5 seconds, so an older `updated` time means the client has closed:

```json
{"version":1,"updated":1767052800000,"accounts":[{"name":"Luk","skill":"FISHING","alert":"IDLE","since":1767052758000}]}
```

`alert` is `IDLE`, `FULL` or left out, and lasts as long as the window flashes. Times are in milliseconds since 1970.

## Development
Needs Java 11. `./gradlew build` builds and tests; `./gradlew run` starts a development client with the plugin loaded.

## License
[BSD 2-Clause](LICENSE)
