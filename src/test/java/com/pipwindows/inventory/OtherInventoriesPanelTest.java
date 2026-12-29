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
package com.pipwindows.inventory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.pipwindows.window.GameSkin;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.Test;

public class OtherInventoriesPanelTest
{
	private static final Dimension USUAL = new Dimension(168, 302);

	@Test
	public void oneGetsAllTheRoom()
	{
		assertEquals(List.of(new Rectangle(0, 0, 168, 302)), OtherInventoriesPanel.arrange(1, USUAL, USUAL));
	}

	@Test
	public void sharesWideRoomSideBySideAndTallRoomStacked()
	{
		List<Rectangle> wide = OtherInventoriesPanel.arrange(2, new Dimension(340, 302), USUAL);
		assertEquals(new Rectangle(172, 0, 168, 302), wide.get(1));
		List<Rectangle> tall = OtherInventoriesPanel.arrange(2, new Dimension(168, 608), USUAL);
		assertEquals(new Rectangle(0, 306, 168, 302), tall.get(1));
	}

	@Test
	public void addsAndRemovesInventoriesAndPaints()
	{
		OtherInventoriesPanel panel = new OtherInventoriesPanel(new GameSkin());
		panel.place(new Rectangle(0, 0, 680, 604), 2);
		panel.setInventories(List.of("Bob", "Luk"), List.of(InventorySnapshot.EMPTY, InventorySnapshot.EMPTY));
		assertEquals(new Rectangle(344, 36, 336, 568), panel.getComponent(1).getBounds());
		panel.paint(new BufferedImage(680, 604, BufferedImage.TYPE_INT_ARGB).createGraphics());
		panel.setInventories(List.of("Luk"), List.of(InventorySnapshot.EMPTY));
		assertEquals(1, panel.getComponentCount());
	}

	@Test
	public void nothingToArrange()
	{
		assertTrue(OtherInventoriesPanel.arrange(0, USUAL, USUAL).isEmpty());
	}
}
