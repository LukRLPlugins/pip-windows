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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Before;
import org.junit.Test;

public class CanvasTest
{
	private final Panel inventory = new Panel();
	private final Panel skill = new Panel();
	private final Panel chat = new Panel();
	private int saves;
	private int scale = 1;
	private Point clicked;
	private final Canvas canvas = new Canvas(new GameSkin(), this::followWindow, () -> saves++);

	@Before
	public void addParts()
	{
		canvas.add(Part.INVENTORY, inventory, new Dimension(168, 284), new Dimension(126, 122), at -> { });
		canvas.add(Part.SKILL, skill, new Dimension(148, 52), new Dimension(148, 52), at -> clicked = at);
		canvas.add(Part.CHAT, chat, new Dimension(300, 120), new Dimension(168, 84), at -> { });
		fit(1);
	}

	@Test
	public void sizeFollowsWhatIsShown()
	{
		assertEquals(new Dimension(168, 340), canvas.baseSize());
		canvas.setShown(Part.CHAT, true);
		assertEquals(new Dimension(300, 464), canvas.baseSize());
		canvas.setAvailable(Part.CHAT, false);
		assertEquals(new Dimension(168, 340), canvas.baseSize());
	}

	@Test
	public void draggingAPartMovesItAndSaves()
	{
		canvas.setEditing(true);
		fit(2);
		assertTrue(canvas.press(new Point(20, 600)));
		canvas.drag(344, -576);
		canvas.release();
		assertEquals(1, saves);

		canvas.setEditing(false);
		fit(1);
		assertEquals(new Rectangle(172, 0, 148, 52), skill.getBounds());
		assertEquals(new Dimension(320, 284), canvas.baseSize());
	}

	@Test
	public void draggingTheWindowsRightEdgeGivesTheWidestPartMoreRoom()
	{
		canvas.setShown(Part.CHAT, true);
		fit(2);
		assertEquals(Cursor.E_RESIZE_CURSOR, canvas.hover(new Point(599, 100)));
		assertTrue(canvas.press(new Point(599, 100)));
		canvas.drag(200, 0);
		assertFalse(canvas.isLeftMoving());
		canvas.release();
		assertEquals(new Dimension(400, 464), canvas.baseSize());
		fit(2);
		assertEquals(new Dimension(800, 240), chat.getSize());
		assertEquals(new Dimension(400, 120), chat.area());
		assertEquals(new Dimension(168, 284), inventory.area());
		assertEquals(1, saves);
	}

	@Test
	public void draggingTheLeftEdgeHoldsTheRightStill()
	{
		assertEquals(Cursor.W_RESIZE_CURSOR, canvas.hover(new Point(0, 100)));
		assertTrue(canvas.press(new Point(0, 100)));
		canvas.drag(-50, 0);
		assertTrue(canvas.isLeftMoving());
		assertEquals(new Dimension(218, 340), canvas.baseSize());
		assertEquals(0, inventory.getX());
		assertEquals(198, skill.getWidth());
		canvas.release();
		assertFalse(canvas.isLeftMoving());
		assertEquals(new Dimension(218, 340), canvas.baseSize());
	}

	@Test
	public void draggingACornerResizesBothWays()
	{
		canvas.setShown(Part.CHAT, true);
		fit(1);
		assertEquals(Cursor.SE_RESIZE_CURSOR, canvas.hover(new Point(292, 458)));
		assertTrue(canvas.press(new Point(292, 458)));
		canvas.drag(30, 40);
		canvas.release();
		fit(1);
		assertEquals(new Dimension(330, 160), chat.area());
	}

	@Test
	public void draggingBetweenPartsPushesTheNextOneDown()
	{
		canvas.setEditing(true);
		fit(1);
		assertEquals(Cursor.S_RESIZE_CURSOR, canvas.hover(new Point(60, 286)));
		assertTrue(canvas.press(new Point(60, 286)));
		canvas.drag(0, 36);
		canvas.release();
		canvas.setEditing(false);
		fit(1);
		assertEquals(new Dimension(168, 320), inventory.area());
		assertEquals(new Rectangle(0, 324, 148, 52), skill.getBounds());
	}

	@Test
	public void theTopEdgeIsAboveTheTitle()
	{
		assertEquals(Cursor.N_RESIZE_CURSOR, canvas.hover(new Point(80, -24)));
		assertEquals(Cursor.MOVE_CURSOR, canvas.hover(new Point(80, -10)));
	}

	@Test
	public void partsCannotBeMovedOrResizedUntilEditing()
	{
		assertEquals(Cursor.MOVE_CURSOR, canvas.hover(new Point(60, 286)));
		assertFalse(canvas.press(new Point(60, 286)));
		assertFalse(canvas.press(new Point(20, 310)));
	}

	@Test
	public void clicksReachThePartInItsOwnCoordinates()
	{
		canvas.clicked(new Point(20, 300));
		assertEquals(new Point(20, 12), clicked);
	}

	@Test
	public void findsThePartToOpenAMenuFor()
	{
		assertEquals(Part.INVENTORY, canvas.partAt(new Point(20, 20)));
		assertEquals(Part.SKILL, canvas.partAt(new Point(20, 300)));
		assertNull(canvas.partAt(new Point(160, 300)));
	}

	@Test
	public void theCrossHidesAPartInEditModeOnly()
	{
		List<Part> hidden = new ArrayList<>();
		canvas.setOnHidden(hidden::add);
		canvas.clicked(new Point(158, 10));
		assertTrue(hidden.isEmpty());
		canvas.setEditing(true);
		fit(2);
		assertEquals(Cursor.HAND_CURSOR, canvas.hover(new Point(316, 20)));
		assertFalse("a click rather than a drag", canvas.press(new Point(316, 20)));
		canvas.clicked(new Point(316, 20));
		assertEquals(Collections.singletonList(Part.INVENTORY), hidden);
	}

	@Test
	public void buttonsWrapUnderThePartsInEditModeOnly()
	{
		List<String> clicked = new ArrayList<>();
		for (int i = 0; i < 9; i++)
		{
			String label = "Button " + i;
			canvas.addButton(label, () -> clicked.add(label));
		}
		assertEquals(new Dimension(168, 340), canvas.baseSize());
		canvas.setEditing(true);
		fit(2);
		int top = 2 * (340 + 70);
		assertTrue(canvas.baseSize().height > 340 + 70 + 18);
		for (int i = 0; i < 9; i++)
		{
			Rectangle bounds = canvas.buttonBounds("Button " + i);
			assertTrue(bounds.y >= top && new Rectangle(canvas.getSize()).contains(bounds));
			canvas.clicked(new Point(bounds.x + 5, bounds.y + 5));
			assertEquals(i + 1, clicked.size());
			assertEquals("Button " + i, clicked.get(i));
		}
	}

	@Test
	public void hidesOnlyWhenEverythingIsWaitingToAppear()
	{
		canvas.setShown(Part.INVENTORY, false);
		canvas.setShown(Part.SKILL, false);
		assertTrue(canvas.isWorthShowing());
		canvas.setShown(Part.CHAT, true);
		canvas.setAvailable(Part.CHAT, false);
		assertFalse(canvas.isWorthShowing());
	}

	private Panel addAccount(String name)
	{
		Panel inventory = new Panel();
		canvas.add(Part.of(Part.Kind.INVENTORY, name), inventory, new Dimension(168, 284), new Dimension(126, 122),
			at -> { });
		canvas.add(Part.of(Part.Kind.SKILL, name), new Panel(), new Dimension(148, 52), new Dimension(148, 52), at -> { });
		return inventory;
	}

	private void combine(String saved, String name)
	{
		canvas.setOwnName(name);
		canvas.setLayout(Layout.load(saved, name));
	}

	@Test
	public void eachAccountGetsItsOwnNamedPartsBesideTheRest()
	{
		combine(null, "Luk");
		Panel inventory = addAccount("Bob");
		addAccount("Cat");
		Layout layout = canvas.currentLayout();
		assertEquals(new Rectangle(0, 0, 168, 300), layout.bounds(Part.INVENTORY));
		assertEquals(new Rectangle(0, 304, 148, 68), layout.bounds(Part.SKILL));
		assertEquals(new Rectangle(172, 0, 168, 300), layout.bounds(Part.of(Part.Kind.INVENTORY, "Bob")));
		assertEquals(new Rectangle(172, 304, 148, 68), layout.bounds(Part.of(Part.Kind.SKILL, "Bob")));
		assertEquals(new Rectangle(344, 0, 168, 300), layout.bounds(Part.of(Part.Kind.INVENTORY, "Cat")));
		assertEquals(new Dimension(512, 372), canvas.baseSize());
		fit(1);
		assertEquals("below the name", new Rectangle(172, 16, 168, 284), inventory.getBounds());
	}

	@Test
	public void manyAccountsWrapAndNeverOverlap()
	{
		combine(null, "Luk");
		for (int i = 0; i < 12; i++)
		{
			addAccount("Alt " + i);
		}
		assertEquals(27, canvas.parts().size());
		assertTrue(canvas.baseSize().width <= 860);
		for (Part one : canvas.parts())
		{
			for (Part two : canvas.parts())
			{
				assertTrue(one == two || !canvas.currentLayout().isShown(one) || !canvas.currentLayout().isShown(two)
					|| !canvas.currentLayout().bounds(one).intersects(canvas.currentLayout().bounds(two)));
			}
		}
	}

	@Test
	public void anotherClientShowsTheSameArrangement()
	{
		combine(null, "Luk");
		addAccount("Bob");
		addAccount("Cat");
		canvas.setShown(Part.of(Part.Kind.SKILL, "Cat"), false);
		String saved = canvas.currentLayout().save("Luk");
		Rectangle bob = canvas.currentLayout().bounds(Part.of(Part.Kind.INVENTORY, "Bob"));
		Rectangle luk = canvas.currentLayout().bounds(Part.INVENTORY);

		Canvas other = new Canvas(new GameSkin(), () -> { }, () -> { });
		for (Part part : Part.OWN)
		{
			other.add(part, new Panel(), new Dimension(148, 52), new Dimension(100, 40), at -> { });
		}
		other.setOwnName("Bob");
		other.setLayout(Layout.load(saved, "Bob"));
		other.add(Part.of(Part.Kind.INVENTORY, "Luk"), new Panel(), new Dimension(168, 284), new Dimension(126, 122), at -> { });
		assertEquals(luk, other.currentLayout().bounds(Part.of(Part.Kind.INVENTORY, "Luk")));
		assertEquals(bob, other.currentLayout().bounds(Part.INVENTORY));
		assertFalse(other.currentLayout().isShown(Part.of(Part.Kind.SKILL, "Cat")));
	}

	@Test
	public void accountsComeBackToTheirPlace()
	{
		combine(null, "Luk");
		addAccount("Bob");
		Part bob = Part.of(Part.Kind.INVENTORY, "Bob");
		canvas.currentLayout().moveTo(bob, new Point(400, 50));
		canvas.remove(bob);
		canvas.remove(Part.of(Part.Kind.SKILL, "Bob"));
		assertEquals(new Dimension(168, 372), canvas.baseSize());
		assertTrue(canvas.otherAccounts().isEmpty());
		addAccount("Bob");
		assertEquals(new Point(400, 50), canvas.currentLayout().bounds(bob).getLocation());
	}

	@Test
	public void resettingPlacesEveryAccountAsAtFirst()
	{
		combine(null, "Luk");
		addAccount("Bob");
		addAccount("Cat");
		String atFirst = canvas.currentLayout().save("Luk");
		canvas.currentLayout().moveTo(Part.of(Part.Kind.INVENTORY, "Bob"), new Point(600, 500));
		canvas.setShown(Part.of(Part.Kind.SKILL, "Cat"), false);
		combine(null, "Luk");
		Layout layout = canvas.currentLayout();
		assertEquals(new Rectangle(0, 0, 168, 300), layout.bounds(Part.INVENTORY));
		for (Part one : canvas.parts())
		{
			assertEquals(one.getKind() != Part.Kind.CHAT, layout.isShown(one));
			for (Part two : canvas.parts())
			{
				assertTrue(one == two || !layout.isShown(one) || !layout.isShown(two)
					|| !layout.bounds(one).intersects(layout.bounds(two)));
			}
		}
		assertEquals(atFirst, layout.save("Luk"));
	}

	@Test
	public void ownPartsAreLeftOutWhileLoggedOut()
	{
		combine(null, "");
		addAccount("Bob");
		assertEquals(new Dimension(168, 372), canvas.baseSize());
		assertTrue(canvas.isWorthShowing());
		assertFalse(canvas.currentLayout().save("").contains("Luk"));
	}

	@Test
	public void theChatKeepsItsPlaceWhicheverClientHasTheWindow()
	{
		combine(null, "Luk");
		addAccount("Bob");
		canvas.setShown(Part.CHAT, true);
		canvas.currentLayout().moveTo(Part.CHAT, new Point(400, 50));
		Rectangle place = canvas.currentLayout().bounds(Part.CHAT);
		String saved = canvas.currentLayout().save("Luk");
		for (String name : new String[]{"Luk", "Bob", ""})
		{
			Layout loaded = Layout.load(saved, name);
			assertEquals(place, loaded.bounds(Part.CHAT));
			assertTrue(loaded.isShown(Part.CHAT));
			assertTrue(loaded.save(name).contains("CHAT@*,400,50,"));
		}
	}

	@Test
	public void anotherAccountsChatShowsWhileThisOneIsLoggedOut()
	{
		combine(null, "");
		addAccount("Bob");
		canvas.setShown(Part.CHAT, true);
		assertEquals(new Dimension(168, 372), canvas.baseSize());
		canvas.setChatFrom("Bob");
		assertTrue(chat.isVisible());
		fit(1);
		assertEquals("below the name", 16, chat.getY() - canvas.currentLayout().bounds(Part.CHAT).y);
		canvas.setChatFrom("");
		assertFalse(chat.isVisible());
	}

	@Test
	public void addingPartsKeepsASavedLayout()
	{
		Canvas later = new Canvas(new GameSkin(), () -> { }, () -> { });
		String saved = "INVENTORY,152,0,168,284,true;SKILL,0,0,148,52,true;CHAT,0,288,300,120,true";
		later.setLayout(Layout.load(saved));
		later.add(Part.INVENTORY, new Panel(), new Dimension(168, 284), new Dimension(126, 122), at -> { });
		later.add(Part.SKILL, new Panel(), new Dimension(148, 52), new Dimension(148, 52), at -> { });
		later.add(Part.CHAT, new Panel(), new Dimension(300, 120), new Dimension(168, 84), at -> { });
		assertEquals(saved, later.currentLayout().save());
	}

	private void fit(int scale)
	{
		this.scale = scale;
		canvas.setSize(canvas.baseSize().width * scale, canvas.baseSize().height * scale);
		canvas.doLayout();
	}

	private void followWindow()
	{
		fit(scale);
	}

	private static class Panel extends PartPanel
	{
	}
}
