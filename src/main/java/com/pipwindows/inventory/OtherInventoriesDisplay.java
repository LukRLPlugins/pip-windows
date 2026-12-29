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

import com.google.gson.Gson;
import com.pipwindows.CharacterName;
import com.pipwindows.GameStates;
import com.pipwindows.PipWindowsConfig;
import com.pipwindows.link.AccountLink;
import com.pipwindows.link.AccountSnapshot;
import com.pipwindows.window.CanvasWindow;
import com.pipwindows.window.GameSkin;
import com.pipwindows.window.Part;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.AsyncBufferedImage;

/**
 * Shows the inventories of accounts in other clients, or sends this one's to the client that shows them. Does nothing
 * unless the user turned it on.
 */
@Singleton
public class OtherInventoriesDisplay
{
	/** Any free port would do, as long as it's the same in every client. */
	private static final int PORT = 47391;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ItemManager itemManager;

	@Inject
	private Gson gson;

	@Inject
	private PipWindowsConfig config;

	@Inject
	private CharacterName characterName;

	@Inject
	private CanvasWindow window;

	@Inject
	private GameSkin skin;

	private AccountLink.Secret secret;

	// Client thread only
	private AccountSnapshot sent;

	// Swing thread only
	private OtherInventoriesPanel panel;
	private volatile AccountLink link;

	public void startUp(AccountLink.Secret secret)
	{
		this.secret = secret;
		SwingUtilities.invokeLater(() ->
		{
			panel = new OtherInventoriesPanel(skin);
			window.add(Part.OTHER_INVENTORIES, panel, OtherInventoriesPanel.baseSize(config.inventoryStyle()),
				OtherInventoriesPanel.minSize(config.inventoryStyle()), on -> { }, at -> { });
			window.setAvailable(Part.OTHER_INVENTORIES, false);
			applyConfig();
		});
	}

	public void shutDown()
	{
		SwingUtilities.invokeLater(() ->
		{
			stop();
			panel = null;
		});
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (link != null)
		{
			send(read());
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (link != null && !GameStates.isInGame(event.getGameState()))
		{
			send(null);
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (PipWindowsConfig.GROUP.equals(event.getGroup()))
		{
			SwingUtilities.invokeLater(this::applyConfig);
		}
	}

	/** @return null until the game has sent the character's name */
	private AccountSnapshot read()
	{
		if (characterName.get().isEmpty())
		{
			return null;
		}
		ItemContainer container = client.getItemContainer(InventoryID.INV);
		Item[] items = container == null ? new Item[0] : container.getItems();
		int slots = Math.min(items.length, InventorySnapshot.SLOTS);
		int[] ids = new int[slots];
		int[] quantities = new int[slots];
		boolean[] stackable = new boolean[slots];
		for (int slot = 0; slot < slots; slot++)
		{
			Item item = items[slot];
			boolean empty = item.getId() < 0 || item.getQuantity() <= 0;
			ids[slot] = empty ? -1 : item.getId();
			quantities[slot] = empty ? 0 : item.getQuantity();
			stackable[slot] = !empty
				&& (item.getQuantity() > 1 || itemManager.getItemComposition(item.getId()).isStackable());
		}
		return new AccountSnapshot(characterName.get(), ids, quantities, stackable);
	}

	private void send(AccountSnapshot account)
	{
		AccountLink to = link;
		if (to != null && (account == null ? sent != null : !account.equals(sent)))
		{
			sent = account;
			to.publish(account);
		}
	}

	private void applyConfig()
	{
		if (panel == null)
		{
			return;
		}
		panel.configure(config.inventoryStyle(), config.inventoryWarnAt());
		window.setUsualSize(Part.OTHER_INVENTORIES, OtherInventoriesPanel.baseSize(config.inventoryStyle()),
			OtherInventoriesPanel.minSize(config.inventoryStyle()));
		window.setOthersIncluded(config.combineAccounts());
		if (config.combineAccounts() && link == null)
		{
			AccountLink[] started = new AccountLink[1];
			started[0] = new AccountLink(gson, PORT, secret, state -> SwingUtilities.invokeLater(() ->
			{
				if (link == started[0])
				{
					show(state);
				}
			}));
			link = started[0];
			link.start();
			// Makes the next game tick send everything
			clientThread.invokeLater(() ->
			{
				sent = null;
			});
		}
		else if (!config.combineAccounts() && link != null)
		{
			stop();
		}
	}

	private void stop()
	{
		if (link != null)
		{
			link.stop();
			link = null;
			show(new AccountLink.State(true, new ArrayList<>()));
		}
	}

	private void show(AccountLink.State state)
	{
		if (panel == null)
		{
			return;
		}
		List<AccountSnapshot> others = new ArrayList<>(state.getOthers());
		others.sort(Comparator.comparing(AccountSnapshot::getName));
		List<String> names = new ArrayList<>();
		List<InventorySnapshot> inventories = new ArrayList<>();
		for (AccountSnapshot other : others)
		{
			names.add(other.getName());
			inventories.add(new InventorySnapshot(images(other)));
		}
		panel.setInventories(names, inventories);
		window.setAvailable(Part.OTHER_INVENTORIES, !others.isEmpty());
		window.setShownElsewhere(!state.isShowing());
	}

	private BufferedImage[] images(AccountSnapshot account)
	{
		BufferedImage[] images = new BufferedImage[InventorySnapshot.SLOTS];
		Arrays.setAll(images, slot ->
		{
			if (slot >= account.getIds().length || account.getIds()[slot] < 0 || account.getQuantities()[slot] <= 0)
			{
				return null;
			}
			AsyncBufferedImage image = itemManager.getImage(account.getIds()[slot], account.getQuantities()[slot],
				account.getStackable()[slot]);
			image.onLoaded(() -> SwingUtilities.invokeLater(() ->
			{
				if (panel != null)
				{
					panel.repaint();
				}
			}));
			return image;
		});
		return images;
	}
}
