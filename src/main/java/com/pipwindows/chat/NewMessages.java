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

/** Works out whether a message arrived recently enough to pop the window up. Use on the client thread only. */
final class NewMessages
{
	private static final long SHOW_NANOS = 15_000_000_000L;
	private static final int UNKNOWN = -2;

	private int newest = UNKNOWN;
	private boolean showing;
	private long shownSince;

	/** Forgets everything, so messages from before now don't count as new. */
	void reset()
	{
		newest = UNKNOWN;
		showing = false;
	}

	/** Keeps the window up a little longer, but doesn't count the new tab's older messages as new. */
	void changeTab(long now)
	{
		newest = UNKNOWN;
		shownSince = now;
	}

	/**
	 * @param newestId the newest message's number, which goes up with each message, or -1 if there are none
	 * @param seenInGame whether the user is looking at the game, so already sees its messages
	 * @return whether there's a new message to show
	 */
	boolean update(int newestId, boolean seenInGame, long now)
	{
		if (seenInGame)
		{
			showing = false;
		}
		else if (newest != UNKNOWN && newestId > newest)
		{
			showing = true;
			shownSince = now;
		}
		else if (now - shownSince > SHOW_NANOS)
		{
			showing = false;
		}
		newest = newestId;
		return showing;
	}
}
