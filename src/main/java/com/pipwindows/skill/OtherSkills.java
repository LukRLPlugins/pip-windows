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

import com.pipwindows.PipWindowsConfig;
import com.pipwindows.link.SkillStatus;
import com.pipwindows.skill.SkillSession.State;
import com.pipwindows.window.CanvasWindow;
import com.pipwindows.window.GameSkin;
import com.pipwindows.window.Part;
import java.awt.Point;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.game.SkillIconManager;

/** Shows the watched skills of accounts in other clients. Use on the Swing thread only. */
@Slf4j
@Singleton
public class OtherSkills
{
	private static final class Shown
	{
		private SkillPanel panel;
		private State state = State.WAITING;
		private WatchedSkill choice = WatchedSkill.AUTO;
		private SkillStatus status;
	}

	@Inject
	private SkillIconManager skillIconManager;

	@Inject
	private PipWindowsConfig config;

	@Inject
	private CanvasWindow window;

	@Inject
	private GameSkin skin;

	private final Map<String, Shown> accounts = new HashMap<>();
	private BiConsumer<String, String> onPicked = (account, skill) -> { };

	/** @param onPicked called with an account and the skill that the user picked for it */
	public void setOnPicked(BiConsumer<String, String> onPicked)
	{
		this.onPicked = onPicked;
	}

	/** @param focused whether the user is looking at that account's client */
	public void show(String account, SkillStatus status, boolean focused)
	{
		WatchedSkill skill;
		WatchedSkill choice;
		State state;
		try
		{
			skill = WatchedSkill.valueOf(status.getSkill());
			choice = WatchedSkill.valueOf(status.getChoice());
			state = State.valueOf(status.getState());
		}
		catch (IllegalArgumentException e)
		{
			log.debug("The other client has a skill that this one doesn't know", e);
			return;
		}
		Part part = part(account);
		Shown shown = accounts.computeIfAbsent(account, name -> add(name, part));
		shown.choice = choice;
		shown.status = status;
		shown.panel.setSnapshot(new SkillSnapshot(skill.toString(),
			skill == WatchedSkill.AUTO ? null : skillIconManager.getSkillImage(skill.skill()), state,
			status.getTicksSinceActive(), status.getGainedXp(), status.isInventoryFull()));
		if (state != State.IDLE || focused)
		{
			window.stopFlashing(part);
		}
		else if (shown.state == State.ACTIVE && window.isShown(part))
		{
			window.flash(part, config.skillFlash());
		}
		shown.state = state;
	}

	/** How each account's skill is going, by character name. */
	public Map<String, SkillStatus> getStatuses()
	{
		Map<String, SkillStatus> statuses = new HashMap<>();
		accounts.forEach((name, shown) -> statuses.put(name, shown.status));
		return statuses;
	}

	/** Takes out the accounts that aren't in the set. */
	public void keepOnly(Set<String> names)
	{
		for (String gone : new TreeSet<>(accounts.keySet()))
		{
			if (!names.contains(gone))
			{
				accounts.remove(gone);
				window.remove(part(gone));
			}
		}
	}

	private static Part part(String account)
	{
		return Part.of(Part.Kind.SKILL, account);
	}

	private Shown add(String account, Part part)
	{
		Shown shown = new Shown();
		shown.panel = new SkillPanel(skin);
		window.add(part, shown.panel, SkillPanel.baseSize(), SkillPanel.baseSize(), shown.panel::setHighlighted,
			at -> clicked(account, at));
		return shown;
	}

	private void clicked(String account, Point at)
	{
		Shown shown = accounts.get(account);
		if (shown != null && shown.panel.isOnName(at))
		{
			window.openList(part(account), shown.panel.nameBottom(), WatchedSkill.names(), shown.choice.ordinal(),
				picked -> onPicked.accept(account, WatchedSkill.values()[picked].name()));
		}
	}
}
