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

import java.awt.image.BufferedImage;
import java.util.Arrays;

/** An unchanging copy of the inventory, built on the client thread and painted on the Swing thread. */
final class InventorySnapshot
{
	static final int SLOTS = 28;
	static final InventorySnapshot EMPTY = new InventorySnapshot(new BufferedImage[0]);

	enum Fill
	{
		NORMAL,
		NEARLY_FULL,
		FULL
	}

	private final BufferedImage[] images;
	private final int used;

	/**
	 * @param images one image per slot, null where the slot is empty
	 */
	InventorySnapshot(BufferedImage[] images)
	{
		this.images = Arrays.copyOf(images, SLOTS);
		this.used = (int) Arrays.stream(this.images).filter(i -> i != null).count();
	}

	BufferedImage image(int slot)
	{
		return images[slot];
	}

	int used()
	{
		return used;
	}

	Fill fill(int warnAt)
	{
		if (used >= SLOTS)
		{
			return Fill.FULL;
		}
		return used >= warnAt ? Fill.NEARLY_FULL : Fill.NORMAL;
	}
}
