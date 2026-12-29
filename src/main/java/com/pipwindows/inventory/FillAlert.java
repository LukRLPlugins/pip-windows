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

import com.pipwindows.inventory.InventorySnapshot.Fill;

/** Decides when the inventory has just become nearly full or full. Use on the client thread only. */
final class FillAlert
{
	private static final int UNKNOWN = -1;

	private int previous = UNKNOWN;

	/** Forgets the last reading, so an inventory that's already full at login doesn't alert. */
	void reset()
	{
		previous = UNKNOWN;
	}

	/**
	 * @return the level just reached by gaining items, or {@link Fill#NORMAL} if there's nothing to alert about
	 */
	Fill update(int used, int warnAt)
	{
		int before = previous;
		previous = used;
		if (before == UNKNOWN)
		{
			return Fill.NORMAL;
		}
		if (before < InventorySnapshot.SLOTS && used >= InventorySnapshot.SLOTS)
		{
			return Fill.FULL;
		}
		return before < warnAt && used >= warnAt ? Fill.NEARLY_FULL : Fill.NORMAL;
	}
}
