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
import org.junit.Test;

public class FillAlertTest
{
	private static final int WARN_AT = 24;
	private final FillAlert alert = new FillAlert();

	@Test
	public void firstReadingNeverAlerts()
	{
		assertEquals(Fill.NORMAL, alert.update(28, WARN_AT));
		assertEquals(Fill.NORMAL, alert.update(28, WARN_AT));
		alert.reset();
		assertEquals(Fill.NORMAL, alert.update(28, WARN_AT));
	}

	@Test
	public void alertsOncePerLevel()
	{
		alert.update(23, WARN_AT);
		assertEquals(Fill.NEARLY_FULL, alert.update(24, WARN_AT));
		assertEquals(Fill.NORMAL, alert.update(25, WARN_AT));
		assertEquals(Fill.FULL, alert.update(28, WARN_AT));
		assertEquals(Fill.NORMAL, alert.update(28, WARN_AT));
	}

	@Test
	public void losingItemsDoesNotAlertButRearms()
	{
		alert.update(28, WARN_AT);
		assertEquals(Fill.NORMAL, alert.update(26, WARN_AT));
		assertEquals(Fill.FULL, alert.update(28, WARN_AT));
	}

	@Test
	public void jumpingStraightToFullOnlyReportsFull()
	{
		alert.update(0, WARN_AT);
		assertEquals(Fill.FULL, alert.update(28, WARN_AT));
	}
}
