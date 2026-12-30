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
import com.pipwindows.PipWindowsConfig;
import com.pipwindows.window.GameSkin;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.FriendsChatManager;
import net.runelite.api.FriendsChatMember;
import net.runelite.api.FriendsChatRank;
import net.runelite.api.IndexedSprite;
import net.runelite.api.MessageNode;
import net.runelite.api.clan.ClanChannel;
import net.runelite.api.clan.ClanID;
import net.runelite.api.clan.ClanMember;
import net.runelite.api.clan.ClanRank;
import net.runelite.api.clan.ClanSettings;
import net.runelite.api.clan.ClanTitle;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ChatIconManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.Text;

/**
 * Draws the latest chat messages from the game's list of them. Use on the client thread only,
 * except where noted.
 */
@Singleton
class ChatCapture
{
	static final int USUAL_WIDTH = 300;
	private static final int LINE_HEIGHT = 14;
	static final int PADDING = 8;
	/** A little more than the parchment sprite's border, which must not stretch over the text. */
	private static final int PARCHMENT_BORDER = 10;
	private static final String DEFAULT_TIME_FORMAT = "[HH:mm]";
	private static final Color PLAIN_BACKGROUND = new Color(0xC8B99C);
	private static final Color SEE_THROUGH_BACKGROUND = new Color(0, 0, 0, 90);

	@Inject
	private Client client;

	@Inject
	private PipWindowsConfig config;

	@Inject
	private GameSkin skin;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ChatIconManager chatIconManager;

	private String timeFormat;
	private SimpleDateFormat timeFormatter;

	/** The height that some lines need. */
	static int height(int lines)
	{
		return lines * LINE_HEIGHT + PADDING * 2;
	}

	/** The newest message that would be shown, or -1 if there are none. Newer messages have higher numbers. */
	int newestId(ChatTab tab)
	{
		List<MessageNode> messages = newestFirst(tab);
		return messages.isEmpty() ? -1 : messages.get(0).getId();
	}

	/** Whether the game's chatbox has its solid light background. */
	boolean isOpaque()
	{
		return !client.isResized() || client.getVarbitValue(VarbitID.CHATBOX_TRANSPARENCY) == 0;
	}

	/** Whether the player is a group ironman. */
	boolean isInGroup()
	{
		// 4 to 6 are the kinds of group ironman
		int ironman = client.getVarbitValue(VarbitID.IRONMAN);
		return ironman >= 4 && ironman <= 6;
	}

	/** Draws as many of the latest messages as fit. */
	BufferedImage draw(ChatTab tab, Dimension size)
	{
		return withBackground(drawText(tab, size), isOpaque());
	}

	/** Like {@link #draw}, but see-through apart from the messages. */
	BufferedImage drawText(ChatTab tab, Dimension size)
	{
		boolean opaque = isOpaque();
		Font font = FontManager.getRunescapeFont();
		int rows = (size.height - PADDING * 2) / LINE_HEIGHT;
		BufferedImage image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try
		{
			FontMetrics metrics = g.getFontMetrics(font);
			List<List<ChatText.Piece>> lines = new ArrayList<>();
			for (MessageNode message : newestFirst(tab))
			{
				if (lines.size() >= rows)
				{
					break;
				}
				lines.addAll(0, ChatText.wrap(format(message, opaque), metrics, size.width - PADDING * 2));
			}
			paint(g, lines.subList(Math.max(0, lines.size() - rows), lines.size()), font, size.height, !opaque);
			return image;
		}
		finally
		{
			g.dispose();
		}
	}

	private List<MessageNode> newestFirst(ChatTab tab)
	{
		List<MessageNode> messages = new ArrayList<>();
		if (client.getMessages() != null)
		{
			for (MessageNode message : client.getMessages())
			{
				if (tab.shows(message.getType()))
				{
					messages.add(message);
				}
			}
		}
		messages.sort(Comparator.comparingInt(MessageNode::getId).reversed());
		return messages;
	}

	private List<ChatText.Piece> format(MessageNode message, boolean opaque)
	{
		// Set when RuneLite or a plugin has rewritten the message, such as the answer to !lvl
		String rewritten = message.getRuneLiteFormatMessage();
		String text = rewritten != null ? rewritten : message.getValue();
		String name = message.getName();
		String rank = rankTag(message);
		if (!ChatText.isBroadcast(message.getType()))
		{
			name = rank + Strings.nullToEmpty(name);
		}
		else if (text != null && !text.contains(rank))
		{
			// Other plugins may already have added the rank to a broadcast
			text = rank + ChatText.withoutHiddenPrefix(text);
		}
		return ChatText.format(time(message), message.getType(), name, channel(message), text, opaque, this::icon);
	}

	/** When a message arrived, in the format chosen in RuneLite's Timestamps plugin. */
	private String time(MessageNode message)
	{
		if (!config.chatTimestamps())
		{
			return null;
		}
		String format = configManager.getConfiguration("timestamp", "format");
		if (timeFormatter == null || !Objects.equals(format, timeFormat))
		{
			timeFormat = format;
			timeFormatter = timeFormatter(format);
		}
		return timeFormatter.format(new Date(message.getTimestamp() * 1000L));
	}

	static SimpleDateFormat timeFormatter(String format)
	{
		try
		{
			return new SimpleDateFormat(format == null ? DEFAULT_TIME_FORMAT : format);
		}
		catch (IllegalArgumentException e)
		{
			return new SimpleDateFormat(DEFAULT_TIME_FORMAT);
		}
	}

	/** The channel a message was sent in. Broadcasts don't say, so it's looked up for them. */
	private String channel(MessageNode message)
	{
		ClanChannel channel;
		switch (message.getType())
		{
			case CLAN_MESSAGE:
				channel = client.getClanChannel(ClanID.CLAN);
				break;
			case CLAN_GUEST_MESSAGE:
				channel = client.getGuestClanChannel();
				break;
			case CLAN_GIM_MESSAGE:
				ClanSettings group = client.getClanSettings(ClanID.GROUP_IRONMAN);
				return group == null ? null : group.getName();
			default:
				return message.getSender();
		}
		return channel == null ? null : channel.getName();
	}

	/** The tag for the icon of a player's rank in the channel, or nothing if they have none. */
	private String rankTag(MessageNode message)
	{
		int icon;
		switch (message.getType())
		{
			case FRIENDSCHAT:
				icon = friendsChatIcon(message.getName());
				break;
			case CLAN_CHAT:
			case CLAN_MESSAGE:
				icon = clanIcon(client.getClanSettings(ClanID.CLAN), message);
				break;
			case CLAN_GUEST_CHAT:
			case CLAN_GUEST_MESSAGE:
				icon = clanIcon(client.getGuestClanSettings(), message);
				break;
			default:
				// Group ironman chat has no ranks
				return "";
		}
		return icon < 0 ? "" : "<img=" + icon + ">";
	}

	private int friendsChatIcon(String name)
	{
		FriendsChatManager friendsChat = client.getFriendsChatManager();
		FriendsChatMember member = friendsChat == null || name == null
			? null : friendsChat.findByName(Text.toJagexName(Text.removeTags(name)));
		return member == null || member.getRank() == null || member.getRank() == FriendsChatRank.UNRANKED
			? -1 : chatIconManager.getIconNumber(member.getRank());
	}

	private int clanIcon(ClanSettings clan, MessageNode message)
	{
		boolean broadcast = ChatText.isBroadcast(message.getType());
		String name = broadcast ? ChatText.broadcastPlayer(message.getValue()) : message.getName();
		if (clan == null || Strings.isNullOrEmpty(name))
		{
			return -1;
		}
		ClanMember member = clan.findMember(Text.toJagexName(Text.removeTags(name)));
		if (member == null && broadcast)
		{
			// Not about a player, such as the message on joining the channel
			return -1;
		}
		ClanTitle title = clan.titleForRank(member == null ? ClanRank.GUEST : member.getRank());
		return title == null ? -1 : chatIconManager.getIconNumber(title);
	}

	private Image icon(int number)
	{
		IndexedSprite[] icons = client.getModIcons();
		return icons == null || number < 0 || number >= icons.length || icons[number] == null
			? null : image(icons[number]);
	}

	static BufferedImage image(IndexedSprite sprite)
	{
		if (sprite.getWidth() <= 0 || sprite.getHeight() <= 0)
		{
			return null;
		}
		BufferedImage image = new BufferedImage(sprite.getWidth(), sprite.getHeight(), BufferedImage.TYPE_INT_ARGB);
		byte[] pixels = sprite.getPixels();
		int[] palette = sprite.getPalette();
		for (int i = 0; i < pixels.length; i++)
		{
			// Colour 0 means transparent
			if (pixels[i] != 0)
			{
				image.setRGB(i % sprite.getWidth(), i / sprite.getWidth(), 0xFF000000 | palette[pixels[i] & 0xFF]);
			}
		}
		return image;
	}

	/** Puts the chatbox's background behind drawn messages. Safe on any thread. */
	BufferedImage withBackground(BufferedImage messages, boolean opaque)
	{
		BufferedImage image = new BufferedImage(messages.getWidth(), messages.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try
		{
			paintBackground(g, image, opaque);
			g.drawImage(messages, 0, 0, null);
			return image;
		}
		finally
		{
			g.dispose();
		}
	}

	private void paintBackground(Graphics2D g, BufferedImage image, boolean opaque)
	{
		BufferedImage parchment = skin.get(GameSkin.CHAT_BACKGROUND);
		if (opaque && parchment != null)
		{
			paintParchment(g, parchment, image.getWidth(), image.getHeight());
			return;
		}
		g.setColor(opaque ? PLAIN_BACKGROUND : SEE_THROUGH_BACKGROUND);
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
	}

	/** Stretches only the middle of the parchment, so its border stays within the padding however many lines there are. */
	static void paintParchment(Graphics2D g, BufferedImage parchment, int width, int height)
	{
		int[] fromX = {0, PARCHMENT_BORDER, parchment.getWidth() - PARCHMENT_BORDER, parchment.getWidth()};
		int[] fromY = {0, PARCHMENT_BORDER, parchment.getHeight() - PARCHMENT_BORDER, parchment.getHeight()};
		int[] toX = {0, PADDING, width - PADDING, width};
		int[] toY = {0, PADDING, height - PADDING, height};
		for (int row = 0; row < 3; row++)
		{
			for (int column = 0; column < 3; column++)
			{
				g.drawImage(parchment, toX[column], toY[row], toX[column + 1], toY[row + 1],
					fromX[column], fromY[row], fromX[column + 1], fromY[row + 1], null);
			}
		}
	}

	/** Paints the lines at the bottom, leaving any spare room above them as the game does. */
	private static void paint(Graphics2D g, List<List<ChatText.Piece>> lines, Font font, int height, boolean shadow)
	{
		g.setFont(font);
		FontMetrics metrics = g.getFontMetrics();
		int baseline = height - PADDING - (lines.size() - 1) * LINE_HEIGHT - 3;
		for (List<ChatText.Piece> line : lines)
		{
			int x = PADDING;
			for (ChatText.Piece piece : line)
			{
				if (piece.getIcon() != null)
				{
					g.drawImage(piece.getIcon(), x, baseline - piece.getIcon().getHeight(null) + 1, null);
				}
				else if (shadow)
				{
					GameSkin.drawText(g, piece.getText(), font, piece.getColor(), x, baseline);
				}
				else
				{
					g.setColor(piece.getColor());
					g.drawString(piece.getText(), x, baseline);
				}
				x += piece.width(metrics);
			}
			baseline += LINE_HEIGHT;
		}
	}
}
