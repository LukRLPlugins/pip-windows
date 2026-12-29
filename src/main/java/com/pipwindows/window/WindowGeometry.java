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

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

/** Sizing and placement maths, kept free of real windows so it can be unit tested. */
final class WindowGeometry
{
	static final double MIN_SCALE = 0.5;
	static final double MAX_SCALE = 4;
	private static final int MIN_VISIBLE = 32;
	private static final int DEFAULT_MARGIN = 24;

	private WindowGeometry()
	{
	}

	static double clampScale(double scale)
	{
		return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
	}

	static Dimension scaled(Dimension base, double scale)
	{
		return new Dimension((int) Math.round(base.width * scale), (int) Math.round(base.height * scale));
	}

	/** Moves a window the shortest distance that puts it fully on the screen, favouring its top left corner. */
	static Rectangle inside(Rectangle window, Rectangle screen)
	{
		int x = Math.max(screen.x, Math.min(window.x, screen.x + screen.width - window.width));
		int y = Math.max(screen.y, Math.min(window.y, screen.y + screen.height - window.height));
		return new Rectangle(x, y, window.width, window.height);
	}

	/**
	 * Bounds for a window whose content changed size. It stays where the user put it unless it was fully on a
	 * screen and would now stick out, so it returns there once the content shrinks again.
	 */
	static Rectangle resized(Point placedAt, Rectangle current, Dimension size, List<Rectangle> screens)
	{
		Rectangle wanted = new Rectangle(placedAt, size);
		for (Rectangle screen : screens)
		{
			if (screen.contains(current))
			{
				return inside(wanted, screen);
			}
		}
		return wanted;
	}

	/** Places a drop-down below its window, or above if there's no room below. */
	static Rectangle dropDown(Rectangle window, Dimension size, Rectangle screen)
	{
		boolean fitsBelow = window.y + window.height + size.height <= screen.y + screen.height;
		int y = fitsBelow ? window.y + window.height : window.y - size.height;
		return inside(new Rectangle(new Point(window.x, y), size), screen);
	}

	/**
	 * Returns the saved location if enough of the window would be on a screen to grab it, otherwise the
	 * bottom right corner of the first screen (e.g. after a monitor is unplugged), moved left by defaultLeft.
	 */
	static Point place(Point saved, Dimension size, int defaultLeft, List<Rectangle> screens)
	{
		if (saved != null)
		{
			Rectangle window = new Rectangle(saved, size);
			for (Rectangle screen : screens)
			{
				Rectangle visible = screen.intersection(window);
				if (visible.width >= Math.min(MIN_VISIBLE, size.width) && visible.height >= Math.min(MIN_VISIBLE, size.height))
				{
					return saved;
				}
			}
		}

		Rectangle first = screens.get(0);
		return new Point(
			first.x + first.width - size.width - DEFAULT_MARGIN - defaultLeft,
			first.y + first.height - size.height - DEFAULT_MARGIN);
	}
}
