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
package com.pipwindows.link;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.StandardOpenOption;
import java.security.SecureRandom;
import net.runelite.client.util.Filepath;

/** A random key in the plugin's folder. Clients prove to each other that they can read it before sharing anything. */
public final class SecretFile
{
	private static final String NAME = "link-key";
	private static final int LENGTH = 64;

	private SecretFile()
	{
	}

	/** Reads the key, making it first if there's none yet. */
	public static String read(Filepath folder) throws IOException
	{
		folder.createDirectories();
		Filepath file = folder.joinSegment(NAME);
		if (!file.exists())
		{
			try
			{
				file.write(random().getBytes(StandardCharsets.US_ASCII), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
			}
			catch (FileAlreadyExistsException e)
			{
				// Another client made it just now
			}
		}
		try (BufferedReader reader = file.openBufferedReader())
		{
			String key = reader.readLine();
			if (key == null || key.length() != LENGTH)
			{
				throw new IOException("The key isn't complete");
			}
			return key;
		}
	}

	/** 32 random bytes as text. */
	static String random()
	{
		byte[] bytes = new byte[LENGTH / 2];
		new SecureRandom().nextBytes(bytes);
		return hex(bytes);
	}

	static String hex(byte[] bytes)
	{
		StringBuilder text = new StringBuilder();
		for (byte b : bytes)
		{
			text.append(String.format("%02x", b));
		}
		return text.toString();
	}
}
