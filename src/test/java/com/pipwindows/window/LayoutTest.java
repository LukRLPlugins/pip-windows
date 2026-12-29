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
import java.util.Random;
import org.junit.Before;
import org.junit.Test;

public class LayoutTest
{
	private final Layout layout = new Layout();
	private static final Dimension INVENTORY = new Dimension(168, 284);
	private static final Dimension SKILL = new Dimension(148, 52);
	private static final Dimension CHAT = new Dimension(300, 120);

	@Before
	public void showEverything()
	{
		fill(layout);
		layout.setShown(Part.CHAT, true);
	}

	@Test
	public void startsStackedWithoutChat()
	{
		Layout fresh = new Layout();
		fill(fresh);
		assertTrue(fresh.isShown(Part.INVENTORY));
		assertFalse(fresh.isShown(Part.CHAT));
		String before = fresh.save();
		fresh.settle(null);
		assertEquals(before, fresh.save());
	}

	@Test
	public void savesAndLoads()
	{
		layout.moveTo(Part.SKILL, new Point(172, 0));
		layout.setBounds(Part.CHAT, new Rectangle(0, 288, 410, 215));
		assertEquals(layout.save(), Layout.load(layout.save()).save());
	}

	@Test
	public void unreadablePartsKeepTheirDefaults()
	{
		assertEquals(new Layout().save(), Layout.load(null).save());
		assertEquals(new Layout().save(), Layout.load("").save());
		assertEquals(new Layout().save(), Layout.load("SKILL,a,b;MAP,1,2,1,true;CHAT").save());
	}

	@Test
	public void givesPartsRoomForHowTheyWereZoomedInTheFirstRelease()
	{
		Layout old = Layout.loadOld("INVENTORY,152,0,1.0,true;SKILL,0,0,0.5,true;CHAT,0,288,1.5,true");
		fill(old);
		assertEquals(new Rectangle(152, 0, 168, 284), old.bounds(Part.INVENTORY));
		assertEquals(new Rectangle(0, 0, 148, 52), old.bounds(Part.SKILL));
		assertEquals(new Rectangle(0, 288, 450, 180), old.bounds(Part.CHAT));
		assertTrue(old.isShown(Part.CHAT));
	}

	@Test
	public void makesPartsAtLeastTheirSmallestSize()
	{
		Layout tiny = Layout.load("SKILL,0,0,3,4,true");
		fill(tiny);
		assertEquals(SKILL, tiny.bounds(Part.SKILL).getSize());
	}

	@Test
	public void othersMakeRoomForTheMovedPart()
	{
		layout.moveTo(Part.SKILL, new Point(0, 0));
		layout.settle(Part.SKILL);
		assertEquals(new Point(0, 0), at(Part.SKILL));
		assertEquals(new Point(0, 56), at(Part.INVENTORY));
		assertNoOverlap();
	}

	@Test
	public void removesEmptySpaceAboveAndToTheLeft()
	{
		layout.setShown(Part.INVENTORY, false);
		layout.settle(null);
		assertEquals(new Point(0, 0), at(Part.SKILL));
	}

	@Test
	public void snapsToEdgesOnlyWhenClose()
	{
		assertEquals(new Point(172, 0), layout.snap(Part.SKILL, new Point(176, 5)));
		assertEquals(new Point(200, 100), layout.snap(Part.SKILL, new Point(200, 100)));
	}

	@Test
	public void neverOverlapsWhereverPartsAreDropped()
	{
		Random random = new Random(1);
		for (int i = 0; i < 2000; i++)
		{
			Part part = Part.values()[random.nextInt(3)];
			layout.setBounds(part, new Rectangle(random.nextInt(500), random.nextInt(500), 50 + random.nextInt(400),
				50 + random.nextInt(400)));
			layout.settle(part);
			assertNoOverlap();
		}
	}

	private static void fill(Layout layout)
	{
		layout.fill(Part.INVENTORY, INVENTORY, new Dimension(126, 122));
		layout.fill(Part.SKILL, SKILL, SKILL);
		layout.fill(Part.CHAT, CHAT, new Dimension(168, 84));
	}

	private Point at(Part part)
	{
		return layout.bounds(part).getLocation();
	}

	private void assertNoOverlap()
	{
		for (Part a : Part.values())
		{
			for (Part b : Part.values())
			{
				Rectangle other = layout.bounds(b);
				assertFalse(a != b && layout.bounds(a).intersects(other));
			}
		}
	}
}
