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
package com.pipwindows.chat;

import com.pipwindows.window.GameSkin;
import com.pipwindows.window.PartPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.function.Consumer;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** Shows the drawn chat with filter tabs below it, like the game's. The tabs take two rows if it's narrow. */
class ChatPanel extends PartPanel
{
	private static final int TAB_HEIGHT = 20;
	/** The narrowest that all the tabs' names fit side by side. */
	private static final int ONE_ROW_WIDTH = 280;
	private static final int MIN_WIDTH = 168;
	private static final int MIN_LINES = 2;

	private final GameSkin skin;
	private final Consumer<Dimension> onRoomChanged;

	private BufferedImage chat;
	private ChatTab selected = ChatTab.ALL;
	private boolean inGroup;

	/** @param onRoomChanged called with the unscaled room for messages when it changes */
	ChatPanel(GameSkin skin, Consumer<Dimension> onRoomChanged)
	{
		this.skin = skin;
		this.onRoomChanged = onRoomChanged;
	}

	static Dimension baseSize(int lines)
	{
		return new Dimension(ChatCapture.USUAL_WIDTH, ChatCapture.height(lines) + TAB_HEIGHT);
	}

	static Dimension minSize()
	{
		return new Dimension(MIN_WIDTH, ChatCapture.height(MIN_LINES) + TAB_HEIGHT * 2);
	}

	@Override
	protected void areaChanged()
	{
		onRoomChanged.accept(new Dimension(area().width, tabTop()));
	}

	private int tabTop()
	{
		return area().height - (area().width < ONE_ROW_WIDTH ? 2 : 1) * TAB_HEIGHT;
	}

	/** Where a tab goes. The rows are the same width, so the second has wider tabs. */
	private Rectangle tabBounds(ChatTab tab)
	{
		int count = ChatTab.values().length;
		int inFirstRow = area().width < ONE_ROW_WIDTH ? (count + 1) / 2 : count;
		int row = tab.ordinal() / inFirstRow;
		int column = tab.ordinal() - row * inFirstRow;
		int inRow = row == 0 ? inFirstRow : count - inFirstRow;
		int left = column * area().width / inRow;
		return new Rectangle(left, tabTop() + row * TAB_HEIGHT, (column + 1) * area().width / inRow - left, TAB_HEIGHT);
	}

	/**
	 * @param chat the drawn messages, or null to show none
	 * @param inGroup whether the player is a group ironman
	 */
	void show(BufferedImage chat, ChatTab selected, boolean inGroup)
	{
		this.inGroup = inGroup;
		this.chat = chat;
		this.selected = selected;
		repaint();
	}

	/** Shows a tab as picked while its messages are on their way. */
	void select(ChatTab tab)
	{
		selected = tab;
		repaint();
	}

	/** The tab at a point, or null if the point is on the messages. */
	ChatTab tabAt(Point at)
	{
		Point unscaled = new Point((int) (at.x / scale()), (int) (at.y / scale()));
		return Arrays.stream(ChatTab.values()).filter(tab -> tabBounds(tab).contains(unscaled)).findFirst().orElse(null);
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.scale(scale(), scale());
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			if (chat != null)
			{
				// Stretched for the moment it takes to be drawn again after a resize
				g.drawImage(chat, 0, 0, area().width, tabTop(), null);
			}
			for (ChatTab tab : ChatTab.values())
			{
				paintTab(g, tab, tabBounds(tab));
			}
		}
		finally
		{
			g.dispose();
		}
	}

	private void paintTab(Graphics2D g, ChatTab tab, Rectangle at)
	{
		boolean isSelected = tab == selected;
		BufferedImage button = skin.get(isSelected ? GameSkin.CHAT_TAB_SELECTED : GameSkin.CHAT_TAB);
		if (button != null)
		{
			g.drawImage(button, at.x, at.y, at.width, at.height, null);
		}
		else
		{
			// The game hasn't loaded its graphics yet
			g.setColor(isSelected ? ColorScheme.MEDIUM_GRAY_COLOR : ColorScheme.DARK_GRAY_COLOR);
			g.fillRect(at.x, at.y, at.width - 1, at.height);
		}
		Font font = FontManager.getRunescapeSmallFont();
		FontMetrics metrics = g.getFontMetrics(font);
		String label = tab.label(inGroup);
		GameSkin.drawText(g, label, font, Color.WHITE,
			at.x + (at.width - metrics.stringWidth(label)) / 2,
			at.y + (TAB_HEIGHT - metrics.getHeight()) / 2 + metrics.getAscent());
	}
}
