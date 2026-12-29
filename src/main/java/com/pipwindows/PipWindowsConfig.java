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
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(PipWindowsConfig.GROUP)
public interface PipWindowsConfig extends Config
{
	String GROUP = "pipwindows";

	@ConfigItem(
		keyName = "showCharacterName",
		name = "Show character name",
		description = "Show which character each window belongs to, for when you have several clients open",
		position = 0
	)
	default boolean showCharacterName()
	{
		return true;
	}

	@ConfigSection(
		name = "Inventory window",
		description = "A window showing your inventory",
		position = 1
	)
	String INVENTORY = "inventory";

	@ConfigSection(
		name = "Skill watch window",
		description = "A window that tells you when you stop training a skill",
		position = 2
	)
	String SKILL = "skill";

	@ConfigSection(
		name = "Chat window",
		description = "A window showing your latest chat messages",
		position = 3
	)
	String CHAT = "chat";

	@ConfigItem(
		keyName = "inventoryEnabled",
		name = "Enabled",
		description = "Show the inventory window while logged in",
		section = INVENTORY,
		position = 0
	)
	default boolean inventoryEnabled()
	{
		return true;
	}

	@ConfigItem(
		keyName = "inventoryShowWhen",
		name = "Show",
		description = "Show the window all the time, or only while RuneLite isn't the focused window",
		section = INVENTORY,
		position = 1
	)
	default ShowWhen inventoryShowWhen()
	{
		return ShowWhen.ALWAYS;
	}

	@ConfigItem(
		keyName = "inventoryStyle",
		name = "Style",
		description = "Show every item, or just the number of used slots",
		section = INVENTORY,
		position = 2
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
		position = 3
	)
	default int inventoryWarnAt()
	{
		return 24;
	}

	@Range(min = 20, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "inventoryOpacity",
		name = "Opacity",
		description = "How solid the window is",
		section = INVENTORY,
		position = 4
	)
	default int inventoryOpacity()
	{
		return 100;
	}

	@ConfigItem(
		keyName = "inventoryFlash",
		name = "Flash when full",
		description = "Highlight the window when your inventory fills while RuneLite isn't focused."
			+ "<br>Stops when you click the window, return to RuneLite or free up a slot",
		section = INVENTORY,
		position = 5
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
		position = 6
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
		position = 7
	)
	default Notification inventoryNearlyFullNotification()
	{
		return Notification.OFF;
	}

	@ConfigItem(
		keyName = "skillEnabled",
		name = "Enabled",
		description = "Show the skill watch window while logged in."
			+ "<br>Click the skill's name in the window to pick a skill or auto-detect it",
		section = SKILL,
		position = 0
	)
	default boolean skillEnabled()
	{
		return true;
	}

	@ConfigItem(
		keyName = "skillShowWhen",
		name = "Show",
		description = "Show the window all the time, or only while RuneLite isn't the focused window",
		section = SKILL,
		position = 1
	)
	default ShowWhen skillShowWhen()
	{
		return ShowWhen.ALWAYS;
	}

	@Range(min = 1, max = 60)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "skillIdleDelay",
		name = "Idle after",
		description = "How long to wait after your last action before alerting. Raise it if you get false alerts",
		section = SKILL,
		position = 2
	)
	default int skillIdleDelay()
	{
		return 3;
	}

	@ConfigItem(
		keyName = "skillFlash",
		name = "Flash when idle",
		description = "Highlight the window when you stop while RuneLite isn't focused."
			+ "<br>Stops when you click the window, return to RuneLite or start again",
		section = SKILL,
		position = 3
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
		position = 4
	)
	default Notification skillIdleNotification()
	{
		return Notification.ON;
	}

	@Range(min = 20, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "skillOpacity",
		name = "Opacity",
		description = "How solid the window is",
		section = SKILL,
		position = 5
	)
	default int skillOpacity()
	{
		return 100;
	}

	@ConfigItem(
		keyName = "chatEnabled",
		name = "Enabled",
		description = "Show the chat window while logged in. Click a tab in the window to filter it."
			+ "<br>It stays on top of other programs, so take care with private messages when sharing your screen",
		section = CHAT,
		position = 0
	)
	default boolean chatEnabled()
	{
		return false;
	}

	@ConfigItem(
		keyName = "chatShowWhen",
		name = "Show",
		description = "Show the window all the time, or only while RuneLite isn't the focused window",
		section = CHAT,
		position = 1
	)
	default ShowWhen chatShowWhen()
	{
		return ShowWhen.ALWAYS;
	}

	@ConfigItem(
		keyName = "chatOnlyWhenNew",
		name = "Only for new messages",
		description = "Hide the window until a message arrives in the chosen tab, then show it for 15 seconds",
		section = CHAT,
		position = 2
	)
	default boolean chatOnlyWhenNew()
	{
		return false;
	}

	@Range(min = 2, max = 20)
	@ConfigItem(
		keyName = "chatLines",
		name = "Lines",
		description = "How many lines of chat to show",
		section = CHAT,
		position = 3
	)
	default int chatLines()
	{
		return 6;
	}

	@Range(min = 20, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "chatOpacity",
		name = "Opacity",
		description = "How solid the window is",
		section = CHAT,
		position = 4
	)
	default int chatOpacity()
	{
		return 100;
	}
}
