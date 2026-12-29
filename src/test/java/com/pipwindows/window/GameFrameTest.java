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
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import org.junit.Test;

public class GameFrameTest
{
	private final JPanel display = new JPanel();
	private final GameFrame frame = new GameFrame(display, new Dimension(148, 48), new GameSkin());

	@Test
	public void frameSurroundsTheDisplayAndScalesWithIt()
	{
		assertEquals(new Dimension(160, 80), frame.baseSize());

		frame.setSize(320, 160);
		frame.doLayout();
		assertEquals(new Rectangle(12, 52, 296, 96), display.getBounds());
	}

	@Test
	public void titleTakesNoRoomWhenTheNameIsOff()
	{
		frame.configure(new Dimension(148, 48), false);
		assertEquals(new Dimension(160, 60), frame.baseSize());

		frame.setSize(160, 60);
		frame.doLayout();
		assertEquals(new Rectangle(6, 6, 148, 48), display.getBounds());
	}

	@Test
	public void trimRemovesTransparentMargins()
	{
		BufferedImage sprite = new BufferedImage(36, 36, BufferedImage.TYPE_INT_ARGB);
		sprite.setRGB(0, 15, 0xFF000000);
		sprite.setRGB(35, 20, 0xFF000000);

		BufferedImage trimmed = GameSkin.trim(sprite);
		assertEquals(36, trimmed.getWidth());
		assertEquals(6, trimmed.getHeight());
	}

	@Test
	public void trimKeepsFullyTransparentSprites()
	{
		assertEquals(4, GameSkin.trim(new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB)).getWidth());
	}
}
