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
package com.pipwindows.window;

import java.util.function.Consumer;
import javax.swing.Timer;

/** Turns a highlight on and off until stopped. Use on the Swing thread only. */
public class Flasher
{
	// Under one full flash per second, well below the 3 per second photosensitivity guideline
	private static final int TOGGLE_MS = 600;

	private final Consumer<Boolean> highlight;
	private final Timer timer = new Timer(TOGGLE_MS, e -> set(!this.lit));
	private boolean lit;
	private boolean on;

	/**
	 * @param highlight called with true to show the highlight and false to hide it
	 */
	public Flasher(Consumer<Boolean> highlight)
	{
		this.highlight = highlight;
	}

	public void start(FlashStyle style)
	{
		stop();
		if (style == FlashStyle.OFF)
		{
			return;
		}
		on = true;
		set(true);
		if (style == FlashStyle.SLOW)
		{
			timer.start();
		}
	}

	public void stop()
	{
		timer.stop();
		on = false;
		if (lit)
		{
			set(false);
		}
	}

	/** Whether it's been started, even while a slow flash is between highlights. */
	boolean isOn()
	{
		return on;
	}

	private void set(boolean lit)
	{
		this.lit = lit;
		highlight.accept(lit);
	}
}
