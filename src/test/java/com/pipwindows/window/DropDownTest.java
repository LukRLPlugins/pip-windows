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
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import org.junit.Test;

public class DropDownTest
{
	private static final Rectangle SCREEN = new Rectangle(-1000, 0, 1000, 800);
	private static final Dimension LIST = new Dimension(160, 174);

	@Test
	public void opensBelowTheWindow()
	{
		assertEquals(new Rectangle(-500, 180, 160, 174),
			WindowGeometry.dropDown(new Rectangle(-500, 100, 160, 80), LIST, SCREEN));
	}

	@Test
	public void opensAboveAtTheBottomOfTheScreen()
	{
		assertEquals(new Rectangle(-500, 526, 160, 174),
			WindowGeometry.dropDown(new Rectangle(-500, 700, 160, 80), LIST, SCREEN));
	}

	@Test
	public void staysOnScreenWhenTheWindowHangsOffTheSide()
	{
		assertEquals(new Rectangle(-160, 180, 160, 174),
			WindowGeometry.dropDown(new Rectangle(-40, 100, 160, 80), LIST, SCREEN));
	}

	@Test
	public void findsTheRowAtAnyScale()
	{
		DropDown.Rows rows = new DropDown.Rows(Arrays.asList("a", "b", "c"), 0, row -> { });
		rows.setSize(222, 81);
		assertEquals(0, rows.rowAt(new Point(5, 26)));
		assertEquals(1, rows.rowAt(new Point(5, 27)));
		assertEquals(2, rows.rowAt(new Point(5, 80)));
		assertEquals(-1, rows.rowAt(new Point(5, 81)));
	}

	@Test
	public void paintsEachChoice()
	{
		DropDown.Rows rows = new DropDown.Rows(Arrays.asList("Mining", "Fishing"), 0, row -> { });
		rows.setSize(148, 36);
		BufferedImage image = new BufferedImage(148, 36, BufferedImage.TYPE_INT_ARGB);
		rows.paint(image.getGraphics());
		assertTrue(contains(image.getSubimage(0, 0, 148, 18), GameSkin.YELLOW.getRGB()));
		assertTrue(contains(image.getSubimage(0, 18, 148, 18), GameSkin.ORANGE.getRGB()));
	}

	private static boolean contains(BufferedImage image, int colour)
	{
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				if (image.getRGB(x, y) == colour)
				{
					return true;
				}
			}
		}
		return false;
	}
}
