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

import com.google.common.base.Strings;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Image;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Value;
import net.runelite.api.ChatMessageType;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.util.Text;

/** Turns chat messages into coloured lines like the game's, kept free of the client so it can be unit tested. */
final class ChatText
{
	private static final Pattern TAG = Pattern.compile("<([^<>]*)>");
	/** Hidden text the game puts before some messages: a combat achievement's number, or a mark on group ironman ones. */
	private static final Pattern HIDDEN_PREFIX = Pattern.compile("^(?:CA_ID:\\d+|p)?\\|");
	private static final int ICON_GAP = 1;

	/** Text in one colour, or an icon such as an ironman helmet. */
	@Value
	static class Piece
	{
		String text;
		Color color;
		Image icon;

		int width(FontMetrics metrics)
		{
			return icon == null ? metrics.stringWidth(text) : icon.getWidth(null) + ICON_GAP;
		}
	}

	private ChatText()
	{
	}

	/**
	 * @param time when the message arrived, or null to leave it out
	 * @param sender the channel's name, for messages sent in one
	 * @param opaque whether the game's chatbox has its solid light background, which uses darker colours
	 * @param icons finds the icon with a number, or null if there isn't one
	 */
	static List<Piece> format(String time, ChatMessageType type, String name, String sender, String message,
		boolean opaque, IntFunction<Image> icons)
	{
		Color plain = opaque ? Color.BLACK : Color.WHITE;
		Color body = bodyColor(type, opaque, plain);
		boolean isPrivate = false;
		String before = "";
		switch (type)
		{
			case PRIVATECHAT:
			case MODPRIVATECHAT:
				before = "From ";
				isPrivate = true;
				break;
			case PRIVATECHATOUT:
				before = "To ";
				isPrivate = true;
				break;
			default:
				break;
		}

		List<Piece> pieces = new ArrayList<>();
		if (time != null)
		{
			addText(pieces, time + " ", plain);
		}
		if ((isChannel(type) || isBroadcast(type)) && !Strings.isNullOrEmpty(sender))
		{
			parse(pieces, "[", plain, icons);
			parse(pieces, sender, opaque ? JagexColors.CHAT_FC_NAME_OPAQUE_BACKGROUND
				: JagexColors.CHAT_FC_NAME_TRANSPARENT_BACKGROUND, icons);
			parse(pieces, "] ", plain, icons);
		}
		if (isFromPlayer(type) && !Strings.isNullOrEmpty(name))
		{
			parse(pieces, before + name + ": ", isPrivate ? body : plain, icons);
		}
		parse(pieces, isChannel(type) || isBroadcast(type) ? withoutHiddenPrefix(message) : message, body, icons);
		return pieces;
	}

	private static boolean isFromPlayer(ChatMessageType type)
	{
		return ChatTab.PUBLIC.shows(type) || isChannel(type) || type == ChatMessageType.PRIVATECHAT
			|| type == ChatMessageType.PRIVATECHATOUT || type == ChatMessageType.MODPRIVATECHAT;
	}

	private static boolean isChannel(ChatMessageType type)
	{
		return type == ChatMessageType.FRIENDSCHAT || type == ChatMessageType.CLAN_CHAT
			|| type == ChatMessageType.CLAN_GUEST_CHAT || type == ChatMessageType.CLAN_GIM_CHAT;
	}

	/** Whether this is an announcement in a clan, such as a level up, rather than something a player said. */
	static boolean isBroadcast(ChatMessageType type)
	{
		return type == ChatMessageType.CLAN_MESSAGE || type == ChatMessageType.CLAN_GUEST_MESSAGE
			|| type == ChatMessageType.CLAN_GIM_MESSAGE;
	}

	static String withoutHiddenPrefix(String message)
	{
		return HIDDEN_PREFIX.matcher(Strings.nullToEmpty(message)).replaceFirst("");
	}

	/** The player a broadcast is about, which it starts with. Spaces inside names are non-breaking ones. */
	static String broadcastPlayer(String message)
	{
		String text = Text.removeTags(withoutHiddenPrefix(message)).trim();
		int end = text.indexOf(' ');
		return end < 0 ? text : text.substring(0, end);
	}

	private static Color bodyColor(ChatMessageType type, boolean opaque, Color plain)
	{
		switch (type)
		{
			case PUBLICCHAT:
			case MODCHAT:
			case AUTOTYPER:
			case MODAUTOTYPER:
				return opaque ? JagexColors.CHAT_PUBLIC_TEXT_OPAQUE_BACKGROUND
					: JagexColors.CHAT_PUBLIC_TEXT_TRANSPARENT_BACKGROUND;
			case PRIVATECHAT:
			case PRIVATECHATOUT:
			case MODPRIVATECHAT:
			case LOGINLOGOUTNOTIFICATION:
				return opaque ? JagexColors.CHAT_PRIVATE_MESSAGE_TEXT_OPAQUE_BACKGROUND
					: JagexColors.CHAT_PRIVATE_MESSAGE_TEXT_TRANSPARENT_BACKGROUND;
			case FRIENDSCHAT:
			case CLAN_CHAT:
			case CLAN_GUEST_CHAT:
			case CLAN_GIM_CHAT:
			case CLAN_MESSAGE:
			case CLAN_GUEST_MESSAGE:
			case CLAN_GIM_MESSAGE:
				return opaque ? JagexColors.CHAT_FC_TEXT_OPAQUE_BACKGROUND
					: JagexColors.CHAT_FC_TEXT_TRANSPARENT_BACKGROUND;
			default:
				return plain;
		}
	}

	/** Splits text at the game's formatting tags, ignoring any that aren't a colour, an icon or a number. */
	private static void parse(List<Piece> pieces, String text, Color normal, IntFunction<Image> icons)
	{
		String clean = Strings.nullToEmpty(text).replace('\u00A0', ' ').replace("<br>", " ");
		Matcher tag = TAG.matcher(clean);
		Map<String, Integer> numbers = new HashMap<>();
		Color color = normal;
		int from = 0;
		while (tag.find())
		{
			addText(pieces, clean.substring(from, tag.start()), color);
			from = tag.end();
			String name = tag.group(1);
			if (name.equals("lt") || name.equals("gt"))
			{
				addText(pieces, name.equals("lt") ? "<" : ">", color);
			}
			else if (name.equals("at"))
			{
				addText(pieces, "@", color);
			}
			else if (name.startsWith("int_"))
			{
				// <int_0=1234> sets a number, then <int_0:spacer> shows it as 1,234
				int equals = name.indexOf('=');
				int colon = name.indexOf(':');
				if (equals > 0)
				{
					numbers.put(name.substring(0, equals), number(name.substring(equals + 1), 10));
				}
				else if (colon > 0 && numbers.get(name.substring(0, colon)) != null)
				{
					addText(pieces, String.format(Locale.US, "%,d", numbers.get(name.substring(0, colon))), color);
				}
			}
			else if (name.startsWith("img="))
			{
				Integer number = number(name.substring(4), 10);
				Image icon = number == null ? null : icons.apply(number);
				if (icon != null)
				{
					pieces.add(new Piece("", color, icon));
				}
			}
			else if (name.startsWith("col="))
			{
				Integer rgb = number(name.substring(4), 16);
				color = rgb == null ? normal : new Color(rgb);
			}
			else if (name.equals("/col") || name.startsWith("col"))
			{
				// RuneLite's named colours, such as <colNORMAL>, follow the user's own chat colour settings
				color = normal;
			}
		}
		addText(pieces, clean.substring(from), color);
	}

	private static void addText(List<Piece> pieces, String text, Color color)
	{
		if (!text.isEmpty())
		{
			pieces.add(new Piece(text, color, null));
		}
	}

	private static Integer number(String text, int radix)
	{
		try
		{
			return Integer.parseInt(text, radix);
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}

	/** Breaks a message into lines at spaces, or inside a word that's too long for a line by itself. */
	static List<List<Piece>> wrap(List<Piece> message, FontMetrics metrics, int maxWidth)
	{
		List<List<Piece>> lines = new ArrayList<>();
		List<Piece> line = new ArrayList<>();
		List<Piece> word = new ArrayList<>();
		int lineWidth = 0;
		int wordWidth = 0;
		for (Piece piece : split(message))
		{
			int width = piece.width(metrics);
			boolean isSpace = piece.icon == null && piece.text.equals(" ");
			if (!isSpace && wordWidth + width > maxWidth)
			{
				// The word alone fills a line
				if (!line.isEmpty())
				{
					lines.add(line);
				}
				lines.add(word);
				line = new ArrayList<>();
				word = new ArrayList<>();
				lineWidth = 0;
				wordWidth = 0;
			}
			if (isSpace)
			{
				line.addAll(word);
				lineWidth += wordWidth;
				word = new ArrayList<>();
				wordWidth = 0;
				if (!line.isEmpty())
				{
					line.add(piece);
					lineWidth += width;
				}
				continue;
			}
			word.add(piece);
			wordWidth += width;
			if (!line.isEmpty() && lineWidth + wordWidth > maxWidth)
			{
				lines.add(line);
				line = new ArrayList<>();
				lineWidth = 0;
			}
		}
		line.addAll(word);
		if (!line.isEmpty())
		{
			lines.add(line);
		}
		return lines;
	}

	/** One piece per character, so lines can break anywhere they need to. */
	private static List<Piece> split(List<Piece> message)
	{
		List<Piece> characters = new ArrayList<>();
		for (Piece piece : message)
		{
			if (piece.icon != null)
			{
				characters.add(piece);
				continue;
			}
			for (int i = 0; i < piece.text.length(); i++)
			{
				characters.add(new Piece(piece.text.substring(i, i + 1), piece.color, null));
			}
		}
		return characters;
	}
}
