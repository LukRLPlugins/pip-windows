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
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JComponent;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** Paints a snapshot at a fixed base size and scales it to fit the window. */
class SkillPanel extends JComponent
{
	private static final Dimension SIZE = new Dimension(160, 62);
	private static final int ICON_AREA = 40;
	private static final int BORDER = 2;
	private static final Color HIGHLIGHT = new Color(150, 20, 20);

	private SkillSnapshot snapshot;
	private boolean highlighted;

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
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.scale(getWidth() / (double) SIZE.width, getHeight() / (double) SIZE.height);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g.setColor(highlighted ? HIGHLIGHT : ColorScheme.DARKER_GRAY_COLOR);
			g.fillRect(0, 0, SIZE.width, SIZE.height);
			if (snapshot == null)
			{
				return;
			}

			// Coloured text would be hard to read on the red highlight
			Color accent = highlighted ? Color.WHITE : accent(snapshot.getState());
			g.drawImage(snapshot.getIcon(), (ICON_AREA - snapshot.getIcon().getWidth()) / 2 + BORDER,
				(SIZE.height - snapshot.getIcon().getHeight()) / 2, null);
			draw(g, snapshot.getName(), FontManager.getRunescapeBoldFont(), Color.WHITE, 19);
			draw(g, snapshot.status(), FontManager.getRunescapeFont(), accent, 36);
			draw(g, snapshot.detail(), FontManager.getRunescapeFont(),
				highlighted ? Color.WHITE : ColorScheme.LIGHT_GRAY_COLOR, 53);

			g.setColor(accent);
			g.fillRect(0, 0, SIZE.width, BORDER);
			g.fillRect(0, SIZE.height - BORDER, SIZE.width, BORDER);
			g.fillRect(0, 0, BORDER, SIZE.height);
			g.fillRect(SIZE.width - BORDER, 0, BORDER, SIZE.height);
		}
		finally
		{
			g.dispose();
		}
	}

	private static void draw(Graphics2D g, String text, Font font, Color color, int y)
	{
		g.setFont(font);
		g.setColor(Color.BLACK);
		g.drawString(text, ICON_AREA + BORDER + 1, y + 1);
		g.setColor(color);
		g.drawString(text, ICON_AREA + BORDER, y);
	}

	private static Color accent(State state)
	{
		switch (state)
		{
			case ACTIVE:
				return ColorScheme.PROGRESS_COMPLETE_COLOR;
			case IDLE:
				return ColorScheme.PROGRESS_ERROR_COLOR;
			default:
				return ColorScheme.LIGHT_GRAY_COLOR;
		}
	}
}
