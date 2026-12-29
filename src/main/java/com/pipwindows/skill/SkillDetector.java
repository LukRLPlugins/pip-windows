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

import java.util.Set;

/** Works out which skill the player is doing when the window is set to auto-detect. */
final class SkillDetector
{
	private SkillDetector()
	{
	}

	/**
	 * XP alone never switches skill, because lamps, quests and tools like the infernal axe give XP in skills the
	 * player isn't doing.
	 *
	 * @param current the skill being shown, or AUTO if none has been seen yet
	 * @param doing the skills the player's animation fits. Some animations are shared, e.g. using a furnace
	 * @param gaining the skills that gained XP this tick
	 */
	static WatchedSkill detect(WatchedSkill current, Set<WatchedSkill> doing, Set<WatchedSkill> gaining)
	{
		if (doing.size() == 1)
		{
			return doing.iterator().next();
		}
		if (doing.contains(current) && gaining.contains(current))
		{
			return current;
		}
		for (WatchedSkill skill : doing)
		{
			if (gaining.contains(skill))
			{
				return skill;
			}
		}
		return current;
	}
}
