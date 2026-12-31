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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.google.gson.Gson;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.client.util.Filepath;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class AccountLinkTest
{
	private static final class Peer
	{
		private final String name;
		private final AccountLink link;
		private volatile AccountLink.State state = new AccountLink.State(false, new ArrayList<>());
		private volatile int timesShown;
		private volatile SharedWindow window;
		private volatile String watching;
		private volatile Boolean shown;
		private volatile int timesAsked;
		private volatile ChatRequest asked = ChatRequest.NONE;
		private volatile String chat = "";

		private Peer(String name, Path folder)
		{
			this.name = name;
			link = new AccountLink(new Gson(), () -> Filepath.Unchecked.getRooted(folder), new AccountLink.Listener()
			{
				@Override
				public void onChanged(AccountLink.State now)
				{
					if (now.isShowing() && !state.isShowing())
					{
						timesShown++;
					}
					state = now;
				}

				@Override
				public void onWindow(SharedWindow now)
				{
					window = now;
				}

				@Override
				public void onWatch(String skill)
				{
					watching = skill;
				}

				@Override
				public void onShowAsked(boolean asked)
				{
					shown = asked;
					timesAsked++;
				}

				@Override
				public void onChatAsked(ChatRequest request)
				{
					asked = request;
				}

				@Override
				public void onChat(String account, ChatPicture picture)
				{
					chat = account + " " + picture.getTab();
				}
			});
			link.publish(account(name, 995));
			link.start();
		}

		private String others()
		{
			return state.getOthers().stream().map(AccountSnapshot::getName).sorted().collect(Collectors.joining(","));
		}
	}

	private final List<Peer> peers = new ArrayList<>();

	@Rule
	public final TemporaryFolder temporary = new TemporaryFolder();
	private Path folder;

	@Before
	public void makeFolder()
	{
		// Doesn't exist yet, like the first time
		folder = temporary.getRoot().toPath().resolve("plugin").resolve("accounts");
	}

	@After
	public void stop() throws Exception
	{
		for (Peer peer : peers)
		{
			peer.link.stop().get(5, TimeUnit.SECONDS);
		}
	}

	private static AccountSnapshot account(String name, int item)
	{
		return new AccountSnapshot(name, false, new Items(new int[]{item, -1}, new int[]{5, 0}, new boolean[]{true, false}),
			new SkillStatus("MINING", "AUTO", "ACTIVE", 0, 35, false));
	}

	private Peer open(String name)
	{
		Peer peer = new Peer(name, folder);
		peers.add(peer);
		return peer;
	}

	private static void await(String what, BooleanSupplier condition) throws InterruptedException
	{
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
		while (!condition.getAsBoolean())
		{
			assertTrue("Timed out: " + what, System.nanoTime() < end);
			TimeUnit.MILLISECONDS.sleep(5);
		}
	}

	@Test
	public void theFirstShowsTheOthers() throws InterruptedException
	{
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B");
		Peer third = open("C");
		await("others arrive", () -> "B,C".equals(first.others()));
		assertFalse(second.state.isShowing());
		assertFalse(third.state.isShowing());
		assertEquals("", second.others());
		assertTrue(first.state.getOthers().contains(account("B", 995)));
	}

	@Test
	public void changesArriveAndLoggingOutRemoves() throws InterruptedException
	{
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B");
		await("arrives", () -> "B".equals(first.others()));
		second.link.publish(account("B", 4151));
		await("changes", () -> first.state.getOthers().contains(account("B", 4151)));
		second.link.publish(null);
		await("logs out", () -> first.others().isEmpty());
		assertFalse(second.state.isShowing());
	}

	@Test
	public void anotherTakesOverWhenTheFirstCloses() throws InterruptedException
	{
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B");
		Peer third = open("C");
		await("others arrive", () -> "B,C".equals(first.others()));

		first.link.stop();
		await("one takes over", () -> "C".equals(second.others()) || "B".equals(third.others()));
		assertTrue(second.state.isShowing() != third.state.isShowing());
		assertEquals("only one window ever opened", 1, second.timesShown + third.timesShown);

		Peer last = second.state.isShowing() ? third : second;
		(last == third ? second : third).link.stop();
		await("the last one takes over", () -> last.state.isShowing());
		assertEquals("", last.others());
	}

	@Test
	public void leavingRemovesTheAccount() throws InterruptedException
	{
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B");
		await("arrives", () -> "B".equals(first.others()));
		second.link.stop();
		await("leaves", () -> first.others().isEmpty());
		assertTrue(first.state.isShowing());
	}

	private List<String> files() throws IOException
	{
		try (Stream<Path> files = Files.list(folder))
		{
			return files.map(file -> file.getFileName().toString()).sorted().collect(Collectors.toList());
		}
	}

	private Path save(String name, String text, int secondsAgo) throws IOException
	{
		Path file = folder.resolve(name);
		Files.write(file, text.getBytes(StandardCharsets.UTF_8));
		Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis() - secondsAgo * 1000L));
		return file;
	}

	@Test
	public void closingLeavesNothingBehind() throws Exception
	{
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B");
		first.link.askForChat("B", new ChatRequest(300, 104, null));
		await("asked", () -> !second.asked.isNone());
		second.link.publishChat(() -> chat("ALL"));
		await("arrives", () -> "B ALL".equals(first.chat));
		assertEquals(files().toString(), 4, files().size());

		second.link.stop().get(5, TimeUnit.SECONDS);
		first.link.stop().get(5, TimeUnit.SECONDS);
		assertEquals(Collections.singletonList("window.lock"), files());
	}

	@Test
	public void chatIsDeletedWhenNobodyNeedsIt() throws InterruptedException, IOException
	{
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B");
		first.link.askForChat("B", new ChatRequest(300, 104, null));
		await("asked", () -> !second.asked.isNone());
		second.link.publishChat(() -> chat("ALL"));
		await("arrives", () -> "B ALL".equals(first.chat));
		first.link.askForChat("", ChatRequest.NONE);
		await("told to stop", () -> second.asked.isNone());
		await("deleted", () ->
		{
			try
			{
				return files().stream().noneMatch(name -> name.startsWith("chat"));
			}
			catch (IOException e)
			{
				return false;
			}
		});
	}

	@Test
	public void ignoresWhatCrashedClientsLeft() throws InterruptedException, IOException
	{
		Files.createDirectories(folder);
		String left = new Gson().toJson(Collections.singletonMap("account", account("Ghost", 995)));
		Path recent = save("account-0000000000000001.json", left, 20);
		Path old = save("account-0000000000000002.json", left, 120);
		Path oldChat = save("chat-0000000000000002.json", "{}", 120);
		Path unfinished = save("account-0000000000000003.json.tmp", "{", 120);
		Path unrelated = save("notes.txt", "mine", 120);
		save("window.json", "{\"host\":\"x\",\"window\":null}", 120);

		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B");
		await("arrives", () -> "B".equals(first.others()));
		await("deletes what's old", () -> !Files.exists(old) && !Files.exists(oldChat) && !Files.exists(unfinished));
		assertTrue("might only be slow", Files.exists(recent));
		assertTrue("not ours", Files.exists(unrelated));
		assertFalse(second.state.isShowing());
	}

	@Test
	public void ignoresFilesItCannotUse() throws InterruptedException, IOException
	{
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		save("account-0000000000000001.json", "{\"account\":", 0);
		save("account-0000000000000002.json", "", 0);
		save("account-0000000000000003.json", "{\"account\":{\"name\":\"A;B\"}}", 0);
		save("account-0000000000000004.json", "[1]", 0);
		save("account-0000000000000005.json", " ".repeat(20_000), 0);
		save("account-C.json", new Gson().toJson(Collections.singletonMap("account", account("C", 995))), 0);
		open("B");
		await("the good one arrives", () -> "B".equals(first.others()));
	}

	@Test
	public void showsItsOwnWindowWhenTheFolderCannotBeUsed() throws InterruptedException, IOException
	{
		Files.createDirectories(folder.getParent());
		Files.write(folder, new byte[0]);
		Peer first = open("A");
		Peer second = open("B");
		await("both show", () -> first.state.isShowing() && second.state.isShowing());
		assertEquals("", first.others());
	}

	@Test
	public void frequentChangesAllArrive() throws InterruptedException
	{
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B");
		await("arrives", () -> "B".equals(first.others()));
		for (int i = 1; i <= 500; i++)
		{
			second.link.publish(account("B", i));
			assertEquals("never drops out while its file is replaced", "B", first.others());
			TimeUnit.MILLISECONDS.sleep(2);
		}
		await("the last one arrives", () -> first.state.getOthers().contains(account("B", 500)));
	}

	@Test
	public void manyClientsCanJoin() throws InterruptedException
	{
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		for (int i = 0; i < 9; i++)
		{
			open("B" + i);
		}
		await("all arrive", () -> first.state.getOthers().size() == 9);

		first.link.stop();
		await("one takes over with the rest", () -> peers.stream().skip(1).anyMatch(peer -> peer.state.getOthers().size() == 8));
		assertEquals(1, peers.stream().skip(1).filter(peer -> peer.state.isShowing()).count());
	}

	@Test
	public void theArrangementReachesEveryoneAndSurvives() throws InterruptedException
	{
		SharedWindow arranged = new SharedWindow("INVENTORY@A,0,0,168,300,true", 10, 20, 1.25, null, false, false);
		SharedWindow moved = new SharedWindow("INVENTORY@A,0,0,168,300,true", 30, 20, 1.25, "B", true, true);
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		first.link.publishWindow(arranged);
		Peer second = open("B");
		await("sent on joining", () -> arranged.equals(second.window));
		first.link.publishWindow(moved);
		await("sent on changing", () -> moved.equals(second.window));
		second.link.publishWindow(arranged);

		first.link.stop();
		await("takes over", () -> second.state.isShowing());
		Peer third = open("C");
		await("passed on, without the change from the one that wasn't showing it", () -> moved.equals(third.window));
	}

	@Test
	public void pickingASkillReachesOnlyThatAccount() throws InterruptedException
	{
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B");
		Peer third = open("C");
		await("others arrive", () -> "B,C".equals(first.others()));
		first.link.watch("C", "FISHING");
		await("asked", () -> "FISHING".equals(third.watching));
		assertEquals(null, second.watching);
	}

	@Test
	public void hidingTheWindowFromAnotherClientAsksTheOneThatHasIt() throws InterruptedException
	{
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B");
		Peer third = open("C");
		await("others arrive", () -> "B,C".equals(first.others()));
		second.link.askToShow(false);
		await("asked to hide", () -> Boolean.FALSE.equals(first.shown));
		third.link.askToShow(true);
		await("asked to show by another", () -> Boolean.TRUE.equals(first.shown));
		assertEquals("each only once", 2, first.timesAsked);
		assertEquals(null, second.shown);

		first.link.stop();
		await("one takes over with the other", () -> second.state.getOthers().size() + third.state.getOthers().size() == 1);
		assertEquals("what was asked before isn't asked again", 0, second.timesAsked + third.timesAsked);
	}

	private static ChatPicture chat(String tab)
	{
		return ChatPicture.of(new BufferedImage(300, 104, BufferedImage.TYPE_INT_ARGB), tab, true, false, false);
	}

	@Test
	public void onlyThePickedAccountSendsItsChat() throws InterruptedException
	{
		ChatRequest request = new ChatRequest(300, 104, null);
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		// Asked for before it's there
		first.link.askForChat("B", request);
		Peer second = open("B");
		Peer third = open("C");
		await("asked on joining", () -> request.equals(second.asked));
		await("others arrive", () -> "B,C".equals(first.others()));
		assertEquals(ChatRequest.NONE, third.asked);
		third.link.publishChat(() -> chat("ALL"));
		second.link.publishChat(() -> chat("CLAN"));
		await("arrives", () -> "B CLAN".equals(first.chat));

		first.link.askForChat("C", request);
		await("the other is asked", () -> request.equals(third.asked));
		await("the first is told to stop", () -> second.asked.isNone());
		third.link.publishChat(() -> chat("GAME"));
		await("the other arrives", () -> "C GAME".equals(first.chat));

		first.link.askForChat("C", ChatRequest.NONE);
		await("told to stop when hidden", () -> third.asked.isNone());
	}

	@Test
	public void chatStopsWhenTheWindowsClientCloses() throws InterruptedException
	{
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B");
		first.link.askForChat("B", new ChatRequest(300, 104, "CLAN"));
		await("asked", () -> "CLAN".equals(second.asked.getTab()));
		first.link.stop();
		await("stops", () -> second.asked.isNone());
	}

	@Test
	public void chatOfTheLargestSizeArrives() throws InterruptedException
	{
		BufferedImage busy = new BufferedImage(1000, 700, BufferedImage.TYPE_INT_ARGB);
		Random random = new Random(1);
		for (int i = 0; i < 100_000; i++)
		{
			busy.setRGB(random.nextInt(1000), random.nextInt(700), 0xFF00FF00);
		}
		Peer first = open("A");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B");
		first.link.askForChat("B", new ChatRequest(1000, 700, null));
		await("asked", () -> !second.asked.isNone());
		second.link.publishChat(() -> ChatPicture.of(busy, "ALL", true, false, false));
		await("arrives", () -> "B ALL".equals(first.chat));
		assertEquals("still connected", "B", first.others());
	}

	@Test
	public void picturesComeOutAsTheyWentIn() throws IOException
	{
		BufferedImage image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(2, 1, 0xFF123456);
		image.setRGB(0, 1, 0x80FFFFFF);
		BufferedImage read = ChatPicture.of(image, "ALL", true, false, false).image();
		assertArrayEquals(image.getRGB(0, 0, 3, 2, null, 0, 3), read.getRGB(0, 0, 3, 2, null, 0, 3));
	}

	private static void assertUnreadable(ChatPicture picture)
	{
		try
		{
			picture.image();
		}
		catch (IOException e)
		{
			return;
		}
		fail("Read a picture that doesn't fill its size");
	}

	@Test
	public void refusesPicturesThatAreNotWhatTheySay()
	{
		String pixels = chat("ALL").getPixels();
		assertTrue(chat("ALL").isValid());
		assertFalse(new ChatPicture(100_000, 100_000, pixels, "ALL", true, false, false).isValid());
		assertFalse(new ChatPicture(300, 104, null, "ALL", true, false, false).isValid());
		assertUnreadable(new ChatPicture(300, 105, pixels, "ALL", true, false, false));
		assertUnreadable(new ChatPicture(300, 104, "?", "ALL", true, false, false));
		assertFalse(new ChatRequest(-1, 104, null).isValid());
		assertFalse(new ChatRequest(300, 5000, null).isValid());
		assertFalse(new SharedWindow("", null, null, 1, "A;B", false, false).isValid());
	}

	@Test
	public void checksWhatArrives()
	{
		Items items = new Items(new int[0], new int[0], new boolean[0]);
		SkillStatus skill = new SkillStatus("MINING", "AUTO", "IDLE", 3, 0, false);
		assertTrue(account("A", 995).isValid());
		assertTrue(new AccountSnapshot("Iron-Luk 1", true, items, skill).isValid());
		assertFalse(new AccountSnapshot(null, false, items, skill).isValid());
		assertFalse("would break layouts", new AccountSnapshot("A;B", false, items, skill).isValid());
		assertFalse(new AccountSnapshot("A", false, null, skill).isValid());
		assertFalse(new AccountSnapshot("A", false, items, null).isValid());
		assertFalse(new Items(new int[1], new int[0], new boolean[1]).isValid());
		assertFalse(new Items(new int[29], new int[29], new boolean[29]).isValid());
		assertFalse(new Items(null, new int[0], new boolean[0]).isValid());
		assertFalse(new SkillStatus(null, "AUTO", "IDLE", 3, 0, false).isValid());
	}
}
