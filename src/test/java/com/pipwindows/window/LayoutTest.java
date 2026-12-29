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
import java.awt.Point;
import java.awt.Rectangle;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import org.junit.Before;
import org.junit.Test;

public class LayoutTest
{
	private final Layout layout = new Layout();
	private final Map<Part, Dimension> sizes = new EnumMap<>(Part.class);

	@Before
	public void showEverything()
	{
		sizes.put(Part.INVENTORY, new Dimension(168, 284));
		sizes.put(Part.SKILL, new Dimension(148, 52));
		sizes.put(Part.CHAT, new Dimension(300, 120));
		layout.setShown(Part.CHAT, true);
	}

	@Test
	public void startsStackedWithoutChat()
	{
		Layout fresh = new Layout();
		assertTrue(fresh.isShown(Part.INVENTORY));
		assertFalse(fresh.isShown(Part.CHAT));
		String before = fresh.save();
		fresh.settle(null, sizes);
		assertEquals(before, fresh.save());
	}

	@Test
	public void savesAndLoads()
	{
		layout.moveTo(Part.SKILL, new Point(172, 0));
		layout.setScale(Part.CHAT, 1.25);
		assertEquals(layout.save(), Layout.load(layout.save()).save());
	}

	@Test
	public void unreadablePartsKeepTheirDefaults()
	{
		assertEquals(new Layout().save(), Layout.load(null).save());
		assertEquals(new Layout().save(), Layout.load("").save());
		assertEquals(new Layout().save(), Layout.load("SKILL,a,b;MAP,1,2,1,true;CHAT").save());
		assertEquals(3, Layout.load("SKILL,0,0,99,true").scale(Part.SKILL), 0);
	}

	@Test
	public void othersMakeRoomForTheMovedPart()
	{
		layout.moveTo(Part.SKILL, new Point(0, 0));
		layout.settle(Part.SKILL, sizes);
		assertEquals(new Point(0, 0), at(Part.SKILL));
		assertEquals(new Point(0, 56), at(Part.INVENTORY));
		assertNoOverlap();
	}

	@Test
	public void removesEmptySpaceAboveAndToTheLeft()
	{
		layout.setShown(Part.INVENTORY, false);
		layout.settle(null, sizes);
		assertEquals(new Point(0, 0), at(Part.SKILL));
	}

	@Test
	public void snapsToEdgesOnlyWhenClose()
	{
		assertEquals(new Point(172, 0), layout.snap(Part.SKILL, new Point(176, 5), sizes));
		assertEquals(new Point(200, 100), layout.snap(Part.SKILL, new Point(200, 100), sizes));
	}

	@Test
	public void neverOverlapsWhereverPartsAreDropped()
	{
		Random random = new Random(1);
		for (int i = 0; i < 2000; i++)
		{
			Part part = Part.values()[random.nextInt(3)];
			layout.moveTo(part, new Point(random.nextInt(500), random.nextInt(500)));
			layout.setScale(part, 0.5 + random.nextDouble() * 2);
			layout.settle(part, sizes);
			assertNoOverlap();
		}
	}

	private Point at(Part part)
	{
		return layout.bounds(part, sizes.get(part)).getLocation();
	}

	private void assertNoOverlap()
	{
		for (Part a : Part.values())
		{
			for (Part b : Part.values())
			{
				Rectangle other = layout.bounds(b, sizes.get(b));
				assertFalse(a != b && layout.bounds(a, sizes.get(a)).intersects(other));
			}
		}
	}
}
