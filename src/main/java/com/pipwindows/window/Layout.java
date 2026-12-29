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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

/** Where each part sits, how much room it has and whether it's shown. Unscaled, and free of Swing so it can be unit tested. */
final class Layout
{
	static final int GAP = 4;
	private static final int SNAP = 7;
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
	}

	private final Map<Part, Slot> slots = new EnumMap<>(Part.class);

	Layout()
	{
		for (Part part : Part.values())
		{
			Slot slot = new Slot();
			slot.x = part.defaultLeft;
			slot.y = part.defaultTop;
			slot.shown = part.shownAtFirst;
			slots.put(part, slot);
		}
	}

	/** Reads a saved layout. Anything missing or unreadable keeps its default. */
	static Layout load(String saved)
	{
		return load(saved, (slot, fields) ->
		{
			slot.width = Integer.parseInt(fields[3]);
			slot.height = Integer.parseInt(fields[4]);
			slot.shown = Boolean.parseBoolean(fields[5]);
		});
	}

	/** Reads a layout from the first release, where parts were zoomed instead of given more room. */
	static Layout loadOld(String saved)
	{
		return load(saved, (slot, fields) ->
		{
			slot.oldScale = Math.max(MIN_OLD_SCALE, Math.min(MAX_OLD_SCALE, Double.parseDouble(fields[3])));
			slot.shown = Boolean.parseBoolean(fields[4]);
		});
	}

	private static Layout load(String saved, BiConsumer<Slot, String[]> rest)
	{
		Layout layout = new Layout();
		for (String entry : saved == null ? new String[0] : saved.split(";"))
		{
			String[] fields = entry.split(",");
			try
			{
				Slot slot = new Slot();
				slot.x = Integer.parseInt(fields[1]);
				slot.y = Integer.parseInt(fields[2]);
				rest.accept(slot, fields);
				layout.slots.put(Part.valueOf(fields[0]), slot);
			}
			catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e)
			{
				// Keep the default
			}
		}
		return layout;
	}

	String save()
	{
		return slots.entrySet().stream()
			.map(entry -> entry.getKey().name() + "," + entry.getValue().x + "," + entry.getValue().y + ","
				+ entry.getValue().width + "," + entry.getValue().height + "," + entry.getValue().shown)
			.collect(Collectors.joining(";"));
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
		for (Part part : waiting)
		{
			slots.get(part).x -= left;
			slots.get(part).y -= top;
		}
	}

	private static Rectangle blocker(Rectangle bounds, List<Rectangle> placed)
	{
		return placed.stream().filter(bounds::intersects).findFirst().orElse(null);
	}

	private List<Part> shown()
	{
		return slots.keySet().stream().filter(this::isShown).collect(Collectors.toList());
	}
}
