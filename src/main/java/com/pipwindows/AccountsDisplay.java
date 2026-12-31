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

import com.google.gson.Gson;
import com.pipwindows.chat.ChatDisplay;
import com.pipwindows.chat.ChatLender;
import com.pipwindows.inventory.OtherInventories;
import com.pipwindows.link.AccountLink;
import com.pipwindows.link.AccountSnapshot;
import com.pipwindows.link.ChatPicture;
import com.pipwindows.link.ChatRequest;
import com.pipwindows.link.Items;
import com.pipwindows.link.SharedSettings;
import com.pipwindows.link.SharedWindow;
import com.pipwindows.link.SkillStatus;
import com.pipwindows.skill.OtherSkills;
import com.pipwindows.skill.SkillDisplay;
import com.pipwindows.window.CanvasWindow;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ClientShutdown;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ClientUI;

/**
 * Shows the accounts in other clients, or sends this one's to the client that shows them. Does nothing unless the user
 * turned it on.
 */
@Slf4j
@Singleton
public class AccountsDisplay
{
	private static final int INVENTORY_SLOTS = 28;
	private static final String FOLDER = "accounts";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientUI clientUi;

	@Inject
	private ItemManager itemManager;

	@Inject
	private Gson gson;

	@Inject
	private PipWindowsConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private SettingsProfile settingsProfile;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private CharacterName characterName;

	@Inject
	private CanvasWindow window;

	@Inject
	private SkillDisplay skillDisplay;

	@Inject
	private OtherInventories otherInventories;

	@Inject
	private OtherSkills otherSkills;

	@Inject
	private ChatDisplay chatDisplay;

	@Inject
	private ChatLender chatLender;

	/** The plugin's own folder. */
	private AccountLink.Folder folder;
	/** Changed on the Swing thread only. */
	private volatile AccountLink link;

	// Client thread only
	private AccountSnapshot sent;

	// Swing thread only
	private boolean open;
	private boolean loaded;
	/** Whether the user wants accounts combined, whichever profile RuneLite is using. */
	private boolean combining;
	/** How the shared window was last arranged, or null. */
	private SharedWindow arranged;

	/**
	 * Call after the window's own parts are added.
	 *
	 * @param folder the plugin's own folder
	 */
	public void startUp(AccountLink.Folder folder)
	{
		this.folder = folder;
		SwingUtilities.invokeLater(() ->
		{
			open = true;
			otherSkills.setOnPicked((account, skill) ->
			{
				if (link != null)
				{
					link.watch(account, skill);
				}
			});
			chatDisplay.setOnAsk((account, request) ->
			{
				if (link != null)
				{
					link.askForChat(account, request);
				}
			});
			chatLender.setOnDrawn(chat ->
			{
				AccountLink to = link;
				if (to != null)
				{
					to.publishChat(chat);
				}
			});
			executor.execute(this::load);
		});
	}

	private void load()
	{
		SharedSettings saved = null;
		try
		{
			saved = SharedSettings.load(gson, folder.get());
		}
		catch (IOException e)
		{
			log.debug("Couldn't read the shared window's settings", e);
		}
		SharedSettings found = saved;
		SwingUtilities.invokeLater(() -> loaded(found));
	}

	private void loaded(SharedSettings saved)
	{
		if (!open)
		{
			return;
		}
		loaded = true;
		if (saved != null)
		{
			combining = saved.isCombined();
			arranged = saved.getWindow();
			configManager.setConfiguration(PipWindowsConfig.GROUP, PipWindowsConfig.COMBINE_ACCOUNTS, combining);
		}
		if (arranged != null && combining)
		{
			window.follow(arranged);
		}
		else if (arranged != null)
		{
			window.remember(arranged);
		}
		applyConfig();
	}

	private void save()
	{
		SharedSettings settings = new SharedSettings(combining, arranged);
		executor.execute(() ->
		{
			try
			{
				settings.save(gson, folder.get());
			}
			catch (IOException e)
			{
				log.debug("Couldn't save the shared window's settings", e);
			}
		});
	}

	/** Call before the window closes. */
	public void shutDown()
	{
		SwingUtilities.invokeLater(() ->
		{
			stop();
			open = false;
			loaded = false;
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

	/** Comes after RuneLite has filled in the new profile's defaults, so that they don't look like the user's choices. */
	@Subscribe(priority = -1)
	public void onProfileChanged(ProfileChanged event)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (loaded)
			{
				configManager.setConfiguration(PipWindowsConfig.GROUP, PipWindowsConfig.COMBINE_ACCOUNTS, combining);
				window.carryOver();
			}
			settingsProfile.settle();
			window.applyConfig();
			applyConfig();
		});
	}

	/** The plugin isn't shut down when the client closes, and the shared files shouldn't be left behind. */
	@Subscribe
	public void onClientShutdown(ClientShutdown event)
	{
		AccountLink closing = link;
		if (closing != null)
		{
			event.waitFor(closing.stop());
		}
	}

	/** @return null until the game has sent the character's name */
	private AccountSnapshot read()
	{
		SkillStatus skill = skillDisplay.getStatus();
		if (characterName.get().isEmpty() || skill == null)
		{
			return null;
		}
		return new AccountSnapshot(characterName.get(), clientUi.isFocused(), readItems(), skill);
	}

	private Items readItems()
	{
		ItemContainer container = client.getItemContainer(InventoryID.INV);
		Item[] items = container == null ? new Item[0] : container.getItems();
		int slots = Math.min(items.length, INVENTORY_SLOTS);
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
		return new Items(ids, quantities, stackable);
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
		if (!open || !loaded)
		{
			return;
		}
		otherInventories.applyConfig();
		if (!settingsProfile.isSwitching() && combining != config.combineAccounts())
		{
			combining = config.combineAccounts();
			save();
		}
		if (combining && link == null)
		{
			start();
		}
		else if (!combining && link != null)
		{
			stop();
		}
	}

	private void start()
	{
		LinkListener listener = new LinkListener();
		AccountLink started = new AccountLink(gson, () -> folder.get().joinSegment(FOLDER), listener);
		listener.link = started;
		link = started;
		window.setCombined(true, shared ->
		{
			started.publishWindow(shared);
			if (!shared.equals(arranged))
			{
				arranged = shared;
				save();
			}
		}, started::askToShow);
		started.publishWindow(window.shared());
		started.start();
		// Makes the next game tick send everything
		clientThread.invokeLater(() ->
		{
			sent = null;
		});
	}

	private void stop()
	{
		if (link != null)
		{
			link.stop();
			link = null;
			chatLender.lend(ChatRequest.NONE);
			show(new AccountLink.State(true, new ArrayList<>()));
			window.setCombined(false, shared -> { }, shown -> { });
		}
	}

	private void show(AccountLink.State state)
	{
		// First, so that what follows is saved if this client is the one showing it
		window.setShownElsewhere(!state.isShowing());
		Map<String, AccountSnapshot> others = new TreeMap<>();
		state.getOthers().forEach(other -> others.put(other.getName(), other));
		// It can still be listed for a moment while the same character moves between clients
		others.remove(characterName.get());
		otherInventories.keepOnly(others.keySet());
		otherSkills.keepOnly(others.keySet());
		others.forEach((name, other) ->
		{
			otherInventories.show(name, other.getItems(), other.isFocused());
			otherSkills.show(name, other.getSkill(), other.isFocused());
		});
	}

	/** Passes news from the link to the Swing thread, unless it has been replaced since. */
	private class LinkListener implements AccountLink.Listener
	{
		private AccountLink link;

		private void run(Runnable task)
		{
			SwingUtilities.invokeLater(() ->
			{
				if (AccountsDisplay.this.link == link)
				{
					task.run();
				}
			});
		}

		@Override
		public void onChanged(AccountLink.State state)
		{
			run(() -> show(state));
		}

		@Override
		public void onWindow(SharedWindow shared)
		{
			run(() ->
			{
				// The client with the window saves it
				arranged = shared;
				window.follow(shared);
			});
		}

		@Override
		public void onWatch(String skill)
		{
			run(() -> skillDisplay.choose(skill));
		}

		@Override
		public void onShowAsked(boolean shown)
		{
			run(() -> window.setShown(shown));
		}

		@Override
		public void onChatAsked(ChatRequest request)
		{
			run(() -> chatLender.lend(request));
		}

		@Override
		public void onChat(String account, ChatPicture chat)
		{
			try
			{
				BufferedImage messages = chat.image();
				run(() -> chatDisplay.show(account, chat, messages));
			}
			catch (IOException e)
			{
				log.debug("Couldn't read the other client's chat", e);
			}
		}
	}
}
