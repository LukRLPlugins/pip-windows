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

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

/** Where each part sits, how much room it has and whether it's shown. Unscaled, and free of Swing so it can be unit tested. */
final class Layout
{
	static final int GAP = 4;
	private static final int SNAP = 7;
	/** How wide to let the window get by itself as accounts are added. */
	private static final int WIDEST = 860;
	private static final double MIN_OLD_SCALE = 0.5;
	private static final double MAX_OLD_SCALE = 3;

	private static final class Slot
	{
		private int x;
		private int y;
		/** 0 until the part's usual size is known. */
		private int width;
		private int height;
		/** How much bigger than usual to start, from a layout saved when parts were zoomed. */
		private double oldScale = 1;
		private boolean shown;
		/** Whether its account isn't here right now. Its place is remembered, but others can use the room. */
		private boolean away;
		/** Whether it still needs a place, because the layout was saved without it. */
		private boolean unplaced;
	}

	private final Map<Part, Slot> slots = new TreeMap<>();

	Layout()
	{
		for (Part part : Part.OWN)
		{
			Slot slot = new Slot();
			slot.y = part.getKind().defaultTop;
			slot.shown = part.getKind().shownAtFirst;
			slots.put(part, slot);
		}
	}

	/** Reads a saved layout. Anything missing or unreadable keeps its default. */
	static Layout load(String saved)
	{
		return load(saved, null);
	}

	/**
	 * Reads a layout shared between clients, where every part is saved under its character's name.
	 *
	 * @param ownName this client's character, whose parts get a new place if they weren't saved. Null for a layout that
	 *     isn't shared
	 */
	static Layout load(String saved, String ownName)
	{
		Layout layout = new Layout();
		if (ownName != null)
		{
			layout.slots.values().forEach(slot -> slot.unplaced = true);
		}
		return layout.read(saved, ownName, (slot, fields) ->
		{
			slot.width = Integer.parseInt(fields[3]);
			slot.height = Integer.parseInt(fields[4]);
			slot.shown = Boolean.parseBoolean(fields[5]);
		});
	}

	/** Reads a layout from the first release, where parts were zoomed instead of given more room. */
	static Layout loadOld(String saved)
	{
		return new Layout().read(saved, null, (slot, fields) ->
		{
			slot.oldScale = Math.max(MIN_OLD_SCALE, Math.min(MAX_OLD_SCALE, Double.parseDouble(fields[3])));
			slot.shown = Boolean.parseBoolean(fields[4]);
		});
	}

	private Layout read(String saved, String ownName, BiConsumer<Slot, String[]> rest)
	{
		for (String entry : saved == null ? new String[0] : saved.split(";"))
		{
			String[] fields = entry.split(",");
			try
			{
				Slot slot = new Slot();
				slot.x = Integer.parseInt(fields[1]);
				slot.y = Integer.parseInt(fields[2]);
				rest.accept(slot, fields);
				Part part = Part.parse(fields[0], ownName);
				slot.away = !part.isOwn();
				slots.put(part, slot);
			}
			catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e)
			{
				// Keep the default
			}
		}
		return this;
	}

	String save()
	{
		return save(null);
	}

	/** @param ownName as in {@link #load(String, String)} */
	String save(String ownName)
	{
		return slots.entrySet().stream()
			.filter(entry -> entry.getKey().save(ownName) != null && !entry.getValue().unplaced)
			.map(entry -> entry.getKey().save(ownName) + "," + entry.getValue().x + "," + entry.getValue().y + ","
				+ entry.getValue().width + "," + entry.getValue().height + "," + entry.getValue().shown)
			.collect(Collectors.joining(";"));
	}

	void setAway(Part part, boolean away)
	{
		Slot slot = slots.get(part);
		if (slot != null)
		{
			slot.away = away;
		}
	}

	boolean isAway(Part part)
	{
		return slots.get(part).away;
	}

	/**
	 * Finds a place for a part that has none: a skill watch goes under its account's inventory, and anything else beside
	 * what's already there, or below it once that gets wide.
	 */
	void place(Part part, Dimension usual)
	{
		Slot slot = slots.get(part);
		if (slot != null && !slot.unplaced)
		{
			return;
		}
		if (slot == null)
		{
			slot = new Slot();
			// Someone who doesn't want their own one probably doesn't want this one either
			slot.shown = isShown(Part.of(part.getKind(), ""));
			slot.unplaced = true;
			slots.put(part, slot);
		}
		Rectangle all = null;
		for (Part other : shown())
		{
			all = all == null ? bounds(other) : all.union(bounds(other));
		}
		Slot above = slots.get(Part.of(Part.Kind.INVENTORY, part.getAccount()));
		if (part.getKind() == Part.Kind.SKILL && above != null && above.shown && !above.unplaced)
		{
			slot.x = above.x;
			slot.y = above.y + above.height + GAP;
		}
		else if (all == null)
		{
			slot.x = 0;
			slot.y = 0;
		}
		else if (all.x + all.width + GAP + usual.width <= WIDEST)
		{
			slot.x = all.x + all.width + GAP;
			slot.y = 0;
		}
		else
		{
			slot.x = 0;
			slot.y = all.y + all.height + GAP;
		}
		slot.width = usual.width;
		slot.height = usual.height;
		slot.unplaced = false;
	}

	/** Gives a part its usual size if it has none yet, and at least its smallest. */
	void fill(Part part, Dimension usual, Dimension min)
	{
		Slot slot = slots.get(part);
		if (slot.width <= 0 || slot.height <= 0)
		{
			Dimension size = WindowGeometry.scaled(usual, slot.oldScale);
			slot.width = size.width;
			slot.height = size.height;
		}
		slot.width = Math.max(slot.width, min.width);
		slot.height = Math.max(slot.height, min.height);
	}

	boolean isShown(Part part)
	{
		return slots.get(part).shown;
	}

	void setShown(Part part, boolean shown)
	{
		slots.get(part).shown = shown;
	}

	void moveTo(Part part, Point at)
	{
		slots.get(part).x = at.x;
		slots.get(part).y = at.y;
	}

	Rectangle bounds(Part part)
	{
		Slot slot = slots.get(part);
		return new Rectangle(slot.x, slot.y, slot.width, slot.height);
	}

	void setBounds(Part part, Rectangle bounds)
	{
		moveTo(part, bounds.getLocation());
		slots.get(part).width = bounds.width;
		slots.get(part).height = bounds.height;
	}

	/** Lines a dragged part up with the canvas edge or the edges of other parts, if it's close to one. */
	Point snap(Part dragged, Point at)
	{
		Rectangle own = bounds(dragged);
		List<Integer> lefts = new ArrayList<>();
		List<Integer> tops = new ArrayList<>();
		lefts.add(0);
		tops.add(0);
		for (Part part : shown())
		{
			if (part != dragged)
			{
				Rectangle other = bounds(part);
				lefts.add(other.x);
				lefts.add(other.x + other.width + GAP);
				lefts.add(other.x + other.width - own.width);
				lefts.add(other.x - GAP - own.width);
				tops.add(other.y);
				tops.add(other.y + other.height + GAP);
				tops.add(other.y + other.height - own.height);
				tops.add(other.y - GAP - own.height);
			}
		}
		return new Point(nearest(at.x, lefts), nearest(at.y, tops));
	}

	private static int nearest(int value, List<Integer> candidates)
	{
		int best = value;
		int distance = SNAP + 1;
		for (int candidate : candidates)
		{
			if (Math.abs(candidate - value) < distance)
			{
				distance = Math.abs(candidate - value);
				best = candidate;
			}
		}
		return best;
	}

	/**
	 * Moves parts right or down, whichever is shorter, until none overlap, then removes empty space from the top
	 * and left.
	 *
	 * @param fixed the part that others make room for, or null to favour the ones nearest the top
	 */
	void settle(Part fixed)
	{
		List<Part> waiting = shown();
		waiting.sort(Comparator.comparing((Part part) -> part != fixed)
			.thenComparing(part -> slots.get(part).y).thenComparing(part -> slots.get(part).x));
		List<Rectangle> placed = new ArrayList<>();
		for (Part part : waiting)
		{
			Rectangle bounds = bounds(part);
			Rectangle blocker = blocker(bounds, placed);
			// Each step moves the part past something, and only ever right or down, so this ends
			while (blocker != null)
			{
				int right = blocker.x + blocker.width + GAP - bounds.x;
				int down = blocker.y + blocker.height + GAP - bounds.y;
				if (right < down)
				{
					bounds.x += right;
				}
				else
				{
					bounds.y += down;
				}
				blocker = blocker(bounds, placed);
			}
			placed.add(bounds);
			moveTo(part, bounds.getLocation());
		}

		int left = placed.stream().mapToInt(bounds -> bounds.x).min().orElse(0);
		int top = placed.stream().mapToInt(bounds -> bounds.y).min().orElse(0);
		slots.forEach((part, slot) ->
		{
			// Accounts that aren't here move too, so they come back to the same place beside the others
			if (slot.away || waiting.contains(part))
			{
				slot.x -= left;
				slot.y -= top;
			}
		});
	}

	private static Rectangle blocker(Rectangle bounds, List<Rectangle> placed)
	{
		return placed.stream().filter(bounds::intersects).findFirst().orElse(null);
	}

	private List<Part> shown()
	{
		return slots.keySet().stream().filter(part -> isShown(part) && !slots.get(part).away && !slots.get(part).unplaced)
			.collect(Collectors.toList());
	}
}
