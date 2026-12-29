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

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class WindowGeometryTest
{
	private static final Dimension SIZE = new Dimension(180, 280);
	private static final Rectangle MAIN = new Rectangle(0, 0, 1920, 1040);
	private static final Rectangle LEFT = new Rectangle(-1920, 0, 1920, 1080);
	private static final Point DEFAULT = new Point(1920 - 180 - 24, 1040 - 280 - 24);

	@Test
	public void keepsSavedLocationOnAnyScreen()
	{
		List<Rectangle> screens = Arrays.asList(MAIN, LEFT);
		assertEquals(new Point(50, 60), WindowGeometry.place(new Point(50, 60), SIZE, 0, screens));
		assertEquals(new Point(-1000, 60), WindowGeometry.place(new Point(-1000, 60), SIZE, 0, screens));
	}

	@Test
	public void movesToDefaultWhenUnsavedOrOffScreen()
	{
		List<Rectangle> screens = Collections.singletonList(MAIN);
		assertEquals(DEFAULT, WindowGeometry.place(null, SIZE, 0, screens));
		assertEquals(new Point(DEFAULT.x - 190, DEFAULT.y), WindowGeometry.place(null, SIZE, 190, screens));
		assertEquals(DEFAULT, WindowGeometry.place(new Point(-1000, 60), SIZE, 0, screens));
		assertEquals(DEFAULT, WindowGeometry.place(new Point(1915, 60), SIZE, 0, screens));
	}

	@Test
	public void limitsScale()
	{
		assertEquals(0.5, WindowGeometry.clampScale(-3), 0);
		assertEquals(4, WindowGeometry.clampScale(99), 0);
		assertEquals(new Dimension(270, 420), WindowGeometry.scaled(SIZE, 1.5));
	}

	@Test
	public void insideOnlyMovesWindowsThatStickOut()
	{
		Rectangle screen = new Rectangle(-3840, -443, 2560, 1440);
		assertEquals(new Rectangle(-2000, 100, 160, 78),
			WindowGeometry.inside(new Rectangle(-2000, 100, 160, 78), screen));
		assertEquals(new Rectangle(-1440, 919, 160, 78),
			WindowGeometry.inside(new Rectangle(-1290, 990, 160, 78), screen));
		assertEquals(new Rectangle(-3840, -443, 160, 78),
			WindowGeometry.inside(new Rectangle(-3900, -500, 160, 78), screen));
	}

	@Test
	public void growingWindowStaysOnScreenThenReturns()
	{
		List<Rectangle> screens = Collections.singletonList(new Rectangle(0, 0, 1000, 800));
		Point placed = new Point(800, 700);
		Rectangle grown = WindowGeometry.resized(placed, new Rectangle(800, 700, 160, 80), new Dimension(160, 300), screens);
		assertEquals(new Rectangle(800, 500, 160, 300), grown);
		assertEquals(new Rectangle(800, 700, 160, 80),
			WindowGeometry.resized(placed, grown, new Dimension(160, 80), screens));
	}

	@Test
	public void windowLeftHangingOffScreenIsNotMoved()
	{
		assertEquals(new Rectangle(950, 100, 160, 300), WindowGeometry.resized(new Point(950, 100),
			new Rectangle(950, 100, 160, 80), new Dimension(160, 300),
			Collections.singletonList(new Rectangle(0, 0, 1000, 800))));
	}
}
