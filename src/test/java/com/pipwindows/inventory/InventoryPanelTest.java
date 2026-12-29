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

import org.junit.Test;

public class InventoryPanelTest
{
	@Test
	public void usesFourColumnsAtTheUsualSize()
	{
		assertEquals(4, InventoryPanel.columns(168, 252));
		assertEquals(1, InventoryPanel.itemScale(4, 168, 252), 0);
	}

	@Test
	public void fitsMoreItemsInAWiderSpace()
	{
		assertEquals(7, InventoryPanel.columns(300, 252));
		assertEquals(14, InventoryPanel.columns(600, 72));
	}

	@Test
	public void shrinksItemsOnlyWhenTheyCannotFit()
	{
		int columns = InventoryPanel.columns(126, 90);
		double scale = InventoryPanel.itemScale(columns, 126, 90);
		assertTrue(scale < 1 && scale > 0.4);
		assertEquals(1, InventoryPanel.itemScale(InventoryPanel.columns(2000, 2000), 2000, 2000), 0);
	}
}
