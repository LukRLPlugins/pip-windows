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

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import lombok.Value;
import net.runelite.client.util.Filepath;

/**
 * What the shared window remembers between sessions. It's in a file and not RuneLite's settings, because the clients can use
 * different profiles, and they all show the same window.
 */
@Value
public class SharedSettings
{
	static final String FILE = "shared-window.json";
	private static final int MAX_BYTES = 64_000;

	/** Whether the user has accounts combined. */
	boolean combined;
	/** Null until it has been arranged. */
	SharedWindow window;

	/** @return null if nothing usable has been saved */
	public static SharedSettings load(Gson gson, Filepath folder) throws IOException
	{
		Filepath file = folder.joinSegment(FILE);
		if (!file.exists())
		{
			return null;
		}
		try (InputStream in = file.openInputStream())
		{
			String json = new String(in.readNBytes(MAX_BYTES), StandardCharsets.UTF_8);
			SharedSettings saved = gson.fromJson(json, SharedSettings.class);
			boolean usable = saved == null || saved.window == null || saved.window.isValid();
			return usable ? saved : new SharedSettings(saved.combined, null);
		}
		catch (JsonParseException e)
		{
			throw new IOException(e);
		}
	}

	/** Replaces the file whole, since another client may be reading or saving it. */
	public void save(Gson gson, Filepath folder) throws IOException
	{
		folder.createDirectories();
		Filepath unfinished = folder.joinSegment(FILE + "." + UUID.randomUUID() + ".tmp");
		try
		{
			unfinished.write(gson.toJson(this).getBytes(StandardCharsets.UTF_8));
			unfinished.moveTo(folder.joinSegment(FILE), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		}
		finally
		{
			unfinished.deleteIfExists();
		}
	}
}
