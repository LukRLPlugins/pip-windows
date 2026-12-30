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

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import lombok.Value;

/**
 * An account's chat, drawn by its own client because only that one knows the ranks and icons. Has no background, which
 * would make it many times bigger. Sent as JSON.
 */
@Value
public class ChatPicture
{
	private static final int MAX_NAME = 20;

	int width;
	int height;
	/** The compressed pixels. */
	String pixels;
	/** The filter tab it shows. */
	String tab;
	/** Whether the text is for a solid light background. */
	boolean opaque;
	/** Whether the player is a group ironman. */
	boolean inGroup;
	/** Whether a message arrived a moment ago. */
	boolean hasNew;

	public static ChatPicture of(BufferedImage image, String tab, boolean opaque, boolean inGroup, boolean hasNew)
	{
		int width = image.getWidth();
		int height = image.getHeight();
		ByteBuffer bytes = ByteBuffer.allocate(width * height * Integer.BYTES);
		bytes.asIntBuffer().put(image.getRGB(0, 0, width, height, null, 0, width));
		ByteArrayOutputStream compressed = new ByteArrayOutputStream();
		try (DeflaterOutputStream out = new DeflaterOutputStream(compressed))
		{
			out.write(bytes.array());
		}
		catch (IOException e)
		{
			throw new IllegalStateException("Writing to memory can't fail", e);
		}
		return new ChatPicture(width, height, Base64.getEncoder().encodeToString(compressed.toByteArray()), tab, opaque,
			inGroup, hasNew);
	}

	boolean isValid()
	{
		return width > 0 && width <= ChatRequest.MAX_SIZE && height > 0 && height <= ChatRequest.MAX_SIZE
			&& pixels != null && tab != null && tab.length() <= MAX_NAME;
	}

	/** @throws IOException if the pixels can't be read or don't fill the size */
	public BufferedImage image() throws IOException
	{
		int size = width * height * Integer.BYTES;
		byte[] bytes;
		try (InflaterInputStream in = new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(pixels))))
		{
			// Never more than the size, however much there turns out to be
			bytes = in.readNBytes(size);
		}
		catch (IllegalArgumentException e)
		{
			throw new IOException(e);
		}
		if (bytes.length != size)
		{
			throw new IOException("Unexpected chat");
		}
		int[] argb = new int[width * height];
		ByteBuffer.wrap(bytes).asIntBuffer().get(argb);
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(0, 0, width, height, argb, 0, width);
		return image;
	}
}
