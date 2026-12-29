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

import com.pipwindows.PipWindowsConfig;
import com.pipwindows.window.GameSkin;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.IndexedSprite;
import net.runelite.api.MessageNode;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.ui.FontManager;

/**
 * Draws the latest chat messages from the game's list of them. Use on the client thread only.
 */
@Singleton
class ChatCapture
{
	static final int WIDTH = 300;
	private static final int LINE_HEIGHT = 14;
	private static final int PADDING = 8;
	private static final Color PLAIN_BACKGROUND = new Color(0xC8B99C);
	private static final Color SEE_THROUGH_BACKGROUND = new Color(0, 0, 0, 90);

	@Inject
	private Client client;

	@Inject
	private PipWindowsConfig config;

	@Inject
	private GameSkin skin;

	static Dimension size(int lines)
	{
		return new Dimension(WIDTH, lines * LINE_HEIGHT + PADDING * 2);
	}

	/** The newest message that would be shown, or -1 if there are none. Newer messages have higher numbers. */
	int newestId(ChatTab tab)
	{
		List<MessageNode> messages = newestFirst(tab);
		return messages.isEmpty() ? -1 : messages.get(0).getId();
	}

	BufferedImage draw(ChatTab tab)
	{
		boolean opaque = !client.isResized() || client.getVarbitValue(VarbitID.CHATBOX_TRANSPARENCY) == 0;
		Font font = FontManager.getRunescapeFont();
		int rows = config.chatLines();
		Dimension size = size(rows);
		BufferedImage image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try
		{
			FontMetrics metrics = g.getFontMetrics(font);
			List<List<ChatText.Piece>> lines = new ArrayList<>();
			for (MessageNode message : newestFirst(tab))
			{
				if (lines.size() >= rows)
				{
					break;
				}
				lines.addAll(0, ChatText.wrap(format(message, opaque), metrics, WIDTH - PADDING * 2));
			}
			paintBackground(g, image, opaque);
			paint(g, lines.subList(Math.max(0, lines.size() - rows), lines.size()), font, rows, !opaque);
			return image;
		}
		finally
		{
			g.dispose();
		}
	}

	private List<MessageNode> newestFirst(ChatTab tab)
	{
		List<MessageNode> messages = new ArrayList<>();
		if (client.getMessages() != null)
		{
			for (MessageNode message : client.getMessages())
			{
				if (tab.shows(message.getType()))
				{
					messages.add(message);
				}
			}
		}
		messages.sort(Comparator.comparingInt(MessageNode::getId).reversed());
		return messages;
	}

	private List<ChatText.Piece> format(MessageNode message, boolean opaque)
	{
		// Set when RuneLite or a plugin has rewritten the message, such as the answer to !lvl
		String rewritten = message.getRuneLiteFormatMessage();
		return ChatText.format(message.getType(), message.getName(), message.getSender(),
			rewritten != null ? rewritten : message.getValue(), opaque, this::icon);
	}

	private Image icon(int number)
	{
		IndexedSprite[] icons = client.getModIcons();
		return icons == null || number < 0 || number >= icons.length || icons[number] == null
			? null : image(icons[number]);
	}

	static BufferedImage image(IndexedSprite sprite)
	{
		if (sprite.getWidth() <= 0 || sprite.getHeight() <= 0)
		{
			return null;
		}
		BufferedImage image = new BufferedImage(sprite.getWidth(), sprite.getHeight(), BufferedImage.TYPE_INT_ARGB);
		byte[] pixels = sprite.getPixels();
		int[] palette = sprite.getPalette();
		for (int i = 0; i < pixels.length; i++)
		{
			// Colour 0 means transparent
			if (pixels[i] != 0)
			{
				image.setRGB(i % sprite.getWidth(), i / sprite.getWidth(), 0xFF000000 | palette[pixels[i] & 0xFF]);
			}
		}
		return image;
	}

	private void paintBackground(Graphics2D g, BufferedImage image, boolean opaque)
	{
		BufferedImage parchment = skin.get(GameSkin.CHAT_BACKGROUND);
		if (opaque && parchment != null)
		{
			g.drawImage(parchment, 0, 0, image.getWidth(), image.getHeight(), null);
			return;
		}
		g.setColor(opaque ? PLAIN_BACKGROUND : SEE_THROUGH_BACKGROUND);
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
	}

	/** Paints the lines at the bottom, leaving any spare room above them as the game does. */
	private static void paint(Graphics2D g, List<List<ChatText.Piece>> lines, Font font, int rows, boolean shadow)
	{
		g.setFont(font);
		FontMetrics metrics = g.getFontMetrics();
		int baseline = PADDING + (rows - lines.size()) * LINE_HEIGHT + LINE_HEIGHT - 3;
		for (List<ChatText.Piece> line : lines)
		{
			int x = PADDING;
			for (ChatText.Piece piece : line)
			{
				if (piece.getIcon() != null)
				{
					g.drawImage(piece.getIcon(), x, baseline - piece.getIcon().getHeight(null) + 1, null);
				}
				else if (shadow)
				{
					GameSkin.drawText(g, piece.getText(), font, piece.getColor(), x, baseline);
				}
				else
				{
					g.setColor(piece.getColor());
					g.drawString(piece.getText(), x, baseline);
				}
				x += piece.width(metrics);
			}
			baseline += LINE_HEIGHT;
		}
	}
}
