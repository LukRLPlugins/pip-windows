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
import java.awt.Rectangle;
import javax.swing.JComponent;

/** What a part shows. It's given an area and the user's text size, and arranges itself to use the room it has. */
public abstract class PartPanel extends JComponent
{
	private double scale = 1;
	private Dimension area = new Dimension();

	/** @param scale the user's text size */
	public final void place(Rectangle bounds, double scale)
	{
		this.scale = scale;
		setBounds(bounds);
		Dimension now = new Dimension((int) Math.round(bounds.width / scale), (int) Math.round(bounds.height / scale));
		if (!now.equals(area))
		{
			area = now;
			areaChanged();
			repaint();
		}
	}

	/** How many pixels one unit takes up. */
	protected final double scale()
	{
		return scale;
	}

	/** The room there is, in units that don't depend on the text size. */
	protected final Dimension area()
	{
		return area;
	}

	/** Called when there's more or less room than before. */
	protected void areaChanged()
	{
	}
}
