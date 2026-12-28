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
package com.pipwindows.inventory;

import com.pipwindows.PipWindowsConfig;
import com.pipwindows.window.PipWindow;
import com.pipwindows.window.ShowWhen;
import java.awt.Point;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ClientUI;
import net.runelite.client.util.AsyncBufferedImage;

/** Reads the inventory on the client thread and shows it in a {@link PipWindow} on the Swing thread. */
@Singleton
public class InventoryDisplay
{
	private static final String LOCATION_KEY = "inventoryLocation";
	private static final String SCALE_KEY = "inventoryScale";
	private static final int VISIBILITY_CHECK_MS = 200;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientUI clientUi;

	@Inject
	private ItemManager itemManager;

	@Inject
	private ConfigManager configManager;

	@Inject
	private PipWindowsConfig config;

	private volatile boolean loggedIn;

	// Swing thread only
	private PipWindow window;
	private InventoryPanel panel;
	private Timer visibilityTimer;

	public void startUp()
	{
		SwingUtilities.invokeLater(this::openWindow);
		clientThread.invokeLater(() ->
		{
			loggedIn = isInGame(client.getGameState());
			readInventory(client.getItemContainer(InventoryID.INV));
		});
	}

	public void shutDown()
	{
		SwingUtilities.invokeLater(() ->
		{
			visibilityTimer.stop();
			window.dispose();
			visibilityTimer = null;
			window = null;
			panel = null;
		});
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() == InventoryID.INV)
		{
			readInventory(event.getItemContainer());
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		loggedIn = isInGame(event.getGameState());
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			// Don't show the last account's items while the next one logs in
			show(InventorySnapshot.EMPTY);
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (PipWindowsConfig.GROUP.equals(event.getGroup())
			&& !LOCATION_KEY.equals(event.getKey())
			&& !SCALE_KEY.equals(event.getKey()))
		{
			SwingUtilities.invokeLater(this::applyConfig);
		}
	}

	private static boolean isInGame(GameState state)
	{
		// Loading and hopping are brief, so keep the window up instead of blinking it
		return state == GameState.LOGGED_IN || state == GameState.LOADING
			|| state == GameState.HOPPING || state == GameState.CONNECTION_LOST;
	}

	private void readInventory(ItemContainer container)
	{
		if (container == null)
		{
			show(InventorySnapshot.EMPTY);
			return;
		}

		Item[] items = container.getItems();
		BufferedImage[] images = new BufferedImage[InventorySnapshot.SLOTS];
		for (int slot = 0; slot < Math.min(items.length, images.length); slot++)
		{
			Item item = items[slot];
			if (item.getId() < 0 || item.getQuantity() <= 0)
			{
				continue;
			}
			boolean stackable = item.getQuantity() > 1 || itemManager.getItemComposition(item.getId()).isStackable();
			AsyncBufferedImage image = itemManager.getImage(item.getId(), item.getQuantity(), stackable);
			image.onLoaded(this::repaint);
			images[slot] = image;
		}
		show(new InventorySnapshot(images));
	}

	private void show(InventorySnapshot snapshot)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.setSnapshot(snapshot);
			}
		});
	}

	private void repaint()
	{
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.repaint();
			}
		});
	}

	private void openWindow()
	{
		Point location = configManager.getConfiguration(PipWindowsConfig.GROUP, LOCATION_KEY, Point.class);
		Double scale = configManager.getConfiguration(PipWindowsConfig.GROUP, SCALE_KEY, Double.class);
		panel = new InventoryPanel();
		window = new PipWindow(panel, InventoryPanel.baseSize(config.inventoryStyle()), location,
			scale == null ? 1 : scale, this::saveBounds);
		// A Swing timer rather than game ticks, so the window still reacts if the client stops drawing
		visibilityTimer = new Timer(VISIBILITY_CHECK_MS, e -> updateVisibility());
		visibilityTimer.start();
		applyConfig();
	}

	private void applyConfig()
	{
		if (window == null)
		{
			return;
		}
		panel.configure(config.inventoryStyle(), config.inventoryWarnAt());
		window.setBaseSize(InventoryPanel.baseSize(config.inventoryStyle()));
		window.setOpacity(config.inventoryOpacity());
		updateVisibility();
	}

	private void updateVisibility()
	{
		window.setVisible(loggedIn && config.inventoryEnabled()
			&& (config.inventoryShowWhen() == ShowWhen.ALWAYS || !clientUi.isFocused()));
	}

	private void saveBounds(Point location, double scale)
	{
		configManager.setConfiguration(PipWindowsConfig.GROUP, LOCATION_KEY, location);
		configManager.setConfiguration(PipWindowsConfig.GROUP, SCALE_KEY, scale);
	}
}
