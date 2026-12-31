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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import javax.swing.JComponent;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * Holds the parts. In edit mode they can be moved and resized. Otherwise only the window's own edges can be dragged, and
 * nothing is drawn to show it. Use on the Swing thread only.
 */
class Canvas extends JComponent implements PipWindow.DragHandler
{
	static final int MIN_WIDTH = 148;
	private static final int HINT_HEIGHT = 40;
	/** Room to drop parts to the right of and below the others. */
	private static final int EDIT_MARGIN = 70;
	private static final int GRIP = 14;
	/** How far either side of an edge it can be grabbed. */
	private static final int REACH = 2;
	private static final int EDGE_WIDTH = 2;
	private static final int NAME_HEIGHT = 16;
	private static final Color SHADE = new Color(0, 0, 0, 110);
	private static final int CROSS = 12;
	private static final int CROSS_MARGIN = 4;
	private static final int BUTTON_HEIGHT = 18;
	private static final int BUTTON_PADDING = 6;
	private static final int BUTTON_GAP = 4;

	/** A button under the parts, in edit mode. */
	private static final class Button
	{
		private final String label;
		private final Runnable onClicked;
		/** Below what's visible, unscaled. */
		private final Rectangle bounds = new Rectangle();

		private Button(String label, Runnable onClicked)
		{
			this.label = label;
			this.onClicked = onClicked;
		}
	}

	private static final class Item
	{
		private PartPanel content;
		private Dimension usual;
		private Dimension min;
		/** Whose it is, to write above it. Empty for no name. */
		private String name = "";
		private boolean available = true;
		private boolean lit;
		private Consumer<Point> onClicked;

		private int nameHeight()
		{
			return name.isEmpty() ? 0 : NAME_HEIGHT;
		}

		private Dimension withName(Dimension size)
		{
			return new Dimension(size.width, size.height + nameHeight());
		}
	}

	private final GameSkin skin;
	private final Runnable onResizing;
	private final Runnable onArranged;
	private final Map<Part, Item> items = new TreeMap<>();
	private Layout layout = new Layout();
	private boolean editing;
	/** Whether to leave out this client's own account, because it's logged out while others are shown. */
	private boolean ownAway;
	/** The name for this client's own parts, or null for none. */
	private String ownName;
	/** The account in another client whose chat is shown, or empty for this client's own. */
	private String chatFrom = "";
	private Dimension baseSize = new Dimension(MIN_WIDTH, HINT_HEIGHT);
	/** The top left of what's visible, which isn't 0, 0 while a part there is waiting to appear. */
	private Point origin = new Point();

	private Part dragged;
	private Point startedAt;
	/** The edge under the pointer or being dragged, or null. */
	private EdgeDrag edge;
	private boolean resizing;

	private Consumer<Part> onHidden = part -> { };
	private final List<Button> buttons = new ArrayList<>();
	private int trayHeight;

	/**
	 * @param onResizing called as the user drags an edge, when the window should follow
	 * @param onArranged called when the user finishes moving or resizing a part
	 */
	Canvas(GameSkin skin, Runnable onResizing, Runnable onArranged)
	{
		this.skin = skin;
		this.onResizing = onResizing;
		this.onArranged = onArranged;
	}

	void add(Part part, PartPanel content, Dimension usual, Dimension min, Consumer<Point> onClicked)
	{
		Item item = new Item();
		item.content = content;
		item.usual = usual;
		item.min = min;
		item.onClicked = onClicked;
		item.name = part.getAccount();
		items.put(part, item);
		add(content);
		arrange(null);
	}

	/** Takes out a part whose account has gone. Its place is remembered. */
	void remove(Part part)
	{
		Item item = items.remove(part);
		if (item != null)
		{
			remove(item.content);
			layout.setAway(part, true);
			if (part == dragged || resizing)
			{
				stopDragging();
			}
			refresh();
		}
	}

	/**
	 * Sets the name to write above this client's own parts. The layout should be set afterwards.
	 *
	 * @param name empty while logged out, or null when accounts aren't combined and need no names
	 */
	void setOwnName(String name)
	{
		ownName = name;
		ownAway = name != null && name.isEmpty();
		nameOwnParts();
	}

	/** Sets which other account's chat is shown, to write above it. Empty for this client's own. */
	void setChatFrom(String account)
	{
		if (!chatFrom.equals(account))
		{
			chatFrom = account;
			nameOwnParts();
			arrange(null);
		}
	}

	private void nameOwnParts()
	{
		items.forEach((part, item) ->
		{
			if (part.isOwn())
			{
				item.name = isFromOther(part) ? chatFrom : ownName == null ? "" : ownName;
			}
		});
	}

	/** Whether this client's own part is showing another account. */
	private boolean isFromOther(Part part)
	{
		return part.equals(Part.CHAT) && !chatFrom.isEmpty();
	}

	/** The accounts from other clients that have parts here. */
	Set<String> otherAccounts()
	{
		Set<String> accounts = new TreeSet<>();
		items.keySet().stream().filter(part -> !part.isOwn()).forEach(part -> accounts.add(part.getAccount()));
		return accounts;
	}

	Set<Part> parts()
	{
		return new TreeSet<>(items.keySet());
	}

	Layout currentLayout()
	{
		return layout;
	}

	void setLayout(Layout layout)
	{
		this.layout = layout;
		stopDragging();
		arrange(null);
	}

	/**
	 * Changes a part's usual size, and makes it that size.
	 *
	 * @return whether it's different from before
	 */
	boolean setUsualSize(Part part, Dimension usual, Dimension min)
	{
		Item item = items.get(part);
		if (item.usual.equals(usual))
		{
			return false;
		}
		item.usual = usual;
		item.min = min;
		layout.setBounds(part, new Rectangle(layout.bounds(part).getLocation(), item.withName(usual)));
		arrange(null);
		return true;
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
			Rectangle bounds = layout.bounds(part);
			int bottom = 0;
			boolean covers = false;
			for (Part other : items.keySet())
			{
				if (other != part && layout.isShown(other))
				{
					Rectangle taken = layout.bounds(other);
					covers |= taken.intersects(bounds);
					bottom = Math.max(bottom, taken.y + taken.height + Layout.GAP);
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

	void setEditing(boolean editing)
	{
		this.editing = editing;
		stopDragging();
		refresh();
	}

	/** Sets what to call when the user clicks a part's cross. */
	void setOnHidden(Consumer<Part> onHidden)
	{
		this.onHidden = onHidden;
	}

	/** Takes all the buttons out from under the parts, to add them again. */
	void clearButtons()
	{
		buttons.clear();
		refresh();
	}

	/** Adds a button under the parts, for edit mode. */
	void addButton(String label, Runnable onClicked)
	{
		buttons.add(new Button(label, onClicked));
		refresh();
	}

	/** Where a button is, in the canvas's coordinates. */
	Rectangle buttonBounds(String label)
	{
		return buttons.stream().filter(button -> button.label.equals(label)).findFirst()
			.map(button -> scaled(button.bounds)).orElseGet(Rectangle::new);
	}

	boolean isEditing()
	{
		return editing;
	}

	/** Whether there's a reason to show the window: something to see, or everything is off and needs turning on. */
	boolean isWorthShowing()
	{
		return editing || items.keySet().stream().anyMatch(this::isVisible)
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
		return new Rectangle(bounds.x, bounds.y, bounds.width, (int) Math.round(height * scale()));
	}

	/** Passes a click to the part it's on, in that part's own coordinates. */
	void clicked(Point at)
	{
		if (editing)
		{
			Part crossed = crossAt(at);
			Button button = buttonAt(at);
			if (crossed != null)
			{
				onHidden.accept(crossed);
			}
			else if (button != null)
			{
				button.onClicked.run();
			}
			return;
		}
		Part part = partAt(at);
		if (part != null)
		{
			Point corner = items.get(part).content.getLocation();
			items.get(part).onClicked.accept(new Point(at.x - corner.x, at.y - corner.y));
		}
	}

	private void arrange(Part fixed)
	{
		// While parts are still being added, settling would shift the ones that are here into the gaps
		if (items.keySet().containsAll(Part.OWN))
		{
			items.forEach((part, item) ->
			{
				layout.place(part, item.withName(item.usual));
				layout.setAway(part, part.isOwn() && ownAway && !isFromOther(part));
				layout.fill(part, item.withName(item.usual), item.withName(item.min));
			});
			layout.settle(fixed);
		}
		refresh();
	}

	private boolean isVisible(Part part)
	{
		return layout.isShown(part) && !layout.isAway(part) && (editing || items.get(part).available);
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
				Rectangle bounds = layout.bounds(entry.getKey());
				all = all == null ? bounds : all.union(bounds);
			}
		}
		if (all == null)
		{
			all = new Rectangle(0, 0, MIN_WIDTH, HINT_HEIGHT);
		}
		origin = all.getLocation();
		int margin = editing ? EDIT_MARGIN : 0;
		int width = Math.max(MIN_WIDTH, all.width + margin);
		trayHeight = editing ? placeButtons(width, all.height + margin) : 0;
		baseSize = new Dimension(width, all.height + margin + trayHeight);
		revalidate();
		repaint();
	}

	/**
	 * Lines the buttons up in rows.
	 *
	 * @return how much height they take
	 */
	private int placeButtons(int width, int top)
	{
		FontMetrics metrics = getFontMetrics(FontManager.getRunescapeSmallFont());
		int x = 0;
		int y = 0;
		for (Button button : buttons)
		{
			int wide = Math.min(width, metrics.stringWidth(button.label) + BUTTON_PADDING * 2);
			if (x > 0 && x + wide > width)
			{
				x = 0;
				y += BUTTON_HEIGHT + BUTTON_GAP;
			}
			button.bounds.setBounds(x, top + y, wide, BUTTON_HEIGHT);
			x += wide + BUTTON_GAP;
		}
		return buttons.isEmpty() ? 0 : y + BUTTON_HEIGHT;
	}

	/** The cross that hides a part, in the same units as the layout. */
	private Rectangle cross(Part part)
	{
		Rectangle bounds = layout.bounds(part);
		return new Rectangle(bounds.x + bounds.width - CROSS_MARGIN - CROSS, bounds.y + CROSS_MARGIN, CROSS, CROSS);
	}

	private Part crossAt(Point at)
	{
		Part part = editing && dragged == null ? partAt(at) : null;
		return part != null && onScreen(cross(part)).contains(at) ? part : null;
	}

	private Button buttonAt(Point at)
	{
		return !editing ? null
			: buttons.stream().filter(button -> scaled(button.bounds).contains(at)).findFirst().orElse(null);
	}

	/** How many pixels one unit takes up. */
	double scale()
	{
		return getWidth() / (double) baseSize.width;
	}

	private Rectangle onScreen(Rectangle bounds)
	{
		return scaled(new Rectangle(bounds.x - origin.x, bounds.y - origin.y, bounds.width, bounds.height));
	}

	private Rectangle scaled(Rectangle bounds)
	{
		double scale = scale();
		return new Rectangle((int) Math.round(bounds.x * scale), (int) Math.round(bounds.y * scale),
			(int) Math.round(bounds.width * scale), (int) Math.round(bounds.height * scale));
	}

	/** The part at a point, or null. */
	Part partAt(Point at)
	{
		if (dragged != null)
		{
			return dragged;
		}
		return items.keySet().stream()
			.filter(part -> isVisible(part) && onScreen(layout.bounds(part)).contains(at)).findFirst().orElse(null);
	}

	private boolean isOnGrip(Part part, Point at)
	{
		Rectangle bounds = onScreen(layout.bounds(part));
		int grip = (int) Math.round(GRIP * scale());
		return at.x >= bounds.x + bounds.width - grip && at.y >= bounds.y + bounds.height - grip;
	}

	/** The edge or corner at a point, or null: a part's in edit mode, otherwise the window's, which is around the title too. */
	private EdgeDrag edgeAt(Point at)
	{
		Map<Part, Rectangle> parts = new TreeMap<>();
		Map<Part, Dimension> mins = new TreeMap<>();
		Rectangle all = null;
		for (Part part : items.keySet())
		{
			if (isVisible(part))
			{
				Rectangle bounds = layout.bounds(part);
				parts.put(part, bounds);
				mins.put(part, items.get(part).withName(items.get(part).min));
				all = all == null ? bounds : all.union(bounds);
			}
		}
		if (all == null)
		{
			return null;
		}
		int x = origin.x + (int) Math.floor(at.x / scale());
		int y = origin.y + (int) Math.floor(at.y / scale());
		EdgeDrag.Edge across = null;
		EdgeDrag.Edge down = null;
		if (!editing)
		{
			int left = x - origin.x;
			int right = origin.x + baseSize.width - 1 - x;
			int top = y - origin.y + GameFrame.TITLE_HEIGHT;
			int bottom = origin.y + baseSize.height - 1 - y;
			boolean corner = right < GRIP && bottom < GRIP;
			boolean onSide = corner || left < REACH || right < REACH;
			boolean onEnd = corner || top < REACH || bottom < REACH;
			if (onSide || onEnd)
			{
				// Near a corner, either edge is enough to drag both
				int sideReach = onEnd ? GRIP : REACH;
				int endReach = onSide ? GRIP : REACH;
				across = right < sideReach ? EdgeDrag.Edge.high(all.x + all.width, true)
					: left < sideReach ? EdgeDrag.Edge.low(all.x, true) : null;
				down = bottom < endReach ? EdgeDrag.Edge.high(all.y + all.height, true)
					: top < endReach ? EdgeDrag.Edge.low(all.y, true) : null;
				return new EdgeDrag(parts, mins, across, down);
			}
			return null;
		}
		Part grip = partAt(at);
		if (grip != null && isOnGrip(grip, at))
		{
			across = EdgeDrag.Edge.high(parts.get(grip).x + parts.get(grip).width, false);
			down = EdgeDrag.Edge.high(parts.get(grip).y + parts.get(grip).height, false);
			return new EdgeDrag(parts, mins, across, down);
		}
		for (Rectangle part : parts.values())
		{
			// A little past the part's ends too, so its corners can be grabbed
			if (y >= part.y - REACH && y < part.y + part.height + REACH)
			{
				across = across != null ? across : innerEdge(x, part.x, part.width,
					parts.values().stream().filter(other -> other.y < part.y + part.height && part.y < other.y + other.height)
						.mapToInt(other -> other.x + other.width));
			}
			if (x >= part.x - REACH && x < part.x + part.width + REACH)
			{
				down = down != null ? down : innerEdge(y, part.y, part.height,
					parts.values().stream().filter(other -> other.x < part.x + part.width && part.x < other.x + other.width)
						.mapToInt(other -> other.y + other.height));
			}
		}
		return across == null && down == null ? null : new EdgeDrag(parts, mins, across, down);
	}

	/**
	 * The edge of a part at a position, or null. Where two parts meet it's always the end of the first one.
	 *
	 * @param ends where the parts beside this one end
	 */
	private static EdgeDrag.Edge innerEdge(int at, int start, int length, IntStream ends)
	{
		int end = start + length;
		if (at >= end - REACH && at < end + REACH)
		{
			return EdgeDrag.Edge.high(end, false);
		}
		if (at >= start - REACH && at < start + REACH)
		{
			OptionalInt before = ends.filter(other -> other <= start && start - other <= Layout.GAP).max();
			return before.isPresent() ? EdgeDrag.Edge.high(before.getAsInt(), false) : EdgeDrag.Edge.low(start, false);
		}
		return null;
	}

	private void stopDragging()
	{
		dragged = null;
		edge = null;
		resizing = false;
	}

	/** Whether the window's right side should stay where it is while an edge is dragged, because the left one is moving. */
	boolean isLeftMoving()
	{
		return resizing && edge.across != null && edge.across.low;
	}

	/** Like {@link #isLeftMoving()}, for the top. */
	boolean isTopMoving()
	{
		return resizing && edge.down != null && edge.down.low;
	}

	@Override
	public boolean press(Point at)
	{
		if (crossAt(at) != null || buttonAt(at) != null)
		{
			// Handled as a click
			return false;
		}
		edge = edgeAt(at);
		resizing = edge != null;
		if (resizing)
		{
			return true;
		}
		Part part = editing ? partAt(at) : null;
		if (part == null)
		{
			return false;
		}
		dragged = part;
		startedAt = layout.bounds(part).getLocation();
		setComponentZOrder(items.get(part).content, 0);
		return true;
	}

	@Override
	public void drag(int pixelsX, int pixelsY)
	{
		int dx = (int) Math.round(pixelsX / scale());
		int dy = (int) Math.round(pixelsY / scale());
		if (resizing)
		{
			edge.moved(dx, dy).forEach(layout::setBounds);
			refresh();
			onResizing.run();
		}
		else if (dragged != null)
		{
			// Keep a corner inside so it can't be lost
			int x = Math.max(origin.x, Math.min(origin.x + baseSize.width - GRIP, startedAt.x + dx));
			int y = Math.max(origin.y, Math.min(origin.y + baseSize.height - trayHeight - GRIP, startedAt.y + dy));
			layout.moveTo(dragged, layout.snap(dragged, new Point(x, y)));
			doLayout();
			repaint();
		}
	}

	@Override
	public void release()
	{
		if (dragged != null || resizing)
		{
			Part part = dragged;
			stopDragging();
			arrange(part);
			onArranged.run();
		}
	}

	@Override
	public int hover(Point at)
	{
		if (crossAt(at) != null || buttonAt(at) != null)
		{
			edge = null;
			repaint();
			return Cursor.HAND_CURSOR;
		}
		edge = edgeAt(at);
		repaint();
		return edge != null ? edge.cursor() : Cursor.MOVE_CURSOR;
	}

	@Override
	public void leave()
	{
		if (!resizing)
		{
			edge = null;
			repaint();
		}
	}

	@Override
	public void doLayout()
	{
		items.forEach((part, item) ->
		{
			Rectangle bounds = layout.bounds(part);
			bounds.y += item.nameHeight();
			bounds.height -= item.nameHeight();
			item.content.place(onScreen(bounds), scale());
		});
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
					Rectangle bounds = layout.bounds(part);
					GameFrame.paintAlert(g, skin, new Rectangle(bounds.x - origin.x, bounds.y - origin.y,
						bounds.width, bounds.height));
				}
				if (item.nameHeight() > 0 && isVisible(part))
				{
					paintName(g, item, layout.bounds(part));
				}
			});
			if (items.keySet().stream().noneMatch(layout::isShown))
			{
				GameSkin.drawText(g, "Nothing is shown.", FontManager.getRunescapeFont(), ColorScheme.LIGHT_GRAY_COLOR, 6, 16);
				GameSkin.drawText(g, editing ? "Add a part below." : "Click Edit to add.", FontManager.getRunescapeFont(), ColorScheme.LIGHT_GRAY_COLOR, 6, 32);
			}
		}
		finally
		{
			g.dispose();
		}
	}

	private void paintName(Graphics2D g, Item item, Rectangle bounds)
	{
		FontMetrics metrics = g.getFontMetrics(FontManager.getRunescapeBoldFont());
		GameSkin.drawText(g, item.name, FontManager.getRunescapeBoldFont(), item.lit ? Color.WHITE : GameSkin.ORANGE,
			bounds.x - origin.x + Math.max(0, (bounds.width - metrics.stringWidth(item.name)) / 2),
			bounds.y - origin.y + (NAME_HEIGHT - metrics.getHeight()) / 2 + metrics.getAscent());
	}

	@Override
	protected void paintChildren(Graphics graphics)
	{
		super.paintChildren(graphics);
		Graphics2D g = (Graphics2D) graphics.create();
		try
		{
			g.scale(scale(), scale());
			if (editing)
			{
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
				buttons.forEach(button -> paintButton(g, button));
				if (edge != null)
				{
					g.setColor(GameSkin.YELLOW);
					paintEdge(g, edge.across, true);
					paintEdge(g, edge.down, false);
				}
			}
		}
		finally
		{
			g.dispose();
		}
	}

	private static void paintButton(Graphics2D g, Button button)
	{
		Rectangle bounds = button.bounds;
		g.setColor(SHADE);
		g.fill(bounds);
		g.setColor(GameSkin.ORANGE);
		g.drawRect(bounds.x, bounds.y, bounds.width - 1, bounds.height - 1);
		FontMetrics metrics = g.getFontMetrics(FontManager.getRunescapeSmallFont());
		GameSkin.drawText(g, button.label, FontManager.getRunescapeSmallFont(), Color.WHITE, bounds.x + BUTTON_PADDING,
			bounds.y + (bounds.height - metrics.getHeight()) / 2 + metrics.getAscent());
	}

	/** Marks an edge that can be dragged. */
	private void paintEdge(Graphics2D g, EdgeDrag.Edge line, boolean horizontal)
	{
		if (line == null)
		{
			return;
		}
		Rectangle along = null;
		for (Part part : edge.resized(horizontal))
		{
			along = along == null ? layout.bounds(part) : along.union(layout.bounds(part));
		}
		if (along == null)
		{
			return;
		}
		along.translate(-origin.x, -origin.y);
		if (horizontal)
		{
			g.fillRect(line.low ? along.x : along.x + along.width - EDGE_WIDTH, along.y, EDGE_WIDTH, along.height);
		}
		else
		{
			g.fillRect(along.x, line.low ? along.y : along.y + along.height - EDGE_WIDTH, along.width, EDGE_WIDTH);
		}
	}

	private void paintHandles(Graphics2D g, Part part)
	{
		Rectangle bounds = layout.bounds(part);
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
		Rectangle cross = cross(part);
		int x = cross.x - origin.x;
		int y = cross.y - origin.y;
		g.setColor(SHADE);
		g.fillRect(x, y, CROSS, CROSS);
		g.setColor(GameSkin.RED);
		g.drawRect(x, y, CROSS - 1, CROSS - 1);
		g.drawLine(x + 3, y + 3, x + CROSS - 4, y + CROSS - 4);
		g.drawLine(x + 3, y + CROSS - 4, x + CROSS - 4, y + 3);
	}
}
