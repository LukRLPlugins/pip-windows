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
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.IntConsumer;
import javax.swing.JComponent;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.FontManager;

/**
 * A list of choices drawn like the windows. Swing's own menus only close when their window loses focus, and
 * these windows never have it, so this closes when the pointer moves away instead. Use on the Swing thread only.
 */
class DropDown
{
	private static final int LIST_WIDTH = 148;
	private static final int ROW_HEIGHT = 18;
	private static final int TEXT_LEFT = 6;
	private static final int POINTER_AWAY_MS = 600;
	private static final Color HOVER = new Color(255, 255, 255, 40);

	private final Window owner;
	private final JWindow window;
	private long pointerLastSeen = System.nanoTime();

	/** @param below what to open the list under, in screen coordinates */
	DropDown(Window owner, Rectangle below, GameSkin skin, List<String> options, int selected, double scale, IntConsumer onPicked)
	{
		this.owner = owner;
		Dimension listSize = new Dimension(LIST_WIDTH, ROW_HEIGHT * options.size());
		GameFrame frame = new GameFrame(new Rows(options, selected, onPicked), listSize, skin);
		frame.configure(listSize, false);

		window = new JWindow(owner, owner.getGraphicsConfiguration());
		window.setFocusableWindowState(false);
		window.setAlwaysOnTop(true);
		window.setContentPane(frame);
		window.setBounds(WindowGeometry.dropDown(below, WindowGeometry.scaled(frame.baseSize(), scale),
			PipWindow.usableBounds(owner.getGraphicsConfiguration().getDevice())));
		window.setVisible(true);
	}

	/** The unscaled width of a list, including its border. */
	static int width()
	{
		return LIST_WIDTH + GameFrame.BORDER * 2;
	}

	/** Whether the pointer has been away from both the list and its window for a moment. */
	boolean isPointerGone()
	{
		PointerInfo pointer = MouseInfo.getPointerInfo();
		if (pointer != null
			&& (window.getBounds().contains(pointer.getLocation()) || owner.getBounds().contains(pointer.getLocation())))
		{
			pointerLastSeen = System.nanoTime();
		}
		return System.nanoTime() - pointerLastSeen > POINTER_AWAY_MS * 1_000_000L;
	}

	void dispose()
	{
		window.dispose();
	}

	static class Rows extends JComponent
	{
		private final List<String> options;
		private final int selected;
		private int hovered = -1;

		Rows(List<String> options, int selected, IntConsumer onPicked)
		{
			this.options = options;
			this.selected = selected;
			MouseAdapter mouse = new MouseAdapter()
			{
				@Override
				public void mouseMoved(MouseEvent e)
				{
					hover(rowAt(e.getPoint()));
				}

				@Override
				public void mouseExited(MouseEvent e)
				{
					hover(-1);
				}

				@Override
				public void mouseReleased(MouseEvent e)
				{
					int row = rowAt(e.getPoint());
					if (SwingUtilities.isLeftMouseButton(e) && row >= 0)
					{
						onPicked.accept(row);
					}
				}
			};
			addMouseListener(mouse);
			addMouseMotionListener(mouse);
		}

		/** The row at a point, or -1 if it's outside the list. */
		int rowAt(Point at)
		{
			return contains(at) ? at.y * options.size() / getHeight() : -1;
		}

		private void hover(int row)
		{
			if (hovered != row)
			{
				hovered = row;
				repaint();
			}
		}

		@Override
		protected void paintComponent(Graphics graphics)
		{
			Graphics2D g = (Graphics2D) graphics.create();
			try
			{
				g.scale(getWidth() / (double) LIST_WIDTH, getHeight() / (double) (ROW_HEIGHT * options.size()));
				Font font = FontManager.getRunescapeFont();
				FontMetrics metrics = g.getFontMetrics(font);
				for (int i = 0; i < options.size(); i++)
				{
					int y = i * ROW_HEIGHT;
					if (i == hovered)
					{
						g.setColor(HOVER);
						g.fillRect(0, y, LIST_WIDTH, ROW_HEIGHT);
					}
					GameSkin.drawText(g, options.get(i), font, i == selected ? GameSkin.YELLOW : GameSkin.ORANGE,
						TEXT_LEFT, y + (ROW_HEIGHT - metrics.getHeight()) / 2 + metrics.getAscent());
				}
			}
			finally
			{
				g.dispose();
			}
		}
	}
}
