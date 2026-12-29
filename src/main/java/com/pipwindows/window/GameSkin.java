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
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.game.SpriteManager;

/** The game's own interface sprites and text colours, so windows look like part of the game. */
@Singleton
public class GameSkin
{
	public static final int INVENTORY_ICON = SpriteID.SideIcons.INVENTORY;
	public static final int STATS_ICON = SpriteID.SideIcons.STATS;
	public static final int CHAT_BACKGROUND = SpriteID.CHAT_BACKGROUND;
	public static final int CHAT_TAB = SpriteID.ChatTabButton.BUTTON;
	public static final int CHAT_TAB_SELECTED = SpriteID.ChatTabButton.SELECTED;
	static final int BACKGROUND = SpriteID.TRADEBACKING;
	static final int ALERT_BACKGROUND = SpriteID.TRADEBACKING_RED;
	static final int TOP_LEFT = SpriteID.Steelborder.TOP_LEFT;
	static final int TOP_RIGHT = SpriteID.Steelborder.TOP_RIGHT;
	static final int BOTTOM_LEFT = SpriteID.Steelborder.BOTTOM_LEFT;
	static final int BOTTOM_RIGHT = SpriteID.Steelborder.BOTTOM_RIGHT;
	static final int EDGE_TOP = SpriteID.Steelborder2.EDGE_TOP;
	static final int EDGE_RIGHT = SpriteID.Steelborder2.EDGE_RIGHT;
	static final int DIVIDER = SpriteID.V2BordersSlim.HORIZONTAL_A;
	private static final int[] SPRITES = {INVENTORY_ICON, STATS_ICON, BACKGROUND, ALERT_BACKGROUND, TOP_LEFT,
		TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, EDGE_TOP, EDGE_RIGHT, DIVIDER, CHAT_BACKGROUND, CHAT_TAB,
		CHAT_TAB_SELECTED};

	public static final Color ORANGE = new Color(0xFF981F);
	public static final Color YELLOW = new Color(0xFFFF00);
	public static final Color GREEN = new Color(0x00FF00);
	public static final Color RED = new Color(0xFF5050);

	private final Map<Integer, BufferedImage> sprites = new ConcurrentHashMap<>();

	@Inject
	private SpriteManager spriteManager;

	/** Fetches the sprites, which arrive once the game has loaded its files. */
	public void load()
	{
		for (int id : SPRITES)
		{
			spriteManager.getSpriteAsync(id, 0, image -> put(id, image));
		}
	}

	void put(int id, BufferedImage image)
	{
		sprites.put(id, trim(image));
	}

	boolean isLoaded()
	{
		return sprites.size() == SPRITES.length;
	}

	/** The sprite without its transparent margins, or null until it has loaded. */
	public BufferedImage get(int id)
	{
		return sprites.get(id);
	}

	/** Draws text with the drop shadow the game uses. */
	public static void drawText(Graphics2D g, String text, Font font, Color color, int x, int y)
	{
		g.setFont(font);
		g.setColor(Color.BLACK);
		g.drawString(text, x + 1, y + 1);
		g.setColor(color);
		g.drawString(text, x, y);
	}

	static BufferedImage trim(BufferedImage image)
	{
		int left = image.getWidth();
		int top = image.getHeight();
		int right = -1;
		int bottom = -1;
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				if (image.getRGB(x, y) >>> 24 != 0)
				{
					left = Math.min(left, x);
					right = Math.max(right, x);
					top = Math.min(top, y);
					bottom = Math.max(bottom, y);
				}
			}
		}
		return right < 0 ? image : image.getSubimage(left, top, right - left + 1, bottom - top + 1);
	}
}
