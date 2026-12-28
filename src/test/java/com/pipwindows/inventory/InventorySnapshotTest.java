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

import com.pipwindows.inventory.InventorySnapshot.Fill;
import java.awt.image.BufferedImage;
import org.junit.Test;

public class InventorySnapshotTest
{
	private static InventorySnapshot withItems(int count)
	{
		BufferedImage[] images = new BufferedImage[InventorySnapshot.SLOTS];
		// Fill from the end so gaps before items are covered too
		for (int i = 0; i < count; i++)
		{
			images[images.length - 1 - i] = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		}
		return new InventorySnapshot(images);
	}

	@Test
	public void countsOnlyUsedSlots()
	{
		assertEquals(0, InventorySnapshot.EMPTY.used());
		assertEquals(5, withItems(5).used());
		assertEquals(28, withItems(28).used());
	}

	@Test
	public void reportsFill()
	{
		assertEquals(Fill.NORMAL, withItems(23).fill(24));
		assertEquals(Fill.NEARLY_FULL, withItems(24).fill(24));
		assertEquals(Fill.NEARLY_FULL, withItems(27).fill(24));
		assertEquals(Fill.FULL, withItems(28).fill(24));
		assertEquals(Fill.FULL, withItems(28).fill(28));
	}
}
