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
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import org.junit.Test;

public class FlasherTest
{
	private final List<Boolean> seen = Collections.synchronizedList(new ArrayList<>());

	@Test
	public void slowFlashTogglesThenStopsUnlit() throws Exception
	{
		CountDownLatch onOffOn = new CountDownLatch(3);
		Flasher[] flasher = new Flasher[1];
		SwingUtilities.invokeAndWait(() ->
		{
			flasher[0] = new Flasher(lit ->
			{
				seen.add(lit);
				onOffOn.countDown();
			});
			flasher[0].start(FlashStyle.SLOW);
		});
		assertTrue(onOffOn.await(10, TimeUnit.SECONDS));
		SwingUtilities.invokeAndWait(flasher[0]::stop);
		assertEquals(Arrays.asList(true, false, true), seen.subList(0, 3));
		assertEquals(false, seen.get(seen.size() - 1));
	}

	@Test
	public void solidStaysLitAndOffDoesNothing() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			Flasher flasher = new Flasher(seen::add);
			flasher.start(FlashStyle.OFF);
			assertEquals(false, flasher.isOn());
			flasher.stop();
			assertEquals(Collections.emptyList(), seen);
			flasher.start(FlashStyle.SOLID);
			assertEquals(Collections.singletonList(true), seen);
			assertEquals(true, flasher.isOn());
			flasher.stop();
			assertEquals(false, flasher.isOn());
			assertEquals(Arrays.asList(true, false), seen);
		});
	}
}
