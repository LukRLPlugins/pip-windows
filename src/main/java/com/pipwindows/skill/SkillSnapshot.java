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

import com.pipwindows.skill.SkillSession.State;
import java.awt.image.BufferedImage;
import lombok.Value;

/** An unchanging copy of the watched skill's status, built on the client thread and painted on the Swing thread. */
@Value
class SkillSnapshot
{
	private static final double SECONDS_PER_TICK = 0.6;

	String name;
	BufferedImage icon;
	State state;
	int ticksSinceActive;
	int gainedXp;
	boolean inventoryFull;

	String status()
	{
		switch (state)
		{
			case ACTIVE:
				return "Active";
			case IDLE:
				int seconds = (int) (ticksSinceActive * SECONDS_PER_TICK);
				return String.format("Idle %d:%02d", seconds / 60, seconds % 60);
			default:
				return "Waiting to start";
		}
	}

	String detail()
	{
		return state == State.IDLE && inventoryFull ? "Inventory full" : String.format("+%,d XP", gainedXp);
	}
}
