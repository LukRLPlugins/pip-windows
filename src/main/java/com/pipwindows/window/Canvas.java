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
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JComponent;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** Holds the parts, and lets the user drag and resize them while arranging. Use on the Swing thread only. */
class Canvas extends JComponent implements PipWindow.DragHandler
{
	static final int MIN_WIDTH = 148;
	private static final int HINT_HEIGHT = 40;
	/** Room to drop parts to the right of and below the others. */
	private static final int ARRANGE_MARGIN = 70;
	private static final int GRIP = 14;
	private static final Color SHADE = new Color(0, 0, 0, 110);

	private static final class Item
	{
		private JComponent content;
		private Dimension size;
		private boolean available = true;
		private boolean lit;
		private Consumer<Point> onClicked;
	}

	private final GameSkin skin;
	private final Runnable onArranged;
	private final Map<Part, Item> items = new EnumMap<>(Part.class);
	private Layout layout = new Layout();
	private boolean arranging;
	private Dimension baseSize = new Dimension(MIN_WIDTH, HINT_HEIGHT);
	/** The top left of what's visible, which isn't 0, 0 while a part there is waiting to appear. */
	private Point origin = new Point();

	private Part dragged;
	private boolean resizing;
	private Point pressedAt;
	private Rectangle startBounds;
	private double startScale;

	/** @param onArranged called when the user finishes moving or resizing a part */
	Canvas(GameSkin skin, Runnable onArranged)
	{
		this.skin = skin;
		this.onArranged = onArranged;
	}

	void add(Part part, JComponent content, Dimension size, Consumer<Point> onClicked)
	{
		Item item = new Item();
		item.content = content;
		item.size = size;
		item.onClicked = onClicked;
		items.put(part, item);
		add(content);
		arrange(null);
	}

	Layout currentLayout()
	{
		return layout;
	}

	void setLayout(Layout layout)
	{
		this.layout = layout;
		dragged = null;
		arrange(null);
	}

	void setSize(Part part, Dimension size)
	{
		if (!items.get(part).size.equals(size))
		{
			items.get(part).size = size;
			arrange(null);
		}
	}

	/** Sets whether a part has something to show right now. Its place is kept while it hasn't. */
	void setAvailable(Part part, boolean available)
	{
		if (items.get(part).available != available)
		{
			items.get(part).available = available;
			refresh();
		}
	}

	/** Shows or hides a part. One that would cover others goes below them instead. */
	void setShown(Part part, boolean shown)
	{
		if (shown)
		{
			Rectangle bounds = bounds(part);
			int bottom = 0;
			boolean covers = false;
			for (Part other : items.keySet())
			{
				if (other != part && layout.isShown(other))
				{
					covers |= bounds(other).intersects(bounds);
					bottom = Math.max(bottom, bounds(other).y + bounds(other).height + Layout.GAP);
				}
			}
			if (covers)
			{
				layout.moveTo(part, new Point(0, bottom));
			}
		}
		layout.setShown(part, shown);
		arrange(null);
	}

	/** Paints the red alert background behind a part. */
	void setLit(Part part, boolean lit)
	{
		items.get(part).lit = lit;
		repaint();
	}

	void setArranging(boolean arranging)
	{
		this.arranging = arranging;
		dragged = null;
		refresh();
	}

	boolean isArranging()
	{
		return arranging;
	}

	/** Whether there's a reason to show the window: something to see, or everything is off and needs turning on. */
	boolean isWorthShowing()
	{
		return arranging || items.keySet().stream().anyMatch(this::isVisible)
			|| items.keySet().stream().noneMatch(layout::isShown);
	}

	Dimension baseSize()
	{
		return new Dimension(baseSize);
	}

	/** The top strip of a part, in the canvas's coordinates. */
	Rectangle heading(Part part, int height)
	{
		Rectangle bounds = items.get(part).content.getBounds();
		return new Rectangle(bounds.x, bounds.y, bounds.width, (int) Math.round(height * scale(part)));
	}

	/** How many pixels one unit of a part takes up. */
	double scale(Part part)
	{
		return items.get(part).content.getWidth() / (double) items.get(part).size.width;
	}

	/** Passes a click to the part it's on, in that part's own coordinates. */
	void clicked(Point at)
	{
		Part part = partAt(at);
		if (part != null && !arranging)
		{
			Point corner = items.get(part).content.getLocation();
			items.get(part).onClicked.accept(new Point(at.x - corner.x, at.y - corner.y));
		}
	}

	private void arrange(Part fixed)
	{
		// While parts are still being added, settling would shift the ones that are here into the gaps
		if (items.size() == Part.values().length)
		{
			layout.settle(fixed, sizes());
		}
		refresh();
	}

	private Map<Part, Dimension> sizes()
	{
		Map<Part, Dimension> sizes = new EnumMap<>(Part.class);
		items.forEach((part, item) -> sizes.put(part, item.size));
		return sizes;
	}

	private boolean isVisible(Part part)
	{
		return layout.isShown(part) && (arranging || items.get(part).available);
	}

	private Rectangle bounds(Part part)
	{
		return layout.bounds(part, items.get(part).size);
	}

	/** Works out the size again from what's visible. */
	private void refresh()
	{
		Rectangle all = null;
		for (Map.Entry<Part, Item> entry : items.entrySet())
		{
			boolean visible = isVisible(entry.getKey());
			entry.getValue().content.setVisible(visible);
			if (visible)
			{
				Rectangle bounds = bounds(entry.getKey());
				all = all == null ? bounds : all.union(bounds);
			}
		}
		if (all == null)
		{
			all = new Rectangle(0, 0, MIN_WIDTH, HINT_HEIGHT);
		}
		origin = all.getLocation();
		int margin = arranging ? ARRANGE_MARGIN : 0;
		baseSize = new Dimension(Math.max(MIN_WIDTH, all.width + margin), all.height + margin);
		revalidate();
		repaint();
	}

	private double scale()
	{
		return getWidth() / (double) baseSize.width;
	}

	private Rectangle onScreen(Rectangle bounds)
	{
		double scale = scale();
		return new Rectangle((int) Math.round((bounds.x - origin.x) * scale), (int) Math.round((bounds.y - origin.y) * scale),
			(int) Math.round(bounds.width * scale), (int) Math.round(bounds.height * scale));
	}

	private Part partAt(Point at)
	{
		if (dragged != null)
		{
			return dragged;
		}
		return items.keySet().stream()
			.filter(part -> isVisible(part) && onScreen(bounds(part)).contains(at)).findFirst().orElse(null);
	}

	private boolean isOnGrip(Part part, Point at)
	{
		Rectangle bounds = onScreen(bounds(part));
		int grip = (int) Math.round(GRIP * scale());
		return at.x >= bounds.x + bounds.width - grip && at.y >= bounds.y + bounds.height - grip;
	}

	@Override
	public boolean press(Point at)
	{
		Part part = arranging ? partAt(at) : null;
		if (part == null)
		{
			return false;
		}
		dragged = part;
		pressedAt = at;
		startBounds = bounds(part);
		startScale = layout.scale(part);
		resizing = isOnGrip(part, at);
		setComponentZOrder(items.get(part).content, 0);
		return true;
	}

	@Override
	public void drag(Point at)
	{
		if (dragged == null)
		{
			return;
		}
		int dx = (int) Math.round((at.x - pressedAt.x) / scale());
		int dy = (int) Math.round((at.y - pressedAt.y) / scale());
		if (resizing)
		{
			layout.setScale(dragged, startScale * (startBounds.width + dx) / startBounds.width);
		}
		else
		{
			// Keep a corner inside so it can't be lost
			int x = Math.max(origin.x, Math.min(origin.x + baseSize.width - GRIP, startBounds.x + dx));
			int y = Math.max(origin.y, Math.min(origin.y + baseSize.height - GRIP, startBounds.y + dy));
			layout.moveTo(dragged, layout.snap(dragged, new Point(x, y), sizes()));
		}
		doLayout();
		repaint();
	}

	@Override
	public void release()
	{
		if (dragged != null)
		{
			Part part = dragged;
			dragged = null;
			arrange(part);
			onArranged.run();
		}
	}

	@Override
	public int cursor(Point at)
	{
		Part part = arranging ? partAt(at) : null;
		return part != null && isOnGrip(part, at) ? Cursor.SE_RESIZE_CURSOR : Cursor.MOVE_CURSOR;
	}

	@Override
	public void doLayout()
	{
		items.forEach((part, item) -> item.content.setBounds(onScreen(bounds(part))));
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.scale(scale(), scale());
			items.forEach((part, item) ->
			{
				if (item.lit && isVisible(part))
				{
					Rectangle bounds = bounds(part);
					GameFrame.paintAlert(g, skin, new Rectangle(bounds.x - origin.x, bounds.y - origin.y,
						bounds.width, bounds.height));
				}
			});
			if (items.keySet().stream().noneMatch(layout::isShown))
			{
				GameSkin.drawText(g, "Nothing is shown.", FontManager.getRunescapeFont(), ColorScheme.LIGHT_GRAY_COLOR, 6, 16);
				GameSkin.drawText(g, "Use the menu above.", FontManager.getRunescapeFont(), ColorScheme.LIGHT_GRAY_COLOR, 6, 32);
			}
		}
		finally
		{
			g.dispose();
		}
	}

	@Override
	protected void paintChildren(Graphics graphics)
	{
		super.paintChildren(graphics);
		if (!arranging)
		{
			return;
		}
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.scale(scale(), scale());
			for (Part part : items.keySet())
			{
				if (part != dragged && isVisible(part))
				{
					paintHandles(g, part);
				}
			}
			if (dragged != null)
			{
				paintHandles(g, dragged);
			}
		}
		finally
		{
			g.dispose();
		}
	}

	private void paintHandles(Graphics2D g, Part part)
	{
		Rectangle bounds = bounds(part);
		bounds.translate(-origin.x, -origin.y);
		g.setColor(SHADE);
		g.fill(bounds);
		g.setColor(part == dragged ? GameSkin.YELLOW : GameSkin.ORANGE);
		g.drawRect(bounds.x, bounds.y, bounds.width - 1, bounds.height - 1);
		int right = bounds.x + bounds.width - 3;
		int bottom = bounds.y + bounds.height - 3;
		for (int length = 3; length <= GRIP - 3; length += 4)
		{
			g.drawLine(right - length, bottom, right, bottom - length);
		}
		FontMetrics metrics = g.getFontMetrics(FontManager.getRunescapeBoldFont());
		GameSkin.drawText(g, part.toString(), FontManager.getRunescapeBoldFont(), Color.WHITE,
			bounds.x + (bounds.width - metrics.stringWidth(part.toString())) / 2,
			bounds.y + (bounds.height - metrics.getHeight()) / 2 + metrics.getAscent());
	}
}
