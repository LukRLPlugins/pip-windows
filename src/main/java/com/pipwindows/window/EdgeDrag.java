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

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Works out what happens to the parts when the user drags an edge, or a corner, which is two edges. Parts lined up
 * along the edge are resized together, and ones beyond it move out of the way. Free of Swing so it can be unit tested.
 */
final class EdgeDrag
{
	private static final int SNAP = 6;

	/** One edge. Left and top ones are worked out as if mirrored, so there's only one direction to think about. */
	static final class Edge
	{
		/** Whether it's a left or top edge. */
		final boolean low;
		/** Whether it's the edge of the whole window, which every part has to stay inside. */
		final boolean outer;
		/** Where it is, negated for a low edge. */
		private final int at;

		private Edge(boolean low, boolean outer, int position)
		{
			this.low = low;
			this.outer = outer;
			this.at = low ? -position : position;
		}

		static Edge low(int position, boolean outer)
		{
			return new Edge(true, outer, position);
		}

		static Edge high(int position, boolean outer)
		{
			return new Edge(false, outer, position);
		}
	}

	/** A part along one axis, mirrored for a low edge. */
	private static final class Span
	{
		private Part part;
		private int start;
		private int end;
		private int from;
		private int to;
		private int min;
		private int newStart;
		private int newEnd;

		private boolean isBeside(Span other)
		{
			return from < other.to && other.from < to;
		}
	}

	private final Map<Part, Rectangle> parts;
	private final Map<Part, Dimension> mins;
	/** The edges being dragged sideways and up or down. Either can be null, but not both. */
	final Edge across;
	final Edge down;

	EdgeDrag(Map<Part, Rectangle> parts, Map<Part, Dimension> mins, Edge across, Edge down)
	{
		this.parts = parts;
		this.mins = mins;
		this.across = across;
		this.down = down;
	}

	/** Where every part goes once the pointer has moved this far. */
	Map<Part, Rectangle> moved(int dx, int dy)
	{
		Map<Part, Rectangle> result = parts;
		if (across != null)
		{
			result = move(result, true, across, dx);
		}
		if (down != null)
		{
			result = move(result, false, down, dy);
		}
		return result;
	}

	/** The parts that are resized by an edge. */
	Set<Part> resized(boolean horizontal)
	{
		Edge edge = horizontal ? across : down;
		Set<Part> resized = EnumSet.noneOf(Part.class);
		if (edge != null)
		{
			spans(parts, horizontal, edge).stream().filter(span -> isOn(span, edge)).forEach(span -> resized.add(span.part));
		}
		return resized;
	}

	int cursor()
	{
		if (across == null)
		{
			return down.low ? Cursor.N_RESIZE_CURSOR : Cursor.S_RESIZE_CURSOR;
		}
		if (down == null)
		{
			return across.low ? Cursor.W_RESIZE_CURSOR : Cursor.E_RESIZE_CURSOR;
		}
		if (down.low)
		{
			return across.low ? Cursor.NW_RESIZE_CURSOR : Cursor.NE_RESIZE_CURSOR;
		}
		return across.low ? Cursor.SW_RESIZE_CURSOR : Cursor.SE_RESIZE_CURSOR;
	}

	private Map<Part, Rectangle> move(Map<Part, Rectangle> from, boolean horizontal, Edge edge, int distance)
	{
		List<Span> spans = spans(from, horizontal, edge);
		int target = edge.at + (edge.low ? -distance : distance);
		target = snap(target, spans, edge);
		for (Span span : spans)
		{
			if (edge.outer || isOn(span, edge))
			{
				target = Math.max(target, span.start + span.min);
			}
		}
		for (Span span : spans)
		{
			if (isOn(span, edge))
			{
				span.newEnd = target;
			}
			else if (edge.outer)
			{
				span.newEnd = Math.min(span.end, target);
			}
		}
		if (!edge.outer)
		{
			makeRoom(spans, edge);
		}

		Map<Part, Rectangle> result = new EnumMap<>(Part.class);
		for (Span span : spans)
		{
			int start = edge.low ? -span.newEnd : span.newStart;
			int length = span.newEnd - span.newStart;
			result.put(span.part, horizontal ? new Rectangle(start, span.from, length, span.to - span.from)
				: new Rectangle(span.from, start, span.to - span.from, length));
		}
		return result;
	}

	/** Moves the parts beyond the edge: ones resting against something follow it, and others only move if they're hit. */
	private static void makeRoom(List<Span> spans, Edge edge)
	{
		spans.sort(Comparator.comparingInt(span -> span.start));
		for (Span span : spans)
		{
			if (span.start < edge.at)
			{
				continue;
			}
			int touching = Integer.MIN_VALUE;
			int room = Integer.MIN_VALUE;
			for (Span other : spans)
			{
				if (other != span && other.end <= span.start && other.isBeside(span))
				{
					touching = Math.max(touching, other.end);
					room = Math.max(room, other.newEnd);
				}
			}
			if (room == Integer.MIN_VALUE)
			{
				continue;
			}
			boolean follows = span.start - touching <= Layout.GAP;
			int start = follows ? room + Layout.GAP : Math.max(span.start, room + Layout.GAP);
			span.newEnd = start + span.end - span.start;
			span.newStart = start;
		}
	}

	/** Lines the edge up with other parts' edges on the same side, if it's close to one. */
	private static int snap(int target, List<Span> spans, Edge edge)
	{
		int best = target;
		int distance = SNAP + 1;
		for (Span span : spans)
		{
			boolean beyond = !edge.outer && span.start >= edge.at;
			if (!isOn(span, edge) && !beyond && Math.abs(span.end - target) < distance)
			{
				distance = Math.abs(span.end - target);
				best = span.end;
			}
		}
		return best;
	}

	private static boolean isOn(Span span, Edge edge)
	{
		return Math.abs(span.end - edge.at) <= 1;
	}

	private List<Span> spans(Map<Part, Rectangle> from, boolean horizontal, Edge edge)
	{
		List<Span> spans = new ArrayList<>();
		from.forEach((part, bounds) ->
		{
			Span span = new Span();
			int start = horizontal ? bounds.x : bounds.y;
			int length = horizontal ? bounds.width : bounds.height;
			span.part = part;
			span.start = edge.low ? -start - length : start;
			span.end = span.start + length;
			span.from = horizontal ? bounds.y : bounds.x;
			span.to = span.from + (horizontal ? bounds.height : bounds.width);
			span.min = horizontal ? mins.get(part).width : mins.get(part).height;
			span.newStart = span.start;
			span.newEnd = span.end;
			spans.add(span);
		});
		return spans;
	}
}
