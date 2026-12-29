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

import static com.pipwindows.skill.WatchedSkill.AUTO;
import static com.pipwindows.skill.WatchedSkill.CRAFTING;
import static com.pipwindows.skill.WatchedSkill.MINING;
import static com.pipwindows.skill.WatchedSkill.SMITHING;
import static com.pipwindows.skill.WatchedSkill.WOODCUTTING;
import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import org.junit.Test;

public class SkillDetectorTest
{
	private static Set<WatchedSkill> skills(WatchedSkill... skills)
	{
		Set<WatchedSkill> set = EnumSet.noneOf(WatchedSkill.class);
		set.addAll(Arrays.asList(skills));
		return set;
	}

	@Test
	public void followsTheAnimation()
	{
		assertEquals(WOODCUTTING, SkillDetector.detect(AUTO, skills(WOODCUTTING), skills()));
		assertEquals(MINING, SkillDetector.detect(WOODCUTTING, skills(MINING), skills()));
	}

	@Test
	public void keepsTheLastSkillWhenThePlayerStops()
	{
		assertEquals(WOODCUTTING, SkillDetector.detect(WOODCUTTING, skills(), skills()));
	}

	@Test
	public void xpAloneDoesNotSwitch()
	{
		assertEquals(WOODCUTTING, SkillDetector.detect(WOODCUTTING, skills(), skills(MINING)));
		assertEquals(MINING, SkillDetector.detect(MINING, skills(MINING), skills(MINING, SMITHING)));
	}

	@Test
	public void sharedAnimationsWaitForXp()
	{
		assertEquals(AUTO, SkillDetector.detect(AUTO, skills(SMITHING, CRAFTING), skills()));
		assertEquals(CRAFTING, SkillDetector.detect(AUTO, skills(SMITHING, CRAFTING), skills(CRAFTING)));
		assertEquals(CRAFTING, SkillDetector.detect(SMITHING, skills(SMITHING, CRAFTING), skills(CRAFTING)));
		assertEquals(SMITHING, SkillDetector.detect(SMITHING, skills(SMITHING, CRAFTING), skills()));
	}
}
