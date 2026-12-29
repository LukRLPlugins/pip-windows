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
import javax.swing.JPanel;
import org.junit.Before;
import org.junit.Test;

public class CanvasTest
{
	private final JPanel inventory = new JPanel();
	private final JPanel skill = new JPanel();
	private final JPanel chat = new JPanel();
	private int saves;
	private Point clicked;
	private final Canvas canvas = new Canvas(new GameSkin(), () -> saves++);

	@Before
	public void addParts()
	{
		canvas.add(Part.INVENTORY, inventory, new Dimension(168, 284), at -> { });
		canvas.add(Part.SKILL, skill, new Dimension(148, 52), at -> clicked = at);
		canvas.add(Part.CHAT, chat, new Dimension(300, 120), at -> { });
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
		canvas.setArranging(true);
		fit(2);
		assertTrue(canvas.press(new Point(20, 600)));
		canvas.drag(new Point(364, 24));
		canvas.release();
		assertEquals(1, saves);

		canvas.setArranging(false);
		fit(1);
		assertEquals(new Rectangle(172, 0, 148, 52), skill.getBounds());
		assertEquals(new Dimension(320, 284), canvas.baseSize());
	}

	@Test
	public void draggingTheCornerResizesOnlyThatPart()
	{
		canvas.setArranging(true);
		fit(1);
		assertTrue(canvas.press(new Point(146, 338)));
		canvas.drag(new Point(220, 338));
		canvas.release();
		canvas.setArranging(false);
		fit(1);
		assertEquals(new Dimension(222, 78), skill.getSize());
		assertEquals(new Dimension(168, 284), inventory.getSize());
	}

	@Test
	public void partsCannotBeDraggedUntilArranging()
	{
		assertFalse(canvas.press(new Point(20, 300)));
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
	public void addingPartsKeepsASavedLayout()
	{
		Canvas later = new Canvas(new GameSkin(), () -> { });
		String saved = "INVENTORY,152,0,1.0,true;SKILL,0,0,1.0,true;CHAT,0,288,1.0,true";
		later.setLayout(Layout.load(saved));
		later.add(Part.INVENTORY, new JPanel(), new Dimension(168, 284), at -> { });
		later.add(Part.SKILL, new JPanel(), new Dimension(148, 52), at -> { });
		later.add(Part.CHAT, new JPanel(), new Dimension(300, 120), at -> { });
		assertEquals(saved, later.currentLayout().save());
	}

	private void fit(int scale)
	{
		canvas.setSize(canvas.baseSize().width * scale, canvas.baseSize().height * scale);
		canvas.doLayout();
	}
}
