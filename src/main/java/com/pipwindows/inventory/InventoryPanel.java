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
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import net.runelite.client.ui.FontManager;

/** Paints a snapshot in the room it's given, with as many items in a row as fit. */
class InventoryPanel extends PartPanel
{
	private static final int USUAL_COLUMNS = 4;
	private static final int SLOT_WIDTH = 42;
	private static final int SLOT_HEIGHT = 36;
	private static final int HEADER = 32;
	private static final int ICON_GAP = 6;
	private static final Dimension GRID_SIZE = new Dimension(USUAL_COLUMNS * SLOT_WIDTH,
		HEADER + rows(USUAL_COLUMNS) * SLOT_HEIGHT);
	private static final Dimension MIN_GRID_SIZE = new Dimension(126, 122);
	private static final Dimension COUNT_SIZE = new Dimension(126, 40);
	private static final Dimension MIN_COUNT_SIZE = new Dimension(80, 26);

	private final GameSkin skin;
	private InventorySnapshot snapshot = InventorySnapshot.EMPTY;
	private InventoryStyle style = InventoryStyle.GRID;
	private int warnAt = InventorySnapshot.SLOTS;
	private boolean highlighted;

	InventoryPanel(GameSkin skin)
	{
		this.skin = skin;
	}

	static Dimension baseSize(InventoryStyle style)
	{
		return new Dimension(style == InventoryStyle.GRID ? GRID_SIZE : COUNT_SIZE);
	}

	static Dimension minSize(InventoryStyle style)
	{
		return new Dimension(style == InventoryStyle.GRID ? MIN_GRID_SIZE : MIN_COUNT_SIZE);
	}

	void setSnapshot(InventorySnapshot snapshot)
	{
		this.snapshot = snapshot;
		repaint();
	}

	void configure(InventoryStyle style, int warnAt)
	{
		this.style = style;
		this.warnAt = warnAt;
		repaint();
	}

	void setHighlighted(boolean highlighted)
	{
		this.highlighted = highlighted;
		repaint();
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.scale(scale(), scale());
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

			if (style == InventoryStyle.GRID)
			{
				drawCount(g, FontManager.getRunescapeBoldFont(), area().width, HEADER);
				drawItems(g);
			}
			else
			{
				double fit = fit(area().width, area().height, COUNT_SIZE.width, COUNT_SIZE.height);
				g.scale(fit, fit);
				drawCount(g, FontManager.getRunescapeBoldFont().deriveFont(32f), (int) (area().width / fit),
					(int) (area().height / fit));
			}
		}
		finally
		{
			g.dispose();
		}
	}

	private static int rows(int columns)
	{
		return (InventorySnapshot.SLOTS + columns - 1) / columns;
	}

	/** How much something has to shrink to fit. Never more than 1, since only the text size makes things bigger. */
	private static double fit(int width, int height, int neededWidth, int neededHeight)
	{
		return Math.min(1, Math.min(width / (double) neededWidth, height / (double) neededHeight));
	}

	/** How many items to put in a row: as many as fit, or whatever shrinks them least if there isn't room for all. */
	static int columns(int width, int height)
	{
		int widest = Math.max(1, Math.min(InventorySnapshot.SLOTS, width / SLOT_WIDTH));
		if (rows(widest) * SLOT_HEIGHT <= height)
		{
			return widest;
		}
		int best = 1;
		for (int columns = 2; columns <= InventorySnapshot.SLOTS; columns++)
		{
			if (itemScale(columns, width, height) > itemScale(best, width, height))
			{
				best = columns;
			}
		}
		return best;
	}

	static double itemScale(int columns, int width, int height)
	{
		return fit(width, height, columns * SLOT_WIDTH, rows(columns) * SLOT_HEIGHT);
	}

	private void drawItems(Graphics2D g)
	{
		int height = area().height - HEADER;
		int columns = columns(area().width, height);
		double itemScale = itemScale(columns, area().width, height);
		g.translate((area().width - columns * SLOT_WIDTH * itemScale) / 2, HEADER);
		g.scale(itemScale, itemScale);
		for (int slot = 0; slot < InventorySnapshot.SLOTS; slot++)
		{
			BufferedImage image = snapshot.image(slot);
			if (image != null)
			{
				int x = slot % columns * SLOT_WIDTH + (SLOT_WIDTH - image.getWidth()) / 2;
				int y = slot / columns * SLOT_HEIGHT + (SLOT_HEIGHT - image.getHeight()) / 2;
				g.drawImage(image, x, y, null);
			}
		}
	}

	/** Draws the backpack icon and the number of used slots, centred together. */
	private void drawCount(Graphics2D g, Font font, int width, int height)
	{
		String count = snapshot.used() + "/" + InventorySnapshot.SLOTS;
		FontMetrics metrics = g.getFontMetrics(font);
		BufferedImage icon = skin.get(GameSkin.INVENTORY_ICON);
		int iconWidth = icon == null ? 0 : icon.getWidth() + ICON_GAP;
		int x = (width - iconWidth - metrics.stringWidth(count)) / 2;
		if (icon != null)
		{
			g.drawImage(icon, x, (height - icon.getHeight()) / 2, null);
		}
		// Coloured text would be hard to read on the red alert background
		GameSkin.drawText(g, count, font, highlighted ? Color.WHITE : color(snapshot.fill(warnAt)),
			x + iconWidth, (height - metrics.getHeight()) / 2 + metrics.getAscent());
	}

	private static Color color(InventorySnapshot.Fill fill)
	{
		switch (fill)
		{
			case FULL:
				return GameSkin.RED;
			case NEARLY_FULL:
				return GameSkin.ORANGE;
			default:
				return GameSkin.YELLOW;
		}
	}
}
