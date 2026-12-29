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

import com.pipwindows.PipWindowsConfig;
import com.pipwindows.window.CanvasWindow;
import com.pipwindows.window.GameSkin;
import com.pipwindows.window.Part;
import com.pipwindows.window.ShowWhen;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.ui.ClientUI;

/** Draws the chat on the client thread and shows it on the Swing thread. */
@Singleton
public class ChatDisplay
{
	private static final String TAB_KEY = "chatTab";
	/** A setting in the first release. It still decides the usual height, for people who had changed it. */
	private static final String OLD_LINES_KEY = "chatLines";
	private static final int USUAL_LINES = 6;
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
	private CanvasWindow window;

	@Inject
	private GameSkin skin;

	@Inject
	private ChatCapture capture;

	/** The filter tab the user picked in the window. Remembered per character. */
	private volatile ChatTab tab = ChatTab.ALL;

	/** The unscaled room for messages, or null until the window has been laid out. */
	private volatile Dimension room;

	// Client thread only
	private final NewMessages newMessages = new NewMessages();
	private long lastDrawn;

	// Swing thread only
	private ChatPanel panel;

	public void startUp()
	{
		SwingUtilities.invokeLater(() ->
		{
			panel = new ChatPanel(skin, this::roomChanged);
			Integer lines = configManager.getConfiguration(PipWindowsConfig.GROUP, OLD_LINES_KEY, Integer.class);
			window.add(Part.CHAT, panel, ChatPanel.baseSize(lines == null ? USUAL_LINES : lines), ChatPanel.minSize(),
				highlighted -> { }, this::clicked);
		});
		clientThread.invokeLater(this::restart);
	}

	public void shutDown()
	{
		SwingUtilities.invokeLater(() -> panel = null);
	}

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		long now = System.nanoTime();
		if (now - lastDrawn < DRAW_INTERVAL_NANOS || !window.isShown(Part.CHAT)
			|| client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		lastDrawn = now;

		ChatTab shown = tab;
		boolean seenInGame = config.showWhen() == ShowWhen.UNFOCUSED && clientUi.isFocused();
		setHasNew(newMessages.update(capture.newestId(shown), seenInGame, now));
		Dimension size = room;
		if (!seenInGame && size != null)
		{
			show(capture.draw(shown, size), shown);
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			restart();
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		clientThread.invoke(this::restart);
	}

	private void restart()
	{
		ChatTab saved = configManager.getRSProfileConfiguration(PipWindowsConfig.GROUP, TAB_KEY, ChatTab.class);
		tab = saved == null ? ChatTab.ALL : saved;
		newMessages.reset();
		setHasNew(false);
		// Don't show the last account's messages while the next one logs in
		show(null, tab);
	}

	private void setHasNew(boolean hasNew)
	{
		boolean available = hasNew || !config.chatOnlyWhenNew();
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				window.setAvailable(Part.CHAT, available);
			}
		});
	}

	private void show(BufferedImage chat, ChatTab shown)
	{
		// 4 to 6 are the kinds of group ironman
		int ironman = client.getVarbitValue(VarbitID.IRONMAN);
		boolean inGroup = ironman >= 4 && ironman <= 6;
		SwingUtilities.invokeLater(() ->
		{
			// Skip messages drawn just before the user picked another tab
			if (panel != null && shown == tab)
			{
				panel.show(chat, shown, inGroup);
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
			drawSoon();
		});
	}

	private void roomChanged(Dimension room)
	{
		this.room = room;
		clientThread.invoke(this::drawSoon);
	}

	/** Draws on the next tick rather than waiting. */
	private void drawSoon()
	{
		lastDrawn = System.nanoTime() - DRAW_INTERVAL_NANOS;
	}}
