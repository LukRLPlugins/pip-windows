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

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import org.junit.Before;
import org.junit.Test;

public class CanvasTest
{
	private final Panel inventory = new Panel();
	private final Panel skill = new Panel();
	private final Panel chat = new Panel();
	private final Panel others = new Panel();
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
		canvas.add(Part.OTHER_INVENTORIES, others, new Dimension(168, 302), new Dimension(126, 140), at -> { });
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
	public void hidesOnlyWhenEverythingIsWaitingToAppear()
	{
		canvas.setShown(Part.INVENTORY, false);
		canvas.setShown(Part.SKILL, false);
		assertTrue(canvas.isWorthShowing());
		canvas.setShown(Part.CHAT, true);
		canvas.setAvailable(Part.CHAT, false);
		assertFalse(canvas.isWorthShowing());
	}

	@Test
	public void otherAccountsGoBesideTheRestWithoutMovingThem()
	{
		canvas.setShown(Part.OTHER_INVENTORIES, true);
		assertEquals(new Rectangle(0, 0, 168, 284), canvas.currentLayout().bounds(Part.INVENTORY));
		assertEquals(new Rectangle(0, 288, 148, 52), canvas.currentLayout().bounds(Part.SKILL));
		assertEquals(new Rectangle(172, 0, 168, 302), canvas.currentLayout().bounds(Part.OTHER_INVENTORIES));
		canvas.setAvailable(Part.OTHER_INVENTORIES, false);
		assertFalse(canvas.isShowing(Part.OTHER_INVENTORIES));
		assertEquals(new Dimension(168, 340), canvas.baseSize());
	}

	@Test
	public void otherAccountsGoBelowPartsThatAreInTheWay()
	{
		canvas.setLayout(Layout.load("INVENTORY,0,0,168,284,true;SKILL,172,0,148,52,true;CHAT,0,288,320,120,true"));
		canvas.setShown(Part.OTHER_INVENTORIES, true);
		assertEquals(new Rectangle(172, 0, 148, 52), canvas.currentLayout().bounds(Part.SKILL));
		assertEquals(new Rectangle(0, 288, 320, 120), canvas.currentLayout().bounds(Part.CHAT));
		assertEquals(new Rectangle(0, 412, 168, 302), canvas.currentLayout().bounds(Part.OTHER_INVENTORIES));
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
		later.add(Part.OTHER_INVENTORIES, new Panel(), new Dimension(168, 302), new Dimension(126, 140), at -> { });
		assertEquals(saved + ";OTHER_INVENTORIES,172,0,168,302,false", later.currentLayout().save());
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
