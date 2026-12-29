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
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** Shows the drawn chat with a row of filter tabs below it, like the game's. */
class ChatPanel extends JComponent
{
	private static final int TAB_HEIGHT = 20;

	private final GameSkin skin;

	private BufferedImage chat;
	private ChatTab selected = ChatTab.ALL;

	ChatPanel(GameSkin skin)
	{
		this.skin = skin;
	}

	static Dimension baseSize(int lines)
	{
		Dimension chat = ChatCapture.size(lines);
		return new Dimension(chat.width, chat.height + TAB_HEIGHT);
	}

	/** @param chat the drawn messages, or null to show none */
	void show(BufferedImage chat, ChatTab selected)
	{
		this.chat = chat;
		this.selected = selected;
		repaint();
	}

	/** The tab at a point, or null if the point is on the messages. The panel's scale follows its width. */
	ChatTab tabAt(Point at)
	{
		double scale = getWidth() / (double) ChatCapture.WIDTH;
		if (!contains(at) || at.y < getHeight() - TAB_HEIGHT * scale)
		{
			return null;
		}
		return ChatTab.values()[at.x * ChatTab.values().length / getWidth()];
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			double scale = getWidth() / (double) ChatCapture.WIDTH;
			g.scale(scale, scale);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			if (chat != null)
			{
				g.drawImage(chat, 0, 0, null);
			}
			int top = (int) Math.round(getHeight() / scale) - TAB_HEIGHT;
			ChatTab[] tabs = ChatTab.values();
			for (int i = 0; i < tabs.length; i++)
			{
				int left = i * ChatCapture.WIDTH / tabs.length;
				int right = (i + 1) * ChatCapture.WIDTH / tabs.length;
				paintTab(g, tabs[i], left, top, right - left);
			}
		}
		finally
		{
			g.dispose();
		}
	}

	private void paintTab(Graphics2D g, ChatTab tab, int x, int y, int width)
	{
		boolean isSelected = tab == selected;
		BufferedImage button = skin.get(isSelected ? GameSkin.CHAT_TAB_SELECTED : GameSkin.CHAT_TAB);
		if (button != null)
		{
			g.drawImage(button, x, y, width, TAB_HEIGHT, null);
		}
		else
		{
			// The game hasn't loaded its graphics yet
			g.setColor(isSelected ? ColorScheme.MEDIUM_GRAY_COLOR : ColorScheme.DARK_GRAY_COLOR);
			g.fillRect(x, y, width - 1, TAB_HEIGHT);
		}
		Font font = FontManager.getRunescapeSmallFont();
		FontMetrics metrics = g.getFontMetrics(font);
		GameSkin.drawText(g, tab.toString(), font, Color.WHITE, x + (width - metrics.stringWidth(tab.toString())) / 2,
			y + (TAB_HEIGHT - metrics.getHeight()) / 2 + metrics.getAscent());
	}
}
