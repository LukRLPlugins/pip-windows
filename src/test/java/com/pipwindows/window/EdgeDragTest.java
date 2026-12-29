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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import org.junit.Before;
import org.junit.Test;

public class EdgeDragTest
{
	private final Map<Part, Rectangle> parts = new EnumMap<>(Part.class);
	private final Map<Part, Dimension> mins = new EnumMap<>(Part.class);

	@Before
	public void placeParts()
	{
		// The inventory with the skill watch beside it, and chat below both
		parts.put(Part.INVENTORY, new Rectangle(0, 0, 168, 284));
		parts.put(Part.SKILL, new Rectangle(172, 0, 148, 52));
		parts.put(Part.CHAT, new Rectangle(0, 288, 320, 120));
		mins.put(Part.INVENTORY, new Dimension(126, 122));
		mins.put(Part.SKILL, new Dimension(148, 52));
		mins.put(Part.CHAT, new Dimension(168, 84));
		mins.put(Part.OTHER_INVENTORIES, new Dimension(126, 140));
	}

	@Test
	public void theWindowsEdgeResizesEveryPartOnIt()
	{
		Map<Part, Rectangle> moved = across(EdgeDrag.Edge.high(320, true), 50);
		assertEquals(new Rectangle(172, 0, 198, 52), moved.get(Part.SKILL));
		assertEquals(new Rectangle(0, 288, 370, 120), moved.get(Part.CHAT));
		assertEquals(parts.get(Part.INVENTORY), moved.get(Part.INVENTORY));
	}

	@Test
	public void theWindowStopsAtTheSmallestSizes()
	{
		Map<Part, Rectangle> moved = across(EdgeDrag.Edge.high(320, true), -250);
		assertEquals(parts, moved);
	}

	@Test
	public void shrinkingTheWindowTakesShorterPartsWithIt()
	{
		parts.remove(Part.SKILL);
		Map<Part, Rectangle> moved = across(EdgeDrag.Edge.high(320, true), -180);
		assertEquals(168, moved.get(Part.CHAT).width);
		parts.put(Part.INVENTORY, new Rectangle(0, 0, 250, 284));
		moved = across(EdgeDrag.Edge.high(320, true), -120);
		assertEquals(200, moved.get(Part.CHAT).width);
		assertEquals(200, moved.get(Part.INVENTORY).width);
	}

	@Test
	public void partsBesideAnInnerEdgeFollowItBothWays()
	{
		assertEquals(202, across(EdgeDrag.Edge.high(168, false), 30).get(Part.SKILL).x);
		assertEquals(142, across(EdgeDrag.Edge.high(168, false), -30).get(Part.SKILL).x);
		assertEquals(parts.get(Part.CHAT), across(EdgeDrag.Edge.high(168, false), 30).get(Part.CHAT));
	}

	@Test
	public void partsFurtherAwayOnlyMoveWhenHit()
	{
		assertEquals(288, down(EdgeDrag.Edge.high(52, false), 100).get(Part.CHAT).y);
		assertEquals(312 + 4, down(EdgeDrag.Edge.high(52, false), 260).get(Part.CHAT).y);
	}

	@Test
	public void leftAndTopEdgesWorkTheSameWay()
	{
		Map<Part, Rectangle> moved = across(EdgeDrag.Edge.low(0, true), -40);
		assertEquals(new Rectangle(-40, 0, 208, 284), moved.get(Part.INVENTORY));
		assertEquals(new Rectangle(-40, 288, 360, 120), moved.get(Part.CHAT));
		assertEquals(parts.get(Part.SKILL), moved.get(Part.SKILL));
	}

	@Test
	public void snapsToOtherPartsEdges()
	{
		parts.remove(Part.SKILL);
		assertEquals(320, across(EdgeDrag.Edge.high(168, false), 148).get(Part.INVENTORY).width);
		assertEquals(320, across(EdgeDrag.Edge.high(168, false), 156).get(Part.INVENTORY).width);
		assertEquals(330, across(EdgeDrag.Edge.high(168, false), 162).get(Part.INVENTORY).width);
	}

	@Test
	public void neverOverlapsOrGoesTooSmall()
	{
		Random random = new Random(1);
		Layout layout = new Layout();
		for (int i = 0; i < 20000; i++)
		{
			for (Part part : Part.values())
			{
				layout.setShown(part, true);
				layout.setBounds(part, new Rectangle(random.nextInt(400), random.nextInt(400),
					mins.get(part).width + random.nextInt(200), mins.get(part).height + random.nextInt(200)));
			}
			layout.settle(null);
			Rectangle all = null;
			for (Part part : Part.values())
			{
				parts.put(part, layout.bounds(part));
				all = all == null ? layout.bounds(part) : all.union(layout.bounds(part));
			}
			Rectangle chosen = parts.get(Part.values()[random.nextInt(3)]);
			boolean outer = random.nextBoolean();
			Rectangle edges = outer ? all : chosen;
			EdgeDrag drag = new EdgeDrag(parts, mins,
				random.nextBoolean() ? EdgeDrag.Edge.high(edges.x + edges.width, outer) : EdgeDrag.Edge.low(edges.x, outer),
				random.nextBoolean() ? EdgeDrag.Edge.high(edges.y + edges.height, outer) : EdgeDrag.Edge.low(edges.y, outer));
			Map<Part, Rectangle> moved = drag.moved(random.nextInt(600) - 300, random.nextInt(600) - 300);
			for (Part a : Part.values())
			{
				assertTrue(moved.get(a).width >= mins.get(a).width && moved.get(a).height >= mins.get(a).height);
				for (Part b : Part.values())
				{
					assertFalse(i + ": " + parts + " -> " + moved, a != b && moved.get(a).intersects(moved.get(b)));
				}
			}
		}
	}

	private Map<Part, Rectangle> across(EdgeDrag.Edge edge, int distance)
	{
		return new EdgeDrag(parts, mins, edge, null).moved(distance, 0);
	}

	private Map<Part, Rectangle> down(EdgeDrag.Edge edge, int distance)
	{
		return new EdgeDrag(parts, mins, null, edge).moved(0, distance);
	}
}
