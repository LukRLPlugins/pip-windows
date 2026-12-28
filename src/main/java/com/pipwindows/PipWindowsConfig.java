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
import com.pipwindows.window.ShowWhen;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(PipWindowsConfig.GROUP)
public interface PipWindowsConfig extends Config
{
	String GROUP = "pipwindows";

	@ConfigSection(
		name = "Inventory window",
		description = "A window showing your inventory",
		position = 0
	)
	String INVENTORY = "inventory";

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
}
