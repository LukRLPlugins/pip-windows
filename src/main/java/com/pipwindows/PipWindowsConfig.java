/*
 * Copyright (c) 2026, Luk
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 *
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 * FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 * DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 * SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 * CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 * OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 * OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.pipwindows;

import com.pipwindows.inventory.InventoryStyle;
import com.pipwindows.window.FlashStyle;
import com.pipwindows.window.ShowWhen;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(PipWindowsConfig.GROUP)
public interface PipWindowsConfig extends Config
{
	String GROUP = "pipwindows";
	String SHOW_WINDOW = "showWindow";
	String COMBINE_ACCOUNTS = "combineAccounts";

	@ConfigItem(
		keyName = SHOW_WINDOW,
		name = "Show window",
		description = "Show or hide the whole window. You can also use the button in RuneLite's title bar or the hotkey, or"
			+ " right-click the window's title to hide it",
		position = 0
	)
	default boolean showWindow()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showHotkey",
		name = "Show/hide hotkey",
		description = "Shows or hides the whole window. It works while RuneLite is the focused window",
		position = 1
	)
	default Keybind showHotkey()
	{
		return Keybind.NOT_SET;
	}

	@ConfigItem(
		keyName = "showCharacterName",
		name = "Show character name",
		description = "Show which character the window belongs to, for when you have several clients open",
		position = 2
	)
	default boolean showCharacterName()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showWhen",
		name = "When to show",
		description = "Show the window all the time, or only while RuneLite isn't the focused window",
		position = 3
	)
	default ShowWhen showWhen()
	{
		return ShowWhen.ALWAYS;
	}

	@Range(min = 20, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "opacity",
		name = "Opacity",
		description = "How solid the window is",
		position = 4
	)
	default int opacity()
	{
		return 100;
	}

	@ConfigItem(
		keyName = COMBINE_ACCOUNTS,
		name = "Combine accounts",
		description = "Show the inventory and skilling of the accounts in all your clients in one window. Turn it on in each client."
			+ " They share it through files in the plugin's folder, on this computer only.<br>It stays on or off when you switch"
			+ " RuneLite profiles, and so does the window's layout",
		position = 5
	)
	default boolean combineAccounts()
	{
		return false;
	}

	@ConfigItem(
		keyName = "shareAlerts",
		name = "Share alerts",
		description = "Save which characters are waiting for you to a file in the plugin's folder on this computer, so that other"
			+ " programs can show it, such as a Stream Deck key",
		position = 6
	)
	default boolean shareAlerts()
	{
		return false;
	}

	@ConfigSection(
		name = "Inventory",
		description = "Right-click it to hide it, and click 'Edit' in the window's title bar to add it again",
		position = 7
	)
	String INVENTORY = "inventory";

	@ConfigSection(
		name = "Skill watch",
		description = "Tells you when you stop training. Click the skill's name to pick a skill or auto-detect it."
			+ "<br>Right-click it to hide it, and click 'Edit' in the window's title bar to add it again",
		position = 8
	)
	String SKILL = "skill";

	@ConfigSection(
		name = "Chat",
		description = "Right-click it to hide it, and click 'Edit' in the window's title bar to add it again. Click a tab to filter it."
			+ "<br>The window stays on top of other programs, so take care with private messages when sharing your screen",
		position = 9
	)
	String CHAT = "chat";

	@ConfigItem(
		keyName = "inventoryStyle",
		name = "Style",
		description = "Show every item, or just the number of used slots",
		section = INVENTORY,
		position = 0
	)
	default InventoryStyle inventoryStyle()
	{
		return InventoryStyle.GRID;
	}

	@Range(min = 1, max = 28)
	@ConfigItem(
		keyName = "inventoryWarnAt",
		name = "Nearly full at",
		description = "Turn orange once this many slots are used. It turns red when all 28 are used",
		section = INVENTORY,
		position = 1
	)
	default int inventoryWarnAt()
	{
		return 24;
	}

	@ConfigItem(
		keyName = "inventoryFlash",
		name = "Flash when full",
		description = "Highlight it when your inventory fills while RuneLite isn't focused."
			+ "<br>Stops when you click the window, return to RuneLite or free up a slot",
		section = INVENTORY,
		position = 2
	)
	default FlashStyle inventoryFlash()
	{
		return FlashStyle.SLOW;
	}

	@ConfigItem(
		keyName = "inventoryFullNotification",
		name = "Notify when full",
		description = "Send a RuneLite notification when your inventory fills",
		section = INVENTORY,
		position = 3
	)
	default Notification inventoryFullNotification()
	{
		return Notification.ON;
	}

	@ConfigItem(
		keyName = "inventoryNearlyFullNotification",
		name = "Notify when nearly full",
		description = "Send a RuneLite notification when your inventory reaches the 'Nearly full at' number",
		section = INVENTORY,
		position = 4
	)
	default Notification inventoryNearlyFullNotification()
	{
		return Notification.OFF;
	}

	@Range(min = 1, max = 60)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "skillIdleDelay",
		name = "Idle after",
		description = "How long to wait after your last action before alerting. Raise it if you get false alerts",
		section = SKILL,
		position = 0
	)
	default int skillIdleDelay()
	{
		return 3;
	}

	@ConfigItem(
		keyName = "skillFlash",
		name = "Flash when idle",
		description = "Highlight it when you stop while RuneLite isn't focused."
			+ "<br>Stops when you click the window, return to RuneLite or start again",
		section = SKILL,
		position = 1
	)
	default FlashStyle skillFlash()
	{
		return FlashStyle.SLOW;
	}

	@ConfigItem(
		keyName = "skillIdleNotification",
		name = "Notify when idle",
		description = "Send a RuneLite notification when you stop."
			+ "<br>Skipped if you stopped because of a full inventory and 'Notify when full' covers it",
		section = SKILL,
		position = 2
	)
	default Notification skillIdleNotification()
	{
		return Notification.ON;
	}

	@ConfigItem(
		keyName = "chatOnlyWhenNew",
		name = "Only for new messages",
		description = "Hide the chat until a message arrives in the chosen tab, then show it for 15 seconds",
		section = CHAT,
		position = 0
	)
	default boolean chatOnlyWhenNew()
	{
		return false;
	}

	@ConfigItem(
		keyName = "chatTimestamps",
		name = "Timestamps",
		description = "Show when each message arrived, in the format set in RuneLite's Timestamps plugin",
		section = CHAT,
		position = 1
	)
	default boolean chatTimestamps()
	{
		return true;
	}
}
