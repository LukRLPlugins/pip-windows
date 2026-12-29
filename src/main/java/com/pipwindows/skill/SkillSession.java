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

/** Follows one skill tick by tick and spots when it stops. Use on the client thread only. */
final class SkillSession
{
	enum State
	{
		/** The skill hasn't been seen yet, so stopping can't be detected. */
		WAITING,
		ACTIVE,
		IDLE
	}

	private State state = State.WAITING;
	private int ticksSinceActive;
	private int lastXp;
	private int gainedXp;

	/**
	 * @param xp current total XP in the skill
	 * @param active whether the player is visibly doing the skill this tick
	 * @param graceTicks how many quiet ticks to allow between actions before calling it idle
	 * @return true if the skill has just stopped
	 */
	boolean tick(int xp, boolean active, int graceTicks)
	{
		// Total XP reads as 0 until the game has sent it, so the first real value is only a starting point
		int gain = lastXp > 0 ? Math.max(0, xp - lastXp) : 0;
		lastXp = xp;
		gainedXp += gain;

		if (active || gain > 0)
		{
			state = State.ACTIVE;
			ticksSinceActive = 0;
			return false;
		}

		ticksSinceActive++;
		if (state == State.ACTIVE && ticksSinceActive > graceTicks)
		{
			state = State.IDLE;
			return true;
		}
		return false;
	}

	/** Whether XP has gone up since the last tick. */
	boolean hasGained(int xp)
	{
		return lastXp > 0 && xp > lastXp;
	}

	/** Pauses while another skill is being watched, so coming back neither counts missed XP nor alerts. */
	void skip(int xp)
	{
		lastXp = xp;
		ticksSinceActive = 0;
		state = State.WAITING;
	}

	State state()
	{
		return state;
	}

	int ticksSinceActive()
	{
		return ticksSinceActive;
	}

	int gainedXp()
	{
		return gainedXp;
	}
}
