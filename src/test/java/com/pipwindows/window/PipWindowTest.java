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
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.Assume;
import org.junit.Test;

public class PipWindowTest
{
	@Test
	public void resetGoesBackToTheDefaultPlaceAndSize() throws Exception
	{
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() ->
		{
			JPanel content = new JPanel();
			Dimension size = new Dimension(160, 80);
			List<Object> saved = new ArrayList<>();
			PipWindow window = new PipWindow(content, size, null, 1, (p, s) -> saved.addAll(Arrays.asList(p, s)));
			try
			{
				Rectangle atFirst = SwingUtilities.getWindowAncestor(content).getBounds();
				window.restore(new Point(50, 60), 2);
				window.reset();
				assertEquals(atFirst, SwingUtilities.getWindowAncestor(content).getBounds());
				assertEquals(Arrays.asList(atFirst.getLocation(), 1.0), saved);
			}
			finally
			{
				window.dispose();
			}
		});
	}

	@Test
	public void restoreMovesAndResizesForTheNextCharacter() throws Exception
	{
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() ->
		{
			JPanel content = new JPanel();
			PipWindow window = new PipWindow(content, new Dimension(160, 80), new Point(50, 60), 1, (p, s) -> { });
			try
			{
				assertEquals(new Point(50, 60), SwingUtilities.getWindowAncestor(content).getLocation());

				window.restore(new Point(200, 220), 1.5);
				assertEquals(new Point(200, 220), SwingUtilities.getWindowAncestor(content).getLocation());
				assertEquals(new Dimension(240, 120), SwingUtilities.getWindowAncestor(content).getSize());

				window.resizeTo(new Dimension(200, 100), true, false);
				assertEquals(new Rectangle(140, 220, 300, 150), SwingUtilities.getWindowAncestor(content).getBounds());
			}
			finally
			{
				window.dispose();
			}
		});
	}
}
