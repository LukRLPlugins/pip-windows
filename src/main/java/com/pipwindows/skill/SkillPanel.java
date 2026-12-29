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
package com.pipwindows.skill;

import com.pipwindows.skill.SkillSession.State;
import com.pipwindows.window.GameSkin;
import com.pipwindows.window.PartPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** Paints a snapshot across the width it's given. */
class SkillPanel extends PartPanel
{
	private static final Dimension SIZE = new Dimension(148, 52);
	private static final int ICON_AREA = 38;
	private static final int NAME_HEIGHT = 20;
	private static final int ARROW_RIGHT = 11;
	private static final int ARROW_TOP = 9;
	private static final int ARROW_HEIGHT = 4;

	private final GameSkin skin;

	private SkillSnapshot snapshot;
	private boolean highlighted;

	SkillPanel(GameSkin skin)
	{
		this.skin = skin;
	}

	/** Whether a point is on the skill's name, which opens the list of skills. */
	boolean isOnName(Point at)
	{
		return at.y >= top() * scale() && at.y < nameBottom() * scale();
	}

	/** How far down the skill's name ends. */
	int nameBottom()
	{
		return top() + NAME_HEIGHT;
	}

	/** Where to start painting, so that it's in the middle of any spare height. */
	private int top()
	{
		return Math.max(0, (area().height - SIZE.height) / 2);
	}

	static Dimension baseSize()
	{
		return new Dimension(SIZE);
	}

	void setSnapshot(SkillSnapshot snapshot)
	{
		this.snapshot = snapshot;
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
		if (snapshot == null)
		{
			return;
		}
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.scale(scale(), scale());
			g.translate(0, top());
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			// Nothing detected yet, so there's no skill to show an icon for
			BufferedImage icon = snapshot.getIcon() != null ? snapshot.getIcon() : skin.get(GameSkin.STATS_ICON);
			if (icon != null)
			{
				g.drawImage(icon, (ICON_AREA - icon.getWidth()) / 2, (SIZE.height - icon.getHeight()) / 2, null);
			}
			GameSkin.drawText(g, snapshot.getName(), FontManager.getRunescapeBoldFont(),
				highlighted ? Color.WHITE : GameSkin.YELLOW, ICON_AREA, 16);
			paintArrow(g, area().width - ARROW_RIGHT, highlighted ? Color.WHITE : GameSkin.YELLOW);
			// Coloured text would be hard to read on the red alert background
			GameSkin.drawText(g, snapshot.status(), FontManager.getRunescapeFont(),
				highlighted ? Color.WHITE : color(snapshot.getState()), ICON_AREA, 32);
			GameSkin.drawText(g, snapshot.detail(), FontManager.getRunescapeFont(), Color.WHITE, ICON_AREA, 48);
		}
		finally
		{
			g.dispose();
		}
	}

	private static void paintArrow(Graphics2D g, int left, Color color)
	{
		for (int row = 0; row < ARROW_HEIGHT; row++)
		{
			int width = (ARROW_HEIGHT - row) * 2 - 1;
			g.setColor(Color.BLACK);
			g.fillRect(left + row + 1, ARROW_TOP + row + 1, width, 1);
			g.setColor(color);
			g.fillRect(left + row, ARROW_TOP + row, width, 1);
		}
	}

	private static Color color(State state)
	{
		switch (state)
		{
			case ACTIVE:
				return GameSkin.GREEN;
			case IDLE:
				return GameSkin.RED;
			default:
				return ColorScheme.LIGHT_GRAY_COLOR;
		}
	}
}
