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

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.client.util.Filepath;

/** The folder the clients share. Every file has one writer, and is replaced whole so that it's never read half written. */
final class LinkFolder implements Closeable
{
	private static final String LOCK = "window.lock";
	private static final String UNFINISHED = ".tmp";

	private final Filepath folder;
	private final FileChannel lock;

	LinkFolder(Filepath folder) throws IOException
	{
		this.folder = folder;
		folder.createDirectories();
		lock = folder.joinSegment(LOCK).openFileChannel(StandardOpenOption.CREATE, StandardOpenOption.WRITE);
	}

	/** Tries to become the one client that shows the window. The system lets go of it if the client crashes. */
	boolean tryLock() throws IOException
	{
		try
		{
			return lock.tryLock() != null;
		}
		catch (OverlappingFileLockException e)
		{
			// Something else in this same client has it
			return false;
		}
	}

	/** The names of the files other than the lock. */
	List<String> list() throws IOException
	{
		try (Stream<Filepath> files = folder.walk(1))
		{
			return files.filter(file -> !file.equals(folder))
				.map(Filepath::getFileName)
				.filter(name -> !name.equals(LOCK))
				.collect(Collectors.toList());
		}
	}

	/** How long ago a file was saved, in milliseconds. */
	long age(String name) throws IOException
	{
		// A time in the future means the clock was changed, so it says nothing about the file being recent
		return Math.abs(System.currentTimeMillis() - folder.joinSegment(name).getLastModifiedTime().toMillis());
	}

	String read(String name, int maxBytes) throws IOException
	{
		try (InputStream in = folder.joinSegment(name).openInputStream())
		{
			byte[] bytes = in.readNBytes(maxBytes + 1);
			if (bytes.length > maxBytes)
			{
				throw new IOException(name + " is too long");
			}
			return new String(bytes, StandardCharsets.UTF_8);
		}
	}

	/** @throws IOException also when another client is just reading it, so try again a moment later */
	void write(String name, String text) throws IOException
	{
		Filepath unfinished = folder.joinSegment(name + UNFINISHED);
		unfinished.write(text.getBytes(StandardCharsets.UTF_8));
		unfinished.moveTo(folder.joinSegment(name), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
	}

	void delete(String name) throws IOException
	{
		folder.joinSegment(name).deleteIfExists();
	}

	/** Also lets go of the lock. */
	@Override
	public void close() throws IOException
	{
		lock.close();
	}
}
