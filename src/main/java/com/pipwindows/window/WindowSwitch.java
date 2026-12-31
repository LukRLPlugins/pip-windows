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
package com.pipwindows.window;

import com.pipwindows.PipWindowsConfig;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.input.KeyManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.HotkeyListener;

/** The ways to show or hide the whole window from RuneLite: a button in its title bar, and a hotkey. */
@Singleton
public class WindowSwitch
{
	@Inject
	private ClientToolbar toolbar;

	@Inject
	private KeyManager keyManager;

	@Inject
	private PipWindowsConfig config;

	@Inject
	private CanvasWindow window;

	private NavigationButton button;
	private HotkeyListener hotkey;

	public void startUp()
	{
		// Without a panel, it goes in the title bar and not the sidebar
		button = NavigationButton.builder()
			.tooltip("Show or hide the pop-out window")
			.icon(icon())
			.priority(20)
			.onClick(window::toggleShown)
			.build();
		toolbar.addNavigation(button);
		hotkey = new HotkeyListener(config::showHotkey)
		{
			@Override
			public void hotkeyPressed()
			{
				window.toggleShown();
			}
		};
		hotkey.setEnabledOnLoginScreen(true);
		keyManager.registerKeyListener(hotkey);
	}

	public void shutDown()
	{
		keyManager.unregisterKeyListener(hotkey);
		toolbar.removeNavigation(button);
	}

	/** A small window in front of a bigger one. */
	private static BufferedImage icon()
	{
		BufferedImage icon = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = icon.createGraphics();
		g.setColor(Color.LIGHT_GRAY);
		g.drawRect(1, 2, 13, 10);
		g.setColor(GameSkin.ORANGE);
		g.fillRect(8, 7, 8, 7);
		g.dispose();
		return icon;
	}
}
