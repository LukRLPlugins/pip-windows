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

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import net.runelite.api.ChatMessageType;

/** The filter tabs under the chat, which show the same messages as the game's tabs with the same names. */
enum ChatTab
{
	ALL("All"),
	/** Whatever doesn't belong to one of the tabs below, and group ironman broadcasts, which the game shows in both. */
	GAME("Game"),
	PUBLIC("Public", ChatMessageType.PUBLICCHAT, ChatMessageType.MODCHAT, ChatMessageType.AUTOTYPER,
		ChatMessageType.MODAUTOTYPER),
	PRIVATE("Private", ChatMessageType.PRIVATECHAT, ChatMessageType.PRIVATECHATOUT, ChatMessageType.MODPRIVATECHAT,
		ChatMessageType.LOGINLOGOUTNOTIFICATION),
	CHANNEL("Channel", ChatMessageType.FRIENDSCHAT, ChatMessageType.FRIENDSCHATNOTIFICATION,
		ChatMessageType.CHALREQ_FRIENDSCHAT),
	CLAN("Clan", ChatMessageType.CLAN_CHAT, ChatMessageType.CLAN_MESSAGE, ChatMessageType.CLAN_GUEST_CHAT,
		ChatMessageType.CLAN_GUEST_MESSAGE, ChatMessageType.CLAN_GIM_GROUP_WITH,
		ChatMessageType.CLAN_CREATION_INVITATION, ChatMessageType.CHALREQ_CLANCHAT),
	/** Called Group for group ironmen, whose group chat it also shows. */
	TRADE("Trade", ChatMessageType.TRADEREQ, ChatMessageType.TRADE, ChatMessageType.TRADE_SENT,
		ChatMessageType.CHALREQ_TRADE, ChatMessageType.CLAN_GIM_CHAT, ChatMessageType.CLAN_GIM_MESSAGE,
		ChatMessageType.CLAN_GIM_FORM_GROUP);

	/** Text that belongs to dialogue boxes rather than the chatbox. */
	private static final Set<ChatMessageType> NEVER_SHOWN = EnumSet.of(ChatMessageType.DIALOG, ChatMessageType.MESBOX,
		ChatMessageType.NPC_SAY, ChatMessageType.UNKNOWN);

	private final String label;
	private final Set<ChatMessageType> types = EnumSet.noneOf(ChatMessageType.class);

	ChatTab(String label, ChatMessageType... types)
	{
		this.label = label;
		this.types.addAll(Arrays.asList(types));
	}

	/** The tab with a name from another client, or null if there isn't one. */
	static ChatTab named(String name)
	{
		return Arrays.stream(values()).filter(tab -> tab.name().equals(name)).findFirst().orElse(null);
	}

	boolean shows(ChatMessageType type)
	{
		if (NEVER_SHOWN.contains(type))
		{
			return false;
		}
		return this == ALL || (this == GAME
			? type == ChatMessageType.CLAN_GIM_MESSAGE || Arrays.stream(values()).noneMatch(tab -> tab.types.contains(type))
			: types.contains(type));
	}

	/** @param inGroup whether the player is a group ironman */
	String label(boolean inGroup)
	{
		return this == TRADE && inGroup ? "Group" : label;
	}
}
