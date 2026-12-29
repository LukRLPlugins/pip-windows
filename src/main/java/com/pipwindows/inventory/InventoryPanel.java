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

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** Paints a snapshot at a fixed base size and scales it to fit the window. */
class InventoryPanel extends JComponent
{
	private static final int COLUMNS = 4;
	private static final int ROWS = InventorySnapshot.SLOTS / COLUMNS;
	private static final int SLOT_WIDTH = 42;
	private static final int SLOT_HEIGHT = 36;
	private static final int PADDING = 6;
	private static final int HEADER = 22;
	private static final int BORDER = 2;
	private static final Dimension GRID_SIZE = new Dimension(
		COLUMNS * SLOT_WIDTH + PADDING * 2, HEADER + ROWS * SLOT_HEIGHT + PADDING);
	private static final Dimension COUNT_SIZE = new Dimension(96, 44);
	private static final Color HIGHLIGHT = new Color(150, 20, 20);

	private InventorySnapshot snapshot = InventorySnapshot.EMPTY;
	private InventoryStyle style = InventoryStyle.GRID;
	private int warnAt = InventorySnapshot.SLOTS;
	private boolean highlighted;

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

			g.setColor(highlighted ? HIGHLIGHT : ColorScheme.DARKER_GRAY_COLOR);
			g.fillRect(0, 0, base.width, base.height);

			// Red text would be hard to read on the red highlight
			Color accent = highlighted ? Color.WHITE : accent(snapshot.fill(warnAt));
			String count = snapshot.used() + "/" + InventorySnapshot.SLOTS;
			if (style == InventoryStyle.GRID)
			{
				drawCentered(g, count, FontManager.getRunescapeBoldFont(), accent, base.width, HEADER);
				drawItems(g);
			}
			else
			{
				drawCentered(g, count, FontManager.getRunescapeBoldFont().deriveFont(32f), accent, base.width, base.height);
			}

			g.setColor(snapshot.fill(warnAt) == InventorySnapshot.Fill.NORMAL ? ColorScheme.MEDIUM_GRAY_COLOR : accent);
			g.fillRect(0, 0, base.width, BORDER);
			g.fillRect(0, base.height - BORDER, base.width, BORDER);
			g.fillRect(0, 0, BORDER, base.height);
			g.fillRect(base.width - BORDER, 0, BORDER, base.height);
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
				int x = PADDING + slot % COLUMNS * SLOT_WIDTH + (SLOT_WIDTH - image.getWidth()) / 2;
				int y = HEADER + slot / COLUMNS * SLOT_HEIGHT + (SLOT_HEIGHT - image.getHeight()) / 2;
				g.drawImage(image, x, y, null);
			}
		}
	}

	private static void drawCentered(Graphics2D g, String text, Font font, Color color, int width, int height)
	{
		g.setFont(font);
		FontMetrics metrics = g.getFontMetrics();
		int x = (width - metrics.stringWidth(text)) / 2;
		int y = (height - metrics.getHeight()) / 2 + metrics.getAscent();
		g.setColor(Color.BLACK);
		g.drawString(text, x + 1, y + 1);
		g.setColor(color);
		g.drawString(text, x, y);
	}

	private static Color accent(InventorySnapshot.Fill fill)
	{
		switch (fill)
		{
			case FULL:
				return ColorScheme.PROGRESS_ERROR_COLOR;
			case NEARLY_FULL:
				return ColorScheme.PROGRESS_INPROGRESS_COLOR;
			default:
				return Color.WHITE;
		}
	}
}
