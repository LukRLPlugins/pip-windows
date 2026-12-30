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

import com.pipwindows.link.SkillStatus;
import com.pipwindows.share.AlertFile.Account;
import com.pipwindows.share.AlertFile.Reason;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Remembers when each account's alert began. */
final class AlertLog
{
	private static final int MS_PER_TICK = 600;
	private static final String NO_SKILL = "AUTO";

	private final Map<String, Account> accounts = new HashMap<>();

	/**
	 * @param status null if the skill isn't known yet
	 * @param idle whether the skill watch is alerting
	 * @param full whether the inventory is alerting
	 */
	Account update(String name, SkillStatus status, boolean idle, boolean full, long now)
	{
		String skill = status == null || NO_SKILL.equals(status.getSkill()) ? null : status.getSkill();
		// Stopping says more than being full, which is often why
		Reason reason = idle ? Reason.IDLE : full ? Reason.FULL : null;
		Account before = accounts.get(name);
		Long since = null;
		if (reason != null)
		{
			// The skill watch waits a moment before alerting, so count from when it really stopped
			since = before != null && before.getAlert() == reason ? before.getSince()
				: Long.valueOf(reason == Reason.IDLE && status != null ? now - (long) status.getTicksSinceActive() * MS_PER_TICK : now);
		}
		Account account = new Account(name, skill, reason, since);
		accounts.put(name, account);
		return account;
	}

	void keepOnly(Set<String> names)
	{
		accounts.keySet().retainAll(names);
	}
}
