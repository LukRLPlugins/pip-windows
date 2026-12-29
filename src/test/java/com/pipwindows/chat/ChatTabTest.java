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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.pipwindows.window.GameSkin;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.runelite.api.ChatMessageType;
import org.junit.Test;

public class ChatTabTest
{
	@Test
	public void eachTabShowsItsOwnMessages()
	{
		assertTrue(ChatTab.PUBLIC.shows(ChatMessageType.PUBLICCHAT));
		assertTrue(ChatTab.PRIVATE.shows(ChatMessageType.PRIVATECHATOUT));
		assertTrue(ChatTab.CHANNEL.shows(ChatMessageType.FRIENDSCHAT));
		assertTrue(ChatTab.TRADE.shows(ChatMessageType.CLAN_GIM_CHAT));
		assertFalse(ChatTab.CLAN.shows(ChatMessageType.CLAN_GIM_MESSAGE));
		assertTrue(ChatTab.TRADE.shows(ChatMessageType.TRADEREQ));
		assertTrue(ChatTab.GAME.shows(ChatMessageType.SPAM));
		assertFalse(ChatTab.GAME.shows(ChatMessageType.PRIVATECHAT));
		assertFalse(ChatTab.PUBLIC.shows(ChatMessageType.CLAN_CHAT));
	}

	@Test
	public void everyMessageIsInAllAndOneOtherTabExceptGroupBroadcasts()
	{
		for (ChatMessageType type : ChatMessageType.values())
		{
			long tabs = Arrays.stream(ChatTab.values()).filter(tab -> tab.shows(type)).count();
			assertEquals(type.toString(), !ChatTab.ALL.shows(type) ? 0 : type == ChatMessageType.CLAN_GIM_MESSAGE ? 3 : 2,
				tabs);
		}
		assertFalse(ChatTab.ALL.shows(ChatMessageType.DIALOG));
	}

	@Test
	public void findsTheTabUnderThePointerAtAnyScale()
	{
		ChatPanel panel = new ChatPanel(new GameSkin(), room -> { });
		panel.place(new Rectangle(0, 0, ChatPanel.baseSize(6).width * 2, ChatPanel.baseSize(6).height * 2), 2);
		int bottom = panel.getHeight() - 5;
		assertEquals(ChatTab.ALL, panel.tabAt(new Point(3, bottom)));
		assertEquals(ChatTab.TRADE, panel.tabAt(new Point(panel.getWidth() - 3, bottom)));
		assertEquals(ChatTab.PRIVATE, panel.tabAt(new Point(panel.getWidth() / 2, bottom)));
		assertNull(panel.tabAt(new Point(3, panel.getHeight() - 45)));
	}

	@Test
	public void groupIronmenHaveAGroupTabInsteadOfTrade()
	{
		assertEquals("Group", ChatTab.TRADE.label(true));
		assertEquals("Trade", ChatTab.TRADE.label(false));
		assertEquals("Clan", ChatTab.CLAN.label(true));
	}

	@Test
	public void tabsTakeTwoRowsWhenNarrow()
	{
		List<Dimension> rooms = new ArrayList<>();
		ChatPanel panel = new ChatPanel(new GameSkin(), rooms::add);
		panel.place(new Rectangle(0, 0, 200, 200), 1);
		assertEquals(Arrays.asList(new Dimension(200, 160)), rooms);
		assertEquals(ChatTab.ALL, panel.tabAt(new Point(3, 165)));
		assertEquals(ChatTab.PRIVATE, panel.tabAt(new Point(197, 165)));
		assertEquals(ChatTab.CHANNEL, panel.tabAt(new Point(3, 195)));
		assertEquals(ChatTab.TRADE, panel.tabAt(new Point(197, 195)));
		assertNull(panel.tabAt(new Point(3, 155)));
	}
}
