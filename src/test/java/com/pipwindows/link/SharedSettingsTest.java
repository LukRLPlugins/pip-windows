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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.runelite.client.util.Filepath;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class SharedSettingsTest
{
	private static final SharedWindow WINDOW =
		new SharedWindow("INVENTORY@A,0,0,168,300,true", 10, -20, 1.25, "B", true, false);

	@Rule
	public final TemporaryFolder temporary = new TemporaryFolder();
	private final Gson gson = new Gson();
	private Path folder;

	@Before
	public void makeFolder()
	{
		folder = temporary.getRoot().toPath().resolve("plugin");
	}

	private SharedSettings load() throws IOException
	{
		return SharedSettings.load(gson, Filepath.Unchecked.getRooted(folder));
	}

	private void write(String json) throws IOException
	{
		Files.createDirectories(folder);
		Files.writeString(folder.resolve(SharedSettings.FILE), json);
	}

	@Test
	public void comesBackTheSame() throws IOException
	{
		assertNull(load());
		SharedSettings unarranged = new SharedSettings(true, null);
		unarranged.save(gson, Filepath.Unchecked.getRooted(folder));
		assertEquals(unarranged, load());

		SharedSettings arranged = new SharedSettings(false, WINDOW);
		arranged.save(gson, Filepath.Unchecked.getRooted(folder));
		assertEquals(arranged, load());
		try (Stream<Path> files = Files.list(folder))
		{
			assertEquals("nothing is left behind", 1, files.count());
		}
	}

	@Test
	public void aLayoutThatMakesNoSenseIsIgnored() throws IOException
	{
		write("{\"combined\":true,\"window\":{\"scale\":0}}");
		assertEquals(new SharedSettings(true, null), load());
	}

	@Test
	public void aBrokenFileIsAnError() throws IOException
	{
		write("");
		assertNull(load());
		write("{\"combined\":");
		try
		{
			load();
			fail();
		}
		catch (IOException e)
		{
			assertTrue(Files.exists(folder.resolve(SharedSettings.FILE)));
		}
	}
}
