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

import com.pipwindows.window.GameSkin;
import com.pipwindows.window.PartPanel;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.runelite.client.ui.FontManager;

/** The inventories of accounts in other clients, each under its character's name, sharing the room there is. */
class OtherInventoriesPanel extends PartPanel
{
	private static final int NAME_HEIGHT = 18;
	private static final int GAP = 4;

	private final GameSkin skin;
	private final List<String> names = new ArrayList<>();
	private final List<InventoryPanel> panels = new ArrayList<>();
	private InventoryStyle style = InventoryStyle.GRID;
	private int warnAt = InventorySnapshot.SLOTS;

	OtherInventoriesPanel(GameSkin skin)
	{
		this.skin = skin;
	}

	static Dimension baseSize(InventoryStyle style)
	{
		return withName(InventoryPanel.baseSize(style));
	}

	static Dimension minSize(InventoryStyle style)
	{
		return withName(InventoryPanel.minSize(style));
	}

	private static Dimension withName(Dimension size)
	{
		return new Dimension(size.width, size.height + NAME_HEIGHT);
	}

	void setInventories(List<String> names, List<InventorySnapshot> inventories)
	{
		this.names.clear();
		this.names.addAll(names);
		while (panels.size() > names.size())
		{
			remove(panels.remove(panels.size() - 1));
		}
		while (panels.size() < names.size())
		{
			InventoryPanel panel = new InventoryPanel(skin);
			panel.configure(style, warnAt);
			panels.add(panel);
			add(panel);
		}
		for (int i = 0; i < panels.size(); i++)
		{
			panels.get(i).setSnapshot(inventories.get(i));
		}
		areaChanged();
		repaint();
	}

	void configure(InventoryStyle style, int warnAt)
	{
		this.style = style;
		this.warnAt = warnAt;
		panels.forEach(panel -> panel.configure(style, warnAt));
	}

	/** Where to put each inventory, name included: in whichever number of columns leaves them the most room. */
	static List<Rectangle> arrange(int count, Dimension area, Dimension usual)
	{
		List<Rectangle> best = new ArrayList<>();
		double bestFit = -1;
		for (int columns = 1; columns <= count; columns++)
		{
			int rows = (count + columns - 1) / columns;
			int width = (area.width - GAP * (columns - 1)) / columns;
			int height = (area.height - GAP * (rows - 1)) / rows;
			double fit = Math.min(width / (double) usual.width, height / (double) usual.height);
			if (fit > bestFit)
			{
				bestFit = fit;
				best.clear();
				for (int i = 0; i < count; i++)
				{
					best.add(new Rectangle(i % columns * (width + GAP), i / columns * (height + GAP), width, height));
				}
			}
		}
		return best;
	}

	private List<Rectangle> arrange()
	{
		return arrange(panels.size(), area(), baseSize(style));
	}

	@Override
	protected void areaChanged()
	{
		List<Rectangle> places = arrange();
		double scale = scale();
		for (int i = 0; i < places.size(); i++)
		{
			Rectangle place = places.get(i);
			panels.get(i).place(new Rectangle((int) Math.round(place.x * scale),
				(int) Math.round((place.y + NAME_HEIGHT) * scale), (int) Math.round(place.width * scale),
				(int) Math.round(Math.max(1, place.height - NAME_HEIGHT) * scale)), scale);
		}
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.scale(scale(), scale());
			Font font = FontManager.getRunescapeBoldFont();
			FontMetrics metrics = g.getFontMetrics(font);
			List<Rectangle> places = arrange();
			for (int i = 0; i < places.size(); i++)
			{
				Rectangle place = places.get(i);
				int x = place.x + Math.max(0, (place.width - metrics.stringWidth(names.get(i))) / 2);
				GameSkin.drawText(g, names.get(i), font, GameSkin.ORANGE, x,
					place.y + (NAME_HEIGHT - metrics.getHeight()) / 2 + metrics.getAscent());
			}
		}
		finally
		{
			g.dispose();
		}
	}
}
