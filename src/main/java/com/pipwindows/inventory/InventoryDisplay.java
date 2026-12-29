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

import com.pipwindows.CharacterName;
import com.pipwindows.GameStates;
import com.pipwindows.PipWindowsConfig;
import com.pipwindows.inventory.InventorySnapshot.Fill;
import com.pipwindows.window.DisplayWindow;
import com.pipwindows.window.GameSkin;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ClientUI;
import net.runelite.client.util.AsyncBufferedImage;

/** Reads the inventory on the client thread and shows it in a {@link DisplayWindow} on the Swing thread. */
@Singleton
public class InventoryDisplay
{
	private static final String KEY_PREFIX = "inventory";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientUI clientUi;

	@Inject
	private ItemManager itemManager;

	@Inject
	private Notifier notifier;

	@Inject
	private ConfigManager configManager;

	@Inject
	private PipWindowsConfig config;

	@Inject
	private CharacterName characterName;

	@Inject
	private GameSkin skin;

	private volatile boolean loggedIn;

	// Client thread only
	private final FillAlert fillAlert = new FillAlert();

	// Swing thread only
	private DisplayWindow window;
	private InventoryPanel panel;

	public void startUp()
	{
		SwingUtilities.invokeLater(this::openWindow);
		clientThread.invokeLater(() ->
		{
			loggedIn = GameStates.isInGame(client.getGameState());
			fillAlert.reset();
			readInventory(client.getItemContainer(InventoryID.INV));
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
		loggedIn = GameStates.isInGame(event.getGameState());
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			fillAlert.reset();
			// Don't show the last account's items while the next one logs in
			show(InventorySnapshot.EMPTY);
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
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
		if (PipWindowsConfig.GROUP.equals(event.getGroup())
			&& !DisplayWindow.isPositionKey(event.getKey()))
		{
			SwingUtilities.invokeLater(this::applyConfig);
		}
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
		InventorySnapshot snapshot = new InventorySnapshot(images);
		show(snapshot);
		alert(fillAlert.update(snapshot.used(), config.inventoryWarnAt()));
	}

	private void alert(Fill reached)
	{
		if (!config.inventoryEnabled())
		{
			return;
		}
		if (reached == Fill.FULL)
		{
			notifier.notify(config.inventoryFullNotification(), "Your inventory is full");
			SwingUtilities.invokeLater(this::startFlashing);
		}
		else if (reached == Fill.NEARLY_FULL)
		{
			notifier.notify(config.inventoryNearlyFullNotification(), "Your inventory is nearly full");
		}
	}

	private void startFlashing()
	{
		if (window != null)
		{
			window.flash();
		}
	}

	private void show(InventorySnapshot snapshot)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.setSnapshot(snapshot);
				if (snapshot.used() < InventorySnapshot.SLOTS)
				{
					window.stopFlashing();
				}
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
		panel = new InventoryPanel(skin);
		window = new DisplayWindow(configManager, clientUi, skin, KEY_PREFIX, panel,
			InventoryPanel.baseSize(config.inventoryStyle()), 0, () -> loggedIn && config.inventoryEnabled(),
			characterName::get, panel::setHighlighted);
		applyConfig();
	}

	private void applyConfig()
	{
		if (window != null)
		{
			panel.configure(config.inventoryStyle(), config.inventoryWarnAt());
			window.configure(InventoryPanel.baseSize(config.inventoryStyle()), config.showCharacterName(),
				config.inventoryOpacity(), config.inventoryShowWhen(), config.inventoryFlash());
		}
	}
}
