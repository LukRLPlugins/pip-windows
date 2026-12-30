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

import com.pipwindows.link.ChatPicture;
import com.pipwindows.link.ChatRequest;
import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.ClientTick;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.ui.ClientUI;

/** Draws this account's chat for the client that has the shared window, but only while that one asks for it. */
@Singleton
public class ChatLender
{
	private static final long DRAW_INTERVAL_NANOS = 200_000_000L;

	@Inject
	private Client client;

	@Inject
	private ClientUI clientUi;

	@Inject
	private ChatCapture capture;

	@Inject
	private ChatDisplay chatDisplay;

	private volatile ChatRequest request = ChatRequest.NONE;
	private volatile Consumer<Supplier<ChatPicture>> onDrawn = chat -> { };

	// Client thread only
	private final NewMessages newMessages = new NewMessages();
	private ChatRequest answered = ChatRequest.NONE;
	private ChatTab drawnTab;
	private int[] drawn;
	private boolean hadNew;
	private long lastDrawn;

	/** @param onDrawn called with what makes the picture, which takes a moment so it's best done on another thread */
	public void setOnDrawn(Consumer<Supplier<ChatPicture>> onDrawn)
	{
		this.onDrawn = onDrawn;
	}

	/** Starts or stops sending the chat. Use on the Swing thread only. */
	public void lend(ChatRequest asked)
	{
		ChatTab picked = ChatTab.named(asked.getTab());
		if (picked != null)
		{
			chatDisplay.pick(picked);
		}
		request = asked;
	}

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		ChatRequest asked = request;
		if (asked.isNone())
		{
			answered = asked;
			drawn = null;
			return;
		}
		// Compared by identity, so that being asked for the same thing again sends it again
		boolean changed = asked != answered;
		long now = System.nanoTime();
		if (client.getGameState() != GameState.LOGGED_IN || !changed && now - lastDrawn < DRAW_INTERVAL_NANOS)
		{
			return;
		}
		if (answered.isNone())
		{
			// Messages from before it was asked aren't new
			newMessages.reset();
		}
		answered = asked;
		lastDrawn = now;

		ChatTab tab = chatDisplay.tab();
		if (tab != drawnTab)
		{
			newMessages.changeTab(now);
		}
		boolean hasNew = newMessages.update(capture.newestId(tab), clientUi.isFocused(), now);
		BufferedImage image = capture.drawText(tab, new Dimension(asked.getWidth(), asked.getHeight()));
		int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
		if (changed || tab != drawnTab || hasNew != hadNew || !Arrays.equals(pixels, drawn))
		{
			drawnTab = tab;
			hadNew = hasNew;
			drawn = pixels;
			boolean opaque = capture.isOpaque();
			boolean inGroup = capture.isInGroup();
			onDrawn.accept(() -> ChatPicture.of(image, tab.name(), opaque, inGroup, hasNew));
		}
	}
}
