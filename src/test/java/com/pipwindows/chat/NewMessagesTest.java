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
package com.pipwindows.chat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NewMessagesTest
{
	private static final long SECOND = 1_000_000_000L;

	private final NewMessages messages = new NewMessages();

	@Test
	public void showsForFifteenSeconds()
	{
		assertFalse(messages.update(5, false, 0));
		assertTrue(messages.update(6, false, SECOND));
		assertTrue(messages.update(6, false, 15 * SECOND));
		assertFalse(messages.update(6, false, 17 * SECOND));
	}

	@Test
	public void firstMessageAfterAnEmptyChatCounts()
	{
		assertFalse(messages.update(-1, false, 0));
		assertTrue(messages.update(0, false, SECOND));
	}

	@Test
	public void ignoresMessagesAlreadySeenInTheGame()
	{
		messages.update(5, true, 0);
		assertFalse(messages.update(6, true, SECOND));
		assertFalse(messages.update(6, false, 2 * SECOND));
	}

	@Test
	public void changingTabDoesNotCountItsOldMessages()
	{
		messages.update(5, false, 0);
		messages.changeTab(SECOND);
		assertFalse(messages.update(9, false, 2 * SECOND));
		assertTrue(messages.update(10, false, 3 * SECOND));
	}
}
