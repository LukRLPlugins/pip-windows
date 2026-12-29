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

import net.runelite.api.gameval.AnimationID;
import org.junit.Test;

public class WatchedSkillTest
{
	@Test
	public void matchesOnlyItsOwnAnimations()
	{
		assertTrue(WatchedSkill.WOODCUTTING.isAnimation(AnimationID.HUMAN_WOODCUTTING_DRAGON_AXE));
		assertFalse(WatchedSkill.WOODCUTTING.isAnimation(AnimationID.HUMAN_MINING_RUNE_PICKAXE));
		assertTrue(WatchedSkill.MINING.isAnimation(AnimationID.HUMAN_MINING_RUNE_PICKAXE));
		assertTrue(WatchedSkill.CRAFTING.isAnimation(AnimationID.HUMAN_DIAMONDCUTTING));
	}

	@Test
	public void standingStillIsNeverActivity()
	{
		for (WatchedSkill skill : WatchedSkill.values())
		{
			assertFalse(skill.isAnimation(-1));
		}
	}

	@Test
	public void namesMatchTheGame()
	{
		assertEquals("Auto-detect", WatchedSkill.AUTO.toString());
		assertEquals("Woodcutting", WatchedSkill.WOODCUTTING.toString());
	}
}
