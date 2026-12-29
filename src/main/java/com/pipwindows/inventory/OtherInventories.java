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
import com.pipwindows.inventory.InventorySnapshot.Fill;
import com.pipwindows.link.Items;
import com.pipwindows.window.CanvasWindow;
import com.pipwindows.window.GameSkin;
import com.pipwindows.window.Part;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.AsyncBufferedImage;

/** Shows the inventories of accounts in other clients. Use on the Swing thread only. */
@Singleton
public class OtherInventories
{
	private static final class Shown
	{
		private InventoryPanel panel;
		private final FillAlert alert = new FillAlert();
		private Items items;
	}

	@Inject
	private ItemManager itemManager;

	@Inject
	private PipWindowsConfig config;

	@Inject
	private CanvasWindow window;

	@Inject
	private GameSkin skin;

	private final Map<String, Shown> accounts = new HashMap<>();

	/** @param focused whether the user is looking at that account's client */
	public void show(String account, Items items, boolean focused)
	{
		Part part = part(account);
		Shown shown = accounts.computeIfAbsent(account, name -> add(part));
		if (!items.equals(shown.items))
		{
			shown.items = items;
			InventorySnapshot snapshot = new InventorySnapshot(images(items, shown.panel));
			shown.panel.setSnapshot(snapshot);
			boolean filled = shown.alert.update(snapshot.used(), config.inventoryWarnAt()) == Fill.FULL;
			if (filled && !focused && window.isShown(part))
			{
				window.flash(part, config.inventoryFlash());
			}
			else if (snapshot.used() < InventorySnapshot.SLOTS)
			{
				window.stopFlashing(part);
			}
		}
		if (focused)
		{
			window.stopFlashing(part);
		}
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

	public void applyConfig()
	{
		accounts.forEach((account, shown) ->
		{
			shown.panel.configure(config.inventoryStyle(), config.inventoryWarnAt());
			window.setUsualSize(part(account), InventoryPanel.baseSize(config.inventoryStyle()),
				InventoryPanel.minSize(config.inventoryStyle()));
		});
	}

	private static Part part(String account)
	{
		return Part.of(Part.Kind.INVENTORY, account);
	}

	private Shown add(Part part)
	{
		Shown shown = new Shown();
		shown.panel = new InventoryPanel(skin);
		shown.panel.configure(config.inventoryStyle(), config.inventoryWarnAt());
		window.add(part, shown.panel, InventoryPanel.baseSize(config.inventoryStyle()),
			InventoryPanel.minSize(config.inventoryStyle()), shown.panel::setHighlighted, at -> { });
		return shown;
	}

	private BufferedImage[] images(Items items, InventoryPanel panel)
	{
		BufferedImage[] images = new BufferedImage[InventorySnapshot.SLOTS];
		Arrays.setAll(images, slot ->
		{
			if (slot >= items.getIds().length || items.getIds()[slot] < 0 || items.getQuantities()[slot] <= 0)
			{
				return null;
			}
			AsyncBufferedImage image = itemManager.getImage(items.getIds()[slot], items.getQuantities()[slot],
				items.getStackable()[slot]);
			image.onLoaded(() -> SwingUtilities.invokeLater(panel::repaint));
			return image;
		});
		return images;
	}
}
