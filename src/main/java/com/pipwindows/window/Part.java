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

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** A piece of the window that can be shown and arranged: one kind of display, for one account. */
@Getter
@EqualsAndHashCode
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class Part implements Comparable<Part>
{
	/** Their names are saved in layouts, so never change them. */
	@RequiredArgsConstructor
	public enum Kind
	{
		INVENTORY("Inventory", 0, true),
		SKILL("Skill watch", 288, true),
		/** Off at first, because it can show private messages on top of other programs. */
		CHAT("Chat", 344, false);

		private final String label;
		final int defaultTop;
		final boolean shownAtFirst;
	}

	private static final String SEPARATOR = "@";
	/** Stands for the account in shared layouts, since there's one chat and the user picks whose it shows. */
	private static final String ANY_ACCOUNT = "*";
	private static final Comparator<Part> ORDER = Comparator.comparing(Part::getAccount).thenComparing(Part::getKind);

	public static final Part INVENTORY = new Part("", Kind.INVENTORY);
	public static final Part SKILL = new Part("", Kind.SKILL);
	public static final Part CHAT = new Part("", Kind.CHAT);
	/** The parts for this client's own account, which are always there. */
	static final List<Part> OWN = Collections.unmodifiableList(Arrays.asList(INVENTORY, SKILL, CHAT));

	/** The character's name, or empty for this client's own account. */
	private final String account;
	private final Kind kind;

	/** A part for an account in another client. */
	public static Part of(Kind kind, String account)
	{
		return new Part(account, kind);
	}

	boolean isOwn()
	{
		return account.isEmpty();
	}

	/**
	 * Reads a part from a saved layout.
	 *
	 * @param ownName this client's character in a layout shared between clients, or null for one that isn't
	 * @throws IllegalArgumentException if there's no such part
	 */
	static Part parse(String text, String ownName)
	{
		int split = text.indexOf(SEPARATOR);
		if (split < 0 != (ownName == null))
		{
			throw new IllegalArgumentException(text);
		}
		if (split < 0)
		{
			return new Part("", Kind.valueOf(text));
		}
		String account = text.substring(split + 1);
		if (account.isEmpty())
		{
			throw new IllegalArgumentException(text);
		}
		Kind kind = Kind.valueOf(text.substring(0, split));
		if (kind == Kind.CHAT)
		{
			if (!account.equals(ANY_ACCOUNT))
			{
				throw new IllegalArgumentException(text);
			}
			return CHAT;
		}
		return new Part(account.equals(ownName) ? "" : account, kind);
	}

	/** The opposite of {@link #parse}, or null if the part doesn't belong in that layout. */
	String save(String ownName)
	{
		if (ownName == null)
		{
			return isOwn() ? kind.name() : null;
		}
		if (kind == Kind.CHAT)
		{
			return kind.name() + SEPARATOR + ANY_ACCOUNT;
		}
		String name = isOwn() ? ownName : account;
		return name.isEmpty() ? null : kind.name() + SEPARATOR + name;
	}

	@Override
	public int compareTo(Part other)
	{
		return ORDER.compare(this, other);
	}

	@Override
	public String toString()
	{
		return kind.label;
	}
}
