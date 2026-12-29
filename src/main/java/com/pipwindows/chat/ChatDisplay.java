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
package com.pipwindows.chat;

import com.pipwindows.CharacterName;
import com.pipwindows.GameStates;
import com.pipwindows.PipWindowsConfig;
import com.pipwindows.window.DisplayWindow;
import com.pipwindows.window.FlashStyle;
import com.pipwindows.window.GameSkin;
import com.pipwindows.window.ShowWhen;
import java.awt.Point;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.ui.ClientUI;

/** Draws the chat on the client thread and shows it on the Swing thread. */
@Singleton
public class ChatDisplay
{
	private static final String KEY_PREFIX = "chat";
	private static final String TAB_KEY = "chatTab";
	// Clears the inventory and skill watch windows in their default places
	private static final int DEFAULT_LEFT = 366;
	private static final long DRAW_INTERVAL_NANOS = 200_000_000L;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientUI clientUi;

	@Inject
	private ConfigManager configManager;

	@Inject
	private PipWindowsConfig config;

	@Inject
	private CharacterName characterName;

	@Inject
	private GameSkin skin;

	@Inject
	private ChatCapture capture;

	private volatile boolean loggedIn;
	private volatile boolean hasNewMessage;
	/** The filter tab the user picked in the window. Remembered per character. */
	private volatile ChatTab tab = ChatTab.ALL;

	// Client thread only
	private final NewMessages newMessages = new NewMessages();
	private long lastDrawn;

	// Swing thread only
	private DisplayWindow window;
	private ChatPanel panel;

	public void startUp()
	{
		SwingUtilities.invokeLater(() ->
		{
			panel = new ChatPanel(skin);
			window = new DisplayWindow(configManager, clientUi, skin, KEY_PREFIX, panel,
				ChatPanel.baseSize(config.chatLines()), DEFAULT_LEFT, this::isWanted, characterName::get,
				highlighted -> { });
			window.setOnContentClicked(this::clicked);
			applyConfig();
		});
		clientThread.invokeLater(() ->
		{
			loggedIn = GameStates.isInGame(client.getGameState());
			restart();
		});
	}

	public void shutDown()
	{
		SwingUtilities.invokeLater(() ->
		{
			window.dispose();
			window = null;
			panel = null;
		});
	}

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		long now = System.nanoTime();
		if (now - lastDrawn < DRAW_INTERVAL_NANOS || !config.chatEnabled()
			|| client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		lastDrawn = now;

		ChatTab shown = tab;
		boolean seenInGame = config.chatShowWhen() == ShowWhen.UNFOCUSED && clientUi.isFocused();
		hasNewMessage = newMessages.update(capture.newestId(shown), seenInGame, now);
		if (!seenInGame)
		{
			show(capture.draw(shown), shown);
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		loggedIn = GameStates.isInGame(event.getGameState());
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			restart();
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		clientThread.invoke(this::restart);
		SwingUtilities.invokeLater(() ->
		{
			if (window != null)
			{
				window.restoreBounds();
			}
		});
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (PipWindowsConfig.GROUP.equals(event.getGroup()) && !DisplayWindow.isPositionKey(event.getKey()))
		{
			SwingUtilities.invokeLater(this::applyConfig);
		}
	}

	private boolean isWanted()
	{
		return loggedIn && config.chatEnabled() && (hasNewMessage || !config.chatOnlyWhenNew());
	}

	private void restart()
	{
		ChatTab saved = configManager.getRSProfileConfiguration(PipWindowsConfig.GROUP, TAB_KEY, ChatTab.class);
		tab = saved == null ? ChatTab.ALL : saved;
		newMessages.reset();
		hasNewMessage = false;
		// Don't show the last account's messages while the next one logs in
		show(null, tab);
	}

	private void show(BufferedImage chat, ChatTab shown)
	{
		SwingUtilities.invokeLater(() ->
		{
			// Skip messages drawn just before the user picked another tab
			if (panel != null && shown == tab)
			{
				panel.show(chat, shown);
			}
		});
	}

	private void clicked(Point at)
	{
		ChatTab picked = panel.tabAt(at);
		if (picked == null || picked == tab)
		{
			return;
		}
		tab = picked;
		configManager.setRSProfileConfiguration(PipWindowsConfig.GROUP, TAB_KEY, picked);
		clientThread.invoke(() ->
		{
			newMessages.changeTab(System.nanoTime());
			// Draw on the next tick rather than waiting
			lastDrawn = System.nanoTime() - DRAW_INTERVAL_NANOS;
		});
	}

	private void applyConfig()
	{
		if (window != null)
		{
			window.configure(ChatPanel.baseSize(config.chatLines()), config.showCharacterName(), config.chatOpacity(),
				config.chatShowWhen(), FlashStyle.OFF);
		}
	}
}
