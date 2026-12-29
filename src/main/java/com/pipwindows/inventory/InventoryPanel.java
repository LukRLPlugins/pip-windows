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
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import net.runelite.client.ui.FontManager;

/** Paints a snapshot at a fixed base size and scales it to fit its space in the window frame. */
class InventoryPanel extends JComponent
{
	private static final int COLUMNS = 4;
	private static final int ROWS = InventorySnapshot.SLOTS / COLUMNS;
	private static final int SLOT_WIDTH = 42;
	private static final int SLOT_HEIGHT = 36;
	private static final int HEADER = 32;
	private static final int ICON_GAP = 6;
	private static final Dimension GRID_SIZE = new Dimension(COLUMNS * SLOT_WIDTH, HEADER + ROWS * SLOT_HEIGHT);
	private static final Dimension COUNT_SIZE = new Dimension(126, 40);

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
			Dimension base = baseSize(style);
			g.scale(getWidth() / (double) base.width, getHeight() / (double) base.height);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

			if (style == InventoryStyle.GRID)
			{
				drawCount(g, FontManager.getRunescapeBoldFont(), base.width, HEADER);
				drawItems(g);
			}
			else
			{
				drawCount(g, FontManager.getRunescapeBoldFont().deriveFont(32f), base.width, base.height);
			}
		}
		finally
		{
			g.dispose();
		}
	}

	private void drawItems(Graphics2D g)
	{
		for (int slot = 0; slot < InventorySnapshot.SLOTS; slot++)
		{
			BufferedImage image = snapshot.image(slot);
			if (image != null)
			{
				int x = slot % COLUMNS * SLOT_WIDTH + (SLOT_WIDTH - image.getWidth()) / 2;
				int y = HEADER + slot / COLUMNS * SLOT_HEIGHT + (SLOT_HEIGHT - image.getHeight()) / 2;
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
