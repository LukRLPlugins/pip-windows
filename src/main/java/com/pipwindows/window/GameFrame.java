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

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * Surrounds its content with the game's interface background and border, and optionally a title and its buttons.
 * Everything is painted at a fixed base size and scaled to fit the window.
 */
class GameFrame extends JComponent
{
	static final int BORDER = 6;
	static final int TITLE_HEIGHT = 20;
	private static final int TITLE_MARGIN = 4;
	private static final int BUTTON_WIDTH = 32;
	// The game's red background alone is too dull to catch the eye
	private static final Color ALERT_TINT = new Color(255, 0, 0, 110);

	private final JComponent content;
	private final GameSkin skin;
	private Dimension contentSize;
	private boolean titled = true;
	private boolean buttonsShown;
	private boolean rolledUp;
	private boolean editing;
	private String title = "";
	private boolean highlighted;
	private boolean skinPainted;

	GameFrame(JComponent content, Dimension contentSize, GameSkin skin)
	{
		this.content = content;
		this.contentSize = contentSize;
		this.skin = skin;
		add(content);
	}

	void configure(Dimension contentSize, boolean titled)
	{
		this.contentSize = contentSize;
		this.titled = titled;
		revalidate();
		repaint();
	}

	/** The unscaled size of the display, border and title together. */
	Dimension baseSize()
	{
		return new Dimension(contentSize.width + BORDER * 2, contentSize.height + BORDER * 2 + titleHeight());
	}

	void setButtonsShown(boolean buttonsShown)
	{
		this.buttonsShown = buttonsShown;
		repaint();
	}

	/** Sets whether only the title is left, which changes the buttons. */
	void setRolledUp(boolean rolledUp)
	{
		this.rolledUp = rolledUp;
		repaint();
	}

	/** @param editing whether the "Edit" button should be a "Done" button */
	void setTitle(String title, boolean editing)
	{
		if (!this.title.equals(title) || this.editing != editing)
		{
			this.title = title;
			this.editing = editing;
			repaint();
		}
	}

	/** The title bar's size on screen, including the border above it. */
	Dimension titleSize()
	{
		return new Dimension(getWidth(), (int) Math.round((BORDER + titleHeight()) * getHeight() / (double) baseSize().height));
	}

	boolean isOnEdit(Point at)
	{
		return buttonsShown && !rolledUp && at.y < titleSize().height && at.x < buttonWidth();
	}

	boolean isOnRollUp(Point at)
	{
		return buttonsShown && at.y < titleSize().height && at.x >= getWidth() - buttonWidth();
	}

	private double buttonWidth()
	{
		return (BORDER + BUTTON_WIDTH) * getWidth() / (double) baseSize().width;
	}

	/** Turns the title bar red. The parts paint their own alert backgrounds. */
	void setHighlighted(boolean highlighted)
	{
		this.highlighted = highlighted;
		repaint();
	}

	/** Repaints if the game's sprites have arrived since the last paint. */
	void refreshSkin()
	{
		if (!skinPainted && skin.isLoaded())
		{
			repaint();
		}
	}

	@Override
	public void doLayout()
	{
		Dimension base = baseSize();
		double scaleX = getWidth() / (double) base.width;
		double scaleY = getHeight() / (double) base.height;
		content.setBounds((int) Math.round(BORDER * scaleX), (int) Math.round((BORDER + titleHeight()) * scaleY),
			(int) Math.round(contentSize.width * scaleX), (int) Math.round(contentSize.height * scaleY));
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			Dimension base = baseSize();
			g.setColor(ColorScheme.DARKER_GRAY_COLOR);
			g.fillRect(0, 0, getWidth(), getHeight());
			g.scale(getWidth() / (double) base.width, getHeight() / (double) base.height);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

			skinPainted = skin.isLoaded();
			if (skinPainted)
			{
				tile(g, skin.get(GameSkin.BACKGROUND), 0, 0, base.width, base.height);
			}
			if (highlighted)
			{
				paintAlert(g, skin, new Rectangle(0, 0, base.width, BORDER + titleHeight()));
			}
			if (skinPainted)
			{
				if (titled)
				{
					BufferedImage divider = skin.get(GameSkin.DIVIDER);
					tile(g, divider, BORDER, BORDER + TITLE_HEIGHT - divider.getHeight(), contentSize.width, divider.getHeight());
				}
				paintBorder(g, base);
			}
			if (titled)
			{
				paintTitle(g, base);
			}
			if (buttonsShown)
			{
				paintButtons(g, base);
			}
		}
		finally
		{
			g.dispose();
		}
	}

	static void paintAlert(Graphics2D g, GameSkin skin, Rectangle area)
	{
		if (skin.isLoaded())
		{
			tile(g, skin.get(GameSkin.ALERT_BACKGROUND), area.x, area.y, area.width, area.height);
			g.setColor(ALERT_TINT);
		}
		else
		{
			g.setColor(ColorScheme.PROGRESS_ERROR_COLOR.darker());
		}
		g.fill(area);
	}

	private void paintBorder(Graphics2D g, Dimension base)
	{
		BufferedImage top = skin.get(GameSkin.EDGE_TOP);
		BufferedImage right = skin.get(GameSkin.EDGE_RIGHT);
		tile(g, top, 0, 0, base.width, BORDER);
		tile(g, right, base.width - BORDER, 0, BORDER, base.height);

		// The game has no bottom or left edge sprites, so turn the drawing around to reuse the other two
		Graphics2D turned = (Graphics2D) g.create();
		turned.rotate(Math.PI, base.width / 2.0, base.height / 2.0);
		tile(turned, top, 0, 0, base.width, BORDER);
		tile(turned, right, base.width - BORDER, 0, BORDER, base.height);
		turned.dispose();

		paintCorner(g, skin.get(GameSkin.TOP_LEFT), base, false, false);
		paintCorner(g, skin.get(GameSkin.TOP_RIGHT), base, true, false);
		paintCorner(g, skin.get(GameSkin.BOTTOM_LEFT), base, false, true);
		paintCorner(g, skin.get(GameSkin.BOTTOM_RIGHT), base, true, true);
	}

	private static void paintCorner(Graphics2D g, BufferedImage corner, Dimension base, boolean right, boolean bottom)
	{
		g.drawImage(corner, right ? base.width - corner.getWidth() : 0,
			bottom ? base.height - corner.getHeight() : 0, null);
	}

	private void paintButtons(Graphics2D g, Dimension base)
	{
		if (!rolledUp)
		{
			Font font = FontManager.getRunescapeSmallFont();
			FontMetrics metrics = g.getFontMetrics(font);
			GameSkin.drawText(g, editing ? "Done" : "Edit", font, editing ? GameSkin.GREEN : GameSkin.ORANGE,
				BORDER + TITLE_MARGIN, BORDER + (TITLE_HEIGHT - metrics.getHeight()) / 2 + metrics.getAscent());
		}
		// A line to roll it up, and a box to roll it down
		int x = base.width - BORDER - TITLE_MARGIN - 11;
		int y = BORDER + 4;
		for (int shadow = 1; shadow >= 0; shadow--)
		{
			g.setColor(shadow == 1 ? Color.BLACK : GameSkin.ORANGE);
			if (rolledUp)
			{
				g.drawRect(x + shadow, y + shadow, 9, 8);
				g.fillRect(x + shadow, y + shadow, 10, 2);
			}
			else
			{
				g.fillRect(x + shadow, y + 7 + shadow, 10, 2);
			}
		}
	}

	private void paintTitle(Graphics2D g, Dimension base)
	{
		Font font = FontManager.getRunescapeBoldFont();
		if (g.getFontMetrics(font).stringWidth(title) > contentSize.width - (buttonsShown ? BUTTON_WIDTH : TITLE_MARGIN) * 2)
		{
			font = FontManager.getRunescapeSmallFont();
		}
		FontMetrics metrics = g.getFontMetrics(font);
		int x = (base.width - metrics.stringWidth(title)) / 2;
		int y = BORDER + (TITLE_HEIGHT - metrics.getHeight()) / 2 + metrics.getAscent();
		GameSkin.drawText(g, title, font, GameSkin.ORANGE, x, y);
	}

	private static void tile(Graphics2D g, BufferedImage image, int x, int y, int width, int height)
	{
		Shape clip = g.getClip();
		g.clipRect(x, y, width, height);
		for (int tileY = y; tileY < y + height; tileY += image.getHeight())
		{
			for (int tileX = x; tileX < x + width; tileX += image.getWidth())
			{
				g.drawImage(image, tileX, tileY, null);
			}
		}
		g.setClip(clip);
	}

	private int titleHeight()
	{
		return titled ? TITLE_HEIGHT : 0;
	}
}
