@AGENTS.md

# Luk's Odd Pop-out Window — project guide

One small always-on-top window per client, with inventory, skill watch and chat parts the user can arrange. **Target: Plugin Hub.** Every change must pass
AGENTS.md (RuneLite's official agent rules, kept verbatim; don't edit it). Scope, constraints and build order: `docs/plan.md`.

## Identity (public)
- Published under the pseudonym **Luk** (GitHub org **LukRLPlugins**). Never write the maintainer's real name or
  personal email anywhere: code, docs, commits, issues, PRs. Copyright lines: `Copyright (c) 2026, Luk`.
- Before any `git push` or `gh` command that writes, run `bash .claude/scripts/board.sh whoami`. If it doesn't print
  `Luk-Plugins`, **stop and tell the user**; never log in or switch accounts to fix it. `GH_CONFIG_DIR` is set in the gitignored `.claude/settings.local.json`.
- Never commit machine paths or usernames.
- Stage files **by path** and check `git status` before committing; never `git add -A` blindly, since the user may drop raw
  screenshots in the folder.

## Commands
- `./gradlew build`: build and tests. `./gradlew run`: dev client, using the separate `pip-windows-dev` profile.
- Only the user can test in-game; never drive the game client.

## Architecture
- `window/`: `PipWindow`, the always-on-top window. It must never take focus or send input to the game.
- `window/CanvasWindow`: the plugin's one window. Owns Edit mode's buttons, the right-click menus, hiding, rolling up and flashing,
  and saves the position and layout per character (RuneLite RS profile). Every display adds its panel to it as a `Part`.
- Hidden (`showWindow`) and rolled up (`windowRolledUp`) are separate, and saved for every character. Alerts still run in both,
  but the chat isn't drawn or shared. `window/WindowSwitch` is the hotkey and the button in RuneLite's title bar. In a shared
  window, any client can ask for it to be shown or hidden.
- `window/Canvas`: holds the parts and handles dragging them. `window/Layout`: the arranging maths (snapping, no overlaps),
  and `window/EdgeDrag`: the resizing maths, both free of Swing. `Part` names are saved in layouts, so never rename them once released.
- Parts are given room (`PartPanel.area()`) in units that don't depend on the text size, which is the window's scale.
  Dragging an edge changes the room, never the scale.
- `window/GameFrame` paints the background, border and title around the canvas, using `window/GameSkin`: the game's own
  sprites (loaded at runtime with `SpriteManager`, never bundled) and text colours. Displays paint only their content.
- `link/AccountLink`: joins the clients on this computer through files in the plugin's `accounts` folder (`link/LinkFolder`), never
  the network. Whoever gets the lock on `window.lock` shows the window and reads the others' files; the system frees the lock
  if that client crashes. Each file has one writer and is replaced whole. All its work is on its own thread. Whether
  it's allowed was asked in runelite/runelite discussion 20790 and in the 1.2.0 Hub request. Never pass anything through it that acts on the game.
- `AccountsDisplay`: runs the link. `OtherInventories` and `OtherSkills` show what arrives. A `Part` is one kind of display for
  one account, and own parts have an empty account name. The shared layout is saved by character name, so every
  client can load it, and only the client with the window changes it. Chat is the exception: there's one, saved as
  `CHAT@*`, and `SharedWindow.chat` says whose it shows. `chat/ChatLender` draws it in that account's client, only while asked.
- `link/SharedSettings`: whether accounts are combined and the shared layout, in a file and not the settings, because RuneLite can
  switch profiles when an account logs in. `SettingsProfile` tells a switch apart from the user changing a setting. After one,
  `AccountsDisplay.onProfileChanged` carries both over. Never act on `combineAccounts` or `showWindow` while it's switching.
- `inventory/`, `skill/` and future displays: one package each. Read game state on the client thread, build an unchanging
  snapshot, and hand it to Swing with `invokeLater`. Swing components are touched only on the Swing thread.
- `share/`: saves alerts to a file for other programs when "Share alerts" is on. Write only, never read. Its format is in the
  README and other programs depend on it, so don't rename fields.
- `window/DropDown`: a list opened from the window. Swing menus don't work here, since they close on focus loss.
- `skill/SkillDetector`: picks the skill when set to auto-detect. Animations decide; XP only settles shared animations.
- `skill/WatchedSkill`: animations per skill, from gameval constants. Never let users enter IDs, and never add Agility.
- `chat/ChatCapture`: draws the latest messages from `Client.getMessages()`. Its tabs filter only our window; never change the
  game's own chat tabs or filters.
- Never move, hide, redraw or otherwise touch other plugins' overlays or infoboxes: the Plugin Hub rejects plugins that
  manipulate RuneLite's core UI.
- Config group `pipwindows`; keys are prefixed with the display name and permanent once released.

## Releasing
- Set `version=` in `runelite-plugin.properties` and add the version to `CHANGELOG.md`, then tag that commit `vX.Y.Z`. The
  Plugin Hub shows `version=` to players, or the commit hash if it's blank.

## Style
Tabs, Allman braces, small commits, files staged by path.
