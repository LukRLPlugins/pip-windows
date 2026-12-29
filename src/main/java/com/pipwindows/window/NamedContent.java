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
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JComponent;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** Puts a bar with the character's name above a display, scaling with the window like the display does. */
class NamedContent extends JComponent
{
	static final int BAR_HEIGHT = 16;

	private final JComponent content;
	private Dimension contentSize;
	private boolean nameShown = true;
	private String name = "";

	NamedContent(JComponent content, Dimension contentSize)
	{
		this.content = content;
		this.contentSize = contentSize;
		add(content);
	}

	void configure(Dimension contentSize, boolean nameShown)
	{
		this.contentSize = contentSize;
		this.nameShown = nameShown;
		revalidate();
		repaint();
	}

	/** The unscaled size of the display and the bar together. */
	Dimension baseSize()
	{
		return new Dimension(contentSize.width, contentSize.height + (nameShown ? BAR_HEIGHT : 0));
	}

	void setCharacterName(String name)
	{
		if (!this.name.equals(name))
		{
			this.name = name;
			repaint();
		}
	}

	@Override
	public void doLayout()
	{
		int bar = barHeight();
		content.setBounds(0, bar, getWidth(), getHeight() - bar);
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		int bar = barHeight();
		if (bar == 0)
		{
			return;
		}
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.setColor(ColorScheme.DARK_GRAY_COLOR);
			g.fillRect(0, 0, getWidth(), bar);
			g.scale(getWidth() / (double) contentSize.width, bar / (double) BAR_HEIGHT);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g.setFont(FontManager.getRunescapeSmallFont());
			FontMetrics metrics = g.getFontMetrics();
			int x = (contentSize.width - metrics.stringWidth(name)) / 2;
			int y = (BAR_HEIGHT - metrics.getHeight()) / 2 + metrics.getAscent();
			g.setColor(Color.WHITE);
			g.drawString(name, x, y);
		}
		finally
		{
			g.dispose();
		}
	}

	private int barHeight()
	{
		return nameShown ? (int) Math.round(getHeight() * BAR_HEIGHT / (double) baseSize().height) : 0;
	}
}
