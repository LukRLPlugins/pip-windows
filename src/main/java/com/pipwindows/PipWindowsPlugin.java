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

import com.google.inject.Provides;
import com.pipwindows.chat.ChatDisplay;
import com.pipwindows.chat.ChatLender;
import com.pipwindows.inventory.InventoryDisplay;
import com.pipwindows.share.AlertSharer;
import com.pipwindows.skill.SkillDisplay;
import com.pipwindows.window.CanvasWindow;
import com.pipwindows.window.GameSkin;
import com.pipwindows.window.WindowSwitch;
import javax.inject.Inject;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

@PluginDescriptor(
	name = "Luk's Odd Pop-out Window",
	internalName = "pip-windows",
	description = "A small always-on-top window for your inventory, skilling and chat, arranged how you like",
	tags = {"pip", "picture", "window", "popout", "afk", "inventory", "full", "skilling", "chat"}
)
public class PipWindowsPlugin extends Plugin
{
	@Inject
	private EventBus eventBus;

	@Inject
	private CharacterName characterName;

	@Inject
	private SettingsProfile settingsProfile;

	@Inject
	private GameSkin skin;

	@Inject
	private CanvasWindow window;

	@Inject
	private WindowSwitch windowSwitch;

	@Inject
	private InventoryDisplay inventoryDisplay;

	@Inject
	private AccountsDisplay accountsDisplay;

	@Inject
	private SkillDisplay skillDisplay;

	@Inject
	private ChatDisplay chatDisplay;

	@Inject
	private ChatLender chatLender;

	@Inject
	private AlertSharer alertSharer;

	@Override
	protected void startUp()
	{
		settingsProfile.settle();
		skin.load();
		eventBus.register(characterName);
		window.startUp();
		eventBus.register(window);
		inventoryDisplay.startUp();
		eventBus.register(inventoryDisplay);
		skillDisplay.startUp();
		eventBus.register(skillDisplay);
		chatDisplay.startUp();
		eventBus.register(chatDisplay);
		eventBus.register(chatLender);
		accountsDisplay.startUp(this::getPluginDirectory);
		eventBus.register(accountsDisplay);
		alertSharer.startUp(this::getPluginDirectory);
		windowSwitch.startUp();
	}

	@Override
	protected void shutDown()
	{
		windowSwitch.shutDown();
		alertSharer.shutDown();
		eventBus.unregister(inventoryDisplay);
		inventoryDisplay.shutDown();
		eventBus.unregister(skillDisplay);
		skillDisplay.shutDown();
		eventBus.unregister(chatDisplay);
		eventBus.unregister(chatLender);
		chatDisplay.shutDown();
		eventBus.unregister(accountsDisplay);
		accountsDisplay.shutDown();
		eventBus.unregister(window);
		window.shutDown();
		eventBus.unregister(characterName);
	}

	@Provides
	PipWindowsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(PipWindowsConfig.class);
	}
}
