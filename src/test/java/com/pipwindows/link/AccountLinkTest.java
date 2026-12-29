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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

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

		private Peer(String name, int port, String key)
		{
			this.name = name;
			link = new AccountLink(new Gson(), port, () -> key, new AccountLink.Listener()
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
	private int port;

	@Before
	public void findPort() throws IOException
	{
		try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress()))
		{
			port = socket.getLocalPort();
		}
	}

	@After
	public void stop()
	{
		peers.forEach(peer -> peer.link.stop());
	}

	private static AccountSnapshot account(String name, int item)
	{
		return new AccountSnapshot(name, false, new Items(new int[]{item, -1}, new int[]{5, 0}, new boolean[]{true, false}),
			new SkillStatus("MINING", "AUTO", "ACTIVE", 0, 35, false));
	}

	private Peer open(String name, String key)
	{
		Peer peer = new Peer(name, port, key);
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
		Peer first = open("A", "key");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B", "key");
		Peer third = open("C", "key");
		await("others arrive", () -> "B,C".equals(first.others()));
		assertFalse(second.state.isShowing());
		assertFalse(third.state.isShowing());
		assertEquals("", second.others());
		assertTrue(first.state.getOthers().contains(account("B", 995)));
	}

	@Test
	public void changesArriveAndLoggingOutRemoves() throws InterruptedException
	{
		Peer first = open("A", "key");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B", "key");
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
		Peer first = open("A", "key");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B", "key");
		Peer third = open("C", "key");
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
		Peer first = open("A", "key");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B", "key");
		await("arrives", () -> "B".equals(first.others()));
		second.link.stop();
		await("leaves", () -> first.others().isEmpty());
		assertTrue(first.state.isShowing());
	}

	@Test
	public void theWrongKeyGetsNothing() throws InterruptedException
	{
		Peer first = open("A", "key");
		await("first shows", () -> first.state.isShowing());
		Peer stranger = open("B", "guess");
		await("refused", () -> stranger.state.isShowing());
		assertEquals("", first.others());
		assertEquals("", stranger.others());
	}

	@Test
	public void ignoresOtherPrograms() throws InterruptedException, IOException
	{
		Peer first = open("A", "key");
		await("first shows", () -> first.state.isShowing());
		try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port))
		{
			socket.setSoTimeout(5000);
			socket.getOutputStream().write("GET / HTTP/1.1\nHost: localhost\n\n".getBytes(StandardCharsets.UTF_8));
			String reply = new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
			assertFalse(reply, reply.contains("995"));
		}
		catch (IOException e)
		{
			// Being cut off is fine too
		}
		assertEquals("", first.others());
		assertTrue(first.state.isShowing());
	}

	@Test
	public void manyClientsCanJoin() throws InterruptedException
	{
		Peer first = open("A", "key");
		await("first shows", () -> first.state.isShowing());
		for (int i = 0; i < 9; i++)
		{
			open("B" + i, "key");
		}
		await("all arrive", () -> first.state.getOthers().size() == 9);

		first.link.stop();
		await("one takes over with the rest", () -> peers.stream().skip(1).anyMatch(peer -> peer.state.getOthers().size() == 8));
		assertEquals(1, peers.stream().skip(1).filter(peer -> peer.state.isShowing()).count());
	}

	@Test
	public void theArrangementReachesEveryoneAndSurvives() throws InterruptedException
	{
		SharedWindow arranged = new SharedWindow("INVENTORY@A,0,0,168,300,true", 10, 20, 1.25);
		SharedWindow moved = new SharedWindow("INVENTORY@A,0,0,168,300,true", 30, 20, 1.25);
		Peer first = open("A", "key");
		await("first shows", () -> first.state.isShowing());
		first.link.publishWindow(arranged);
		Peer second = open("B", "key");
		await("sent on joining", () -> arranged.equals(second.window));
		first.link.publishWindow(moved);
		await("sent on changing", () -> moved.equals(second.window));
		second.link.publishWindow(arranged);

		first.link.stop();
		await("takes over", () -> second.state.isShowing());
		Peer third = open("C", "key");
		await("passed on, without the change from the one that wasn't showing it", () -> moved.equals(third.window));
	}

	@Test
	public void pickingASkillReachesOnlyThatAccount() throws InterruptedException
	{
		Peer first = open("A", "key");
		await("first shows", () -> first.state.isShowing());
		Peer second = open("B", "key");
		Peer third = open("C", "key");
		await("others arrive", () -> "B,C".equals(first.others()));
		first.link.watch("C", "FISHING");
		await("asked", () -> "FISHING".equals(third.watching));
		assertEquals(null, second.watching);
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
