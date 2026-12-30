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
package com.pipwindows.share;

import com.google.gson.Gson;
import com.pipwindows.CharacterName;
import com.pipwindows.PipWindowsConfig;
import com.pipwindows.link.SkillStatus;
import com.pipwindows.share.AlertFile.Account;
import com.pipwindows.skill.OtherSkills;
import com.pipwindows.skill.SkillDisplay;
import com.pipwindows.window.CanvasWindow;
import com.pipwindows.window.Part;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.util.Filepath;

/**
 * Saves the window's alerts to a file, for other programs on this computer to show. Does nothing unless the user turned
 * it on. Only the client that shows an account saves its alerts, and nothing is ever read back.
 */
@Slf4j
@Singleton
public class AlertSharer
{
	/** Gets the plugin's folder. May touch the disk. */
	public interface Folder
	{
		Filepath get() throws IOException;
	}

	private static final int CHECK_MS = 500;
	/** How often to save when nothing has changed, so that readers know the client is still open. */
	private static final int REFRESH_MS = 5000;

	@Inject
	private PipWindowsConfig config;

	@Inject
	private CharacterName characterName;

	@Inject
	private CanvasWindow window;

	@Inject
	private SkillDisplay skillDisplay;

	@Inject
	private OtherSkills otherSkills;

	@Inject
	private Gson gson;

	@Inject
	private ScheduledExecutorService executor;

	private Folder folder;

	// Swing thread only
	private final AlertLog alerts = new AlertLog();
	private Timer timer;
	private List<Account> saved;
	private long savedAt;

	/** Call after the window has opened. */
	public void startUp(Folder folder)
	{
		this.folder = folder;
		SwingUtilities.invokeLater(() ->
		{
			saved = null;
			timer = new Timer(CHECK_MS, e -> check(System.currentTimeMillis()));
			timer.start();
		});
	}

	public void shutDown()
	{
		SwingUtilities.invokeLater(() -> timer.stop());
	}

	private void check(long now)
	{
		String own = characterName.get();
		if (!config.shareAlerts() || window.isShownElsewhere() || own.isEmpty() && !window.isCombined())
		{
			saved = null;
			return;
		}

		Map<String, SkillStatus> statuses = new TreeMap<>(otherSkills.getStatuses());
		statuses.remove(own);
		List<Account> accounts = new ArrayList<>();
		statuses.forEach((name, status) -> accounts.add(read(name, name, status, now)));
		if (!own.isEmpty())
		{
			accounts.add(read(own, "", skillDisplay.getStatus(), now));
			statuses.put(own, skillDisplay.getStatus());
		}
		alerts.keepOnly(statuses.keySet());

		if (!accounts.equals(saved) || now - savedAt >= REFRESH_MS)
		{
			saved = accounts;
			savedAt = now;
			// Windows that aren't shared are one per character, so they can't use the same file
			String file = window.isCombined() ? "alerts.json" : "alerts-" + own + ".json";
			String json = gson.toJson(new AlertFile(AlertFile.VERSION, now, accounts));
			executor.execute(() -> save(file, json));
		}
	}

	/** @param partAccount what the window calls the account, which is empty for this client's own */
	private Account read(String name, String partAccount, SkillStatus status, long now)
	{
		return alerts.update(name, status, window.isAlerting(Part.of(Part.Kind.SKILL, partAccount)),
			window.isAlerting(Part.of(Part.Kind.INVENTORY, partAccount)), now);
	}

	private void save(String file, String json)
	{
		try
		{
			Filepath directory = folder.get();
			directory.createDirectories();
			directory.joinSegment(file).write(json);
		}
		catch (IOException e)
		{
			// It's saved again in a few seconds
			log.debug("Couldn't save the alerts", e);
		}
	}
}
