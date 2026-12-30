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
package com.pipwindows.share;

import com.google.gson.Gson;
import com.pipwindows.link.SkillStatus;
import com.pipwindows.share.AlertFile.Account;
import com.pipwindows.share.AlertFile.Reason;
import java.util.Collections;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import org.junit.Test;

public class AlertLogTest
{
	private final AlertLog log = new AlertLog();

	private static SkillStatus fishing(int ticksSinceActive)
	{
		return new SkillStatus("FISHING", "AUTO", "IDLE", ticksSinceActive, 0, false);
	}

	@Test
	public void countsFromWhenTheSkillStopped()
	{
		assertEquals(new Account("Luk", "FISHING", Reason.IDLE, 97_000L), log.update("Luk", fishing(5), true, false, 100_000));
		// The start stays put as time passes
		assertEquals(new Account("Luk", "FISHING", Reason.IDLE, 97_000L), log.update("Luk", fishing(9), true, false, 102_500));
	}

	@Test
	public void aNewAlertStartsAgain()
	{
		log.update("Luk", fishing(5), true, false, 100_000);
		assertNull(log.update("Luk", fishing(0), false, false, 110_000).getAlert());
		assertEquals(Long.valueOf(197_000), log.update("Luk", fishing(5), true, false, 200_000).getSince());
	}

	@Test
	public void stoppingReplacesFull()
	{
		assertEquals(new Account("Luk", "FISHING", Reason.FULL, 100_000L), log.update("Luk", fishing(1), false, true, 100_000));
		assertEquals(new Account("Luk", "FISHING", Reason.IDLE, 100_000L), log.update("Luk", fishing(5), true, true, 103_000));
	}

	@Test
	public void accountsAreSeparateAndForgotten()
	{
		log.update("Luk", fishing(0), false, true, 1000);
		assertNull(log.update("Other", null, false, false, 2000).getAlert());
		log.keepOnly(Collections.singleton("Other"));
		assertEquals(Long.valueOf(3000), log.update("Luk", fishing(0), false, true, 3000).getSince());
	}

	@Test
	public void noSkillUntilOneIsSeen()
	{
		assertNull(log.update("Luk", new SkillStatus("AUTO", "AUTO", "WAITING", 0, 0, false), false, false, 0).getSkill());
	}

	@Test
	public void savedFormatStaysTheSame()
	{
		AlertFile file = new AlertFile(AlertFile.VERSION, 5, Collections.singletonList(log.update("Luk", fishing(5), true, false, 100_000)));
		assertEquals("{\"version\":1,\"updated\":5,\"accounts\":[{\"name\":\"Luk\",\"skill\":\"FISHING\",\"alert\":\"IDLE\",\"since\":97000}]}",
			new Gson().toJson(file));
	}
}
