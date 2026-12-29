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
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.stream.Collectors;
import net.runelite.api.ChatMessageType;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.JagexColors;
import org.junit.Test;

public class ChatTextTest
{
	private static final Image ICON = new BufferedImage(13, 13, BufferedImage.TYPE_INT_ARGB);
	private static final FontMetrics METRICS =
		new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).getGraphics().getFontMetrics(FontManager.getRunescapeFont());

	@Test
	public void addsNamesAndChannelsLikeTheGame()
	{
		assertEquals("Zezima: hi", text(format(ChatMessageType.PUBLICCHAT, "Zezima", null, "hi")));
		assertEquals("[Clan] Iron Man: hi", text(format(ChatMessageType.CLAN_CHAT, "Iron\u00A0Man", "Clan", "hi")));
		assertEquals("From Zezima: hi", text(format(ChatMessageType.PRIVATECHAT, "Zezima", null, "hi")));
		assertEquals("To Zezima: hi", text(format(ChatMessageType.PRIVATECHATOUT, "Zezima", null, "hi")));
		assertEquals("You catch a shark.", text(format(ChatMessageType.SPAM, "", null, "You catch a shark.")));
	}

	@Test
	public void readsColourAndIconTags()
	{
		List<ChatText.Piece> pieces = format(ChatMessageType.PUBLICCHAT, "<img=2>Luk", null,
			"a<col=ff0000>b</col>c<img=99><lt>");
		assertEquals(ICON, pieces.get(0).getIcon());
		assertEquals("Luk: abc<", text(pieces));
		assertEquals(JagexColors.CHAT_PUBLIC_TEXT_TRANSPARENT_BACKGROUND, pieces.get(2).getColor());
		assertEquals(Color.RED, pieces.get(3).getColor());
		assertEquals(JagexColors.CHAT_PUBLIC_TEXT_TRANSPARENT_BACKGROUND, pieces.get(4).getColor());
	}

	@Test
	public void survivesBrokenTagsAndMissingText()
	{
		assertEquals("a > b < c", text(format(ChatMessageType.GAMEMESSAGE, null, null, "a > b < c<col=zz><img=x>")));
		assertTrue(format(ChatMessageType.GAMEMESSAGE, null, null, null).isEmpty());
	}

	@Test
	public void wrapsAtSpacesAndKeepsEverything()
	{
		String message = "You manage to mine some runite ore and then keep on mining for a while longer";
		List<List<ChatText.Piece>> lines = ChatText.wrap(format(ChatMessageType.SPAM, "", null, message), METRICS, 150);
		assertTrue(lines.size() > 1);
		assertEquals(message, lines.stream().map(ChatTextTest::text).collect(Collectors.joining()));
		for (List<ChatText.Piece> line : lines.subList(0, lines.size() - 1))
		{
			assertTrue(text(line).endsWith(" "));
			assertFits(line, 150);
		}
	}

	@Test
	public void breaksWordsLongerThanALine()
	{
		String message = "hi wwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwww bye";
		List<List<ChatText.Piece>> lines = ChatText.wrap(format(ChatMessageType.SPAM, "", null, message), METRICS, 100);
		assertEquals(message, lines.stream().map(ChatTextTest::text).collect(Collectors.joining()));
		lines.forEach(line -> assertFits(line, 100));
	}

	private static List<ChatText.Piece> format(ChatMessageType type, String name, String sender, String message)
	{
		return ChatText.format(type, name, sender, message, false, number -> number == 2 ? ICON : null);
	}

	private static String text(List<ChatText.Piece> pieces)
	{
		return pieces.stream().map(ChatText.Piece::getText).collect(Collectors.joining());
	}

	private static void assertFits(List<ChatText.Piece> line, int width)
	{
		// A space at the end of a line can hang over, since it can't be seen
		int trailing = text(line).endsWith(" ") ? METRICS.charWidth(' ') : 0;
		assertTrue(line.stream().mapToInt(piece -> piece.width(METRICS)).sum() - trailing <= width);
	}
}
