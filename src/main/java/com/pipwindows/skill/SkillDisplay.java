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
package com.pipwindows.skill;

import com.pipwindows.CharacterName;
import com.pipwindows.GameStates;
import com.pipwindows.PipWindowsConfig;
import com.pipwindows.skill.SkillSession.State;
import com.pipwindows.window.DisplayWindow;
import com.pipwindows.window.GameSkin;
import java.awt.Point;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.FishingSpot;
import net.runelite.client.game.SkillIconManager;
import net.runelite.client.ui.ClientUI;

/** Watches the chosen skill on the client thread and shows its status on the Swing thread. */
@Singleton
public class SkillDisplay
{
	private static final String KEY_PREFIX = "skill";
	private static final String CHOICE_KEY = "skillChoice";
	// Wide enough to clear the inventory window in its default place
	private static final int DEFAULT_LEFT = 190;
	private static final int INVENTORY_SLOTS = 28;
	private static final double TICKS_PER_SECOND = 1 / 0.6;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientUI clientUi;

	@Inject
	private SkillIconManager skillIconManager;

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
	/** What the user picked in the window, which may be AUTO. Remembered per character. */
	private volatile WatchedSkill choice = WatchedSkill.AUTO;

	// Client thread only
	private final Map<WatchedSkill, SkillSession> sessions = new EnumMap<>(WatchedSkill.class);
	/** The skill being shown: AUTO only until a skill has been detected. */
	private WatchedSkill watched = WatchedSkill.AUTO;

	// Swing thread only
	private DisplayWindow window;
	private SkillPanel panel;

	public void startUp()
	{
		SwingUtilities.invokeLater(() ->
		{
			panel = new SkillPanel(skin);
			window = new DisplayWindow(configManager, clientUi, skin, KEY_PREFIX, panel, SkillPanel.baseSize(),
				DEFAULT_LEFT, () -> loggedIn && config.skillEnabled(),
				characterName::get, panel::setHighlighted);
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
	public void onGameTick(GameTick event)
	{
		Player player = client.getLocalPlayer();
		if (!config.skillEnabled() || player == null)
		{
			return;
		}

		Set<WatchedSkill> doing = EnumSet.noneOf(WatchedSkill.class);
		Set<WatchedSkill> gaining = EnumSet.noneOf(WatchedSkill.class);
		for (WatchedSkill skill : sessions.keySet())
		{
			if (isDoing(player, skill))
			{
				doing.add(skill);
			}
			if (sessions.get(skill).hasGained(client.getSkillExperience(skill.skill())))
			{
				gaining.add(skill);
			}
		}
		watched = choice == WatchedSkill.AUTO ? SkillDetector.detect(watched, doing, gaining) : choice;
		sessions.forEach((skill, other) ->
		{
			if (skill != watched)
			{
				other.skip(client.getSkillExperience(skill.skill()));
			}
		});
		if (watched == WatchedSkill.AUTO)
		{
			show(false);
			return;
		}

		SkillSession session = sessions.get(watched);
		int graceTicks = (int) Math.ceil(config.skillIdleDelay() * TICKS_PER_SECOND);
		boolean stopped = session.tick(client.getSkillExperience(watched.skill()), doing.contains(watched), graceTicks);
		boolean full = watched.isGathering() && isInventoryFull();
		show(full);
		if (stopped)
		{
			alert(full);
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

	private void restart()
	{
		WatchedSkill saved = configManager.getRSProfileConfiguration(PipWindowsConfig.GROUP, CHOICE_KEY, WatchedSkill.class);
		choice = saved == null ? WatchedSkill.AUTO : saved;
		watched = choice;
		for (WatchedSkill skill : WatchedSkill.values())
		{
			if (skill != WatchedSkill.AUTO)
			{
				sessions.put(skill, new SkillSession());
			}
		}
		show(false);
	}

	private void clicked(Point at)
	{
		if (!panel.isOnName(at))
		{
			return;
		}
		List<String> names = new ArrayList<>();
		for (WatchedSkill skill : WatchedSkill.values())
		{
			names.add(skill.toString());
		}
		window.toggleDropDown(names, choice.ordinal(), picked -> choose(WatchedSkill.values()[picked]));
	}

	private void choose(WatchedSkill picked)
	{
		configManager.setRSProfileConfiguration(PipWindowsConfig.GROUP, CHOICE_KEY, picked);
		choice = picked;
		clientThread.invoke(() ->
		{
			// Auto-detect keeps showing the last skill until it sees another
			if (picked != WatchedSkill.AUTO)
			{
				watched = picked;
			}
			show(false);
		});
	}

	private static boolean isDoing(Player player, WatchedSkill skill)
	{
		if (skill.isAnimation(player.getAnimation()))
		{
			return true;
		}
		if (skill != WatchedSkill.FISHING)
		{
			return false;
		}
		// Some fishing animations pause between catches, but the player keeps facing the spot
		Actor target = player.getInteracting();
		return target instanceof NPC && FishingSpot.findSpot(((NPC) target).getId()) != null;
	}

	private boolean isInventoryFull()
	{
		ItemContainer inventory = client.getItemContainer(InventoryID.INV);
		if (inventory == null)
		{
			return false;
		}
		int used = 0;
		for (Item item : inventory.getItems())
		{
			if (item.getId() >= 0 && item.getQuantity() > 0)
			{
				used++;
			}
		}
		return used >= INVENTORY_SLOTS;
	}

	private void alert(boolean inventoryFull)
	{
		// The inventory window has already sent its own notification for this
		boolean alreadyNotified = inventoryFull && config.inventoryEnabled()
			&& config.inventoryFullNotification().isEnabled();
		if (!alreadyNotified)
		{
			notifier.notify(config.skillIdleNotification(),
				"You stopped " + watched.toString().toLowerCase() + (inventoryFull ? ": inventory full" : ""));
		}
		SwingUtilities.invokeLater(() ->
		{
			if (window != null)
			{
				window.flash();
			}
		});
	}

	private void show(boolean inventoryFull)
	{
		SkillSession session = sessions.getOrDefault(watched, new SkillSession());
		SkillSnapshot snapshot = new SkillSnapshot(watched.toString(),
			watched == WatchedSkill.AUTO ? null : skillIconManager.getSkillImage(watched.skill()),
			session.state(), session.ticksSinceActive(), session.gainedXp(), inventoryFull);
		SwingUtilities.invokeLater(() ->
		{
			if (window != null)
			{
				panel.setSnapshot(snapshot);
				if (snapshot.getState() != State.IDLE)
				{
					window.stopFlashing();
				}
			}
		});
	}

	private void applyConfig()
	{
		if (window != null)
		{
			window.configure(SkillPanel.baseSize(), config.showCharacterName(), config.skillOpacity(),
				config.skillShowWhen(), config.skillFlash());
		}
	}
}
