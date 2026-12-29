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
package com.pipwindows.skill;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.pipwindows.skill.SkillSession.State;
import org.junit.Test;

public class SkillSessionTest
{
	private static final int GRACE = 5;
	private final SkillSession session = new SkillSession();

	private boolean quietTicks(int count, int xp)
	{
		boolean stopped = false;
		for (int i = 0; i < count; i++)
		{
			stopped |= session.tick(xp, false, GRACE);
		}
		return stopped;
	}

	@Test
	public void neverAlertsBeforeStarting()
	{
		assertFalse(quietTicks(100, 1000));
		assertEquals(State.WAITING, session.state());
	}

	@Test
	public void alertsOnceAfterGraceThenRearms()
	{
		session.tick(1000, true, GRACE);
		assertFalse(quietTicks(GRACE, 1000));
		assertEquals(State.ACTIVE, session.state());
		assertTrue(session.tick(1000, false, GRACE));
		assertEquals(State.IDLE, session.state());
		assertFalse(quietTicks(50, 1000));

		session.tick(1000, true, GRACE);
		assertEquals(State.ACTIVE, session.state());
		assertTrue(quietTicks(GRACE + 1, 1000));
	}

	@Test
	public void gapsShorterThanGraceDoNotAlert()
	{
		for (int i = 0; i < 20; i++)
		{
			session.tick(1000, true, GRACE);
			assertFalse(quietTicks(GRACE, 1000));
		}
	}

	@Test
	public void xpAloneCountsAsActivity()
	{
		session.tick(1000, false, GRACE);
		session.tick(1025, false, GRACE);
		assertEquals(State.ACTIVE, session.state());
		assertEquals(25, session.gainedXp());
		assertTrue(quietTicks(GRACE + 1, 1025));
	}

	@Test
	public void xpGainedWhileSkippedIsNotCounted()
	{
		session.tick(1000, true, GRACE);
		assertTrue(session.hasGained(1025));
		session.skip(1025);
		assertFalse(session.hasGained(1025));
		session.tick(1050, true, GRACE);
		assertEquals(25, session.gainedXp());
	}

	@Test
	public void comingBackToASkippedSkillDoesNotAlert()
	{
		session.tick(1000, true, GRACE);
		session.skip(1000);
		assertFalse(quietTicks(100, 1000));
		assertEquals(State.WAITING, session.state());
	}

	@Test
	public void xpArrivingAtLoginIsNotAGain()
	{
		session.tick(0, false, GRACE);
		session.tick(5_000_000, false, GRACE);
		assertEquals(State.WAITING, session.state());
		assertEquals(0, session.gainedXp());
	}
}
