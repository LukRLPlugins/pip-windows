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
import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;

/**
 * Joins the clients open on this computer, so that one of them can show every account.
 * <p>
 * They all try to open the same local port. The one that gets it shows the window, and the others connect to it and send
 * it their account. When it closes, the others try for the port again. Only this computer can connect, and both sides
 * have to prove they know the key in the plugin's folder before anything is sent.
 * <p>
 * The other way, the client with the window only sends how the window is arranged, which skill to watch, and whether to
 * send the account's chat too.
 * <p>
 * Free of the client so it can be unit tested. Use a new one after stopping.
 */
@Slf4j
public final class AccountLink
{
	private static final int CONNECT_MS = 1000;
	private static final int HANDSHAKE_MS = 2000;
	/** Both sides send an empty line this often, so that a frozen client is noticed. */
	private static final int BEAT_MS = 3000;
	private static final int SILENCE_MS = 10_000;
	private static final int RETRY_MS = 3000;
	/** How many times to retry quickly after losing the client that shows the window, before showing this one's. */
	private static final int QUICK_TRIES = 10;
	private static final int MAX_LINE = 16_384;
	/** Chat is sent as a picture. */
	private static final int MAX_CHAT_LINE = 2_000_000;
	private static final int MAX_CLIENTS = 20;

	/** Gets the key. May touch the disk. */
	public interface Secret
	{
		String read() throws IOException;
	}

	@Value
	public static class State
	{
		/** Whether this client should show its window, rather than leaving it to another one. */
		boolean showing;
		List<AccountSnapshot> others;
	}

	/** Called on other threads, and mustn't block. */
	public interface Listener
	{
		void onChanged(State state);

		/** The client that shows the window has rearranged it. */
		void onWindow(SharedWindow window);

		/** The user picked a skill for this account in the shared window. */
		void onWatch(String skill);

		/** The client that shows the window wants this account's chat, or has stopped wanting it. */
		void onChatAsked(ChatRequest request);

		/** Another account's chat has arrived, for the client that shows the window. */
		void onChat(String account, ChatPicture chat);
	}

	/** What the other clients send: their chat, or if that's null, their account, which is null while logged out. */
	@Value
	private static class Report
	{
		AccountSnapshot account;
		ChatPicture chat;
	}

	/** What the client that shows the window sends. All but one are null. */
	@Value
	private static class Message
	{
		SharedWindow window;
		String watch;
		ChatRequest chat;
	}

	private final Gson gson;
	private final int port;
	private final Secret secret;
	private final Listener listener;
	private final ExecutorService pool;
	/** Also does all the sending, apart from introductions, so lines can't get mixed up. */
	private final ScheduledExecutorService timer;

	// Everything below is guarded by this
	private final Set<Socket> sockets = new HashSet<>();
	private final Map<Socket, Writer> clients = new LinkedHashMap<>();
	private final Map<Socket, AccountSnapshot> accounts = new LinkedHashMap<>();
	private ServerSocket server;
	private Writer upstream;
	private AccountSnapshot own;
	private SharedWindow window;
	private String chatAccount = "";
	private ChatRequest chatRequest = ChatRequest.NONE;
	/** The client that was asked for its chat, or null, and what it was asked for. */
	private Socket asked;
	private ChatRequest askedFor = ChatRequest.NONE;
	private int quickTries;
	private boolean stopped;

	public AccountLink(Gson gson, int port, Secret secret, Listener listener)
	{
		this.gson = gson;
		this.port = port;
		this.secret = secret;
		this.listener = listener;
		ThreadFactory threads = task ->
		{
			Thread thread = new Thread(task, "pip-windows-link");
			thread.setDaemon(true);
			return thread;
		};
		pool = Executors.newCachedThreadPool(threads);
		timer = Executors.newSingleThreadScheduledExecutor(threads);
	}

	public void start()
	{
		timer.execute(this::join);
		timer.scheduleWithFixedDelay(this::beat, BEAT_MS, BEAT_MS, TimeUnit.MILLISECONDS);
	}

	public synchronized void stop()
	{
		stopped = true;
		timer.shutdownNow();
		pool.shutdownNow();
		// Reading ignores interrupts, but not this
		sockets.forEach(AccountLink::close);
		if (server != null)
		{
			close(server);
		}
	}

	/** Sets this client's account, or null while it's logged out. */
	public synchronized void publish(AccountSnapshot account)
	{
		own = account;
		if (!stopped && upstream != null)
		{
			timer.execute(this::sendOwn);
		}
	}

	/** Tells the others how the window is arranged. Does nothing unless this client is the one showing it. */
	public synchronized void publishWindow(SharedWindow arranged)
	{
		if (stopped || !isShowing() || !arranged.isValid() || arranged.equals(window))
		{
			return;
		}
		window = arranged;
		List<Writer> writers = new ArrayList<>(clients.values());
		timer.execute(() -> writers.forEach(writer -> sendOrLeave(writer, gson.toJson(new Message(arranged, null, null)))));
	}

	/** Asks one account's client for its chat, now or when it joins, and any other to stop sending it. */
	public synchronized void askForChat(String account, ChatRequest request)
	{
		chatAccount = account;
		chatRequest = request;
		updateChat();
	}

	private void updateChat()
	{
		Socket from = null;
		for (Map.Entry<Socket, AccountSnapshot> entry : accounts.entrySet())
		{
			if (!chatRequest.isNone() && entry.getValue().getName().equals(chatAccount))
			{
				from = entry.getKey();
			}
		}
		if (asked != null && asked != from)
		{
			ask(asked, ChatRequest.NONE);
		}
		if (from != null && (from != asked || !chatRequest.equals(askedFor)))
		{
			ask(from, chatRequest);
		}
		asked = from;
		askedFor = chatRequest;
	}

	private void ask(Socket socket, ChatRequest request)
	{
		Writer writer = clients.get(socket);
		if (writer != null && !stopped)
		{
			timer.execute(() -> sendOrLeave(writer, gson.toJson(new Message(null, null, request))));
		}
	}

	/** Sends this account's chat to the client that shows the window. The picture is made on another thread. */
	public synchronized void publishChat(Supplier<ChatPicture> chat)
	{
		Writer to = upstream;
		if (!stopped && to != null)
		{
			timer.execute(() ->
			{
				String line = gson.toJson(new Report(null, chat.get()));
				if (line.length() < MAX_CHAT_LINE)
				{
					sendOrLeave(to, line);
				}
			});
		}
	}

	/** Asks another account's client to watch a skill. */
	public synchronized void watch(String account, String skill)
	{
		if (stopped)
		{
			return;
		}
		accounts.forEach((socket, other) ->
		{
			Writer writer = clients.get(socket);
			if (writer != null && other.getName().equals(account))
			{
				timer.execute(() -> sendOrLeave(writer, gson.toJson(new Message(null, skill, null))));
			}
		});
	}

	private void join()
	{
		synchronized (this)
		{
			if (stopped || server != null || upstream != null)
			{
				return;
			}
		}
		try
		{
			ServerSocket opened = new ServerSocket();
			try
			{
				opened.bind(address(), MAX_CLIENTS);
			}
			catch (IOException e)
			{
				opened.close();
				throw e;
			}
			synchronized (this)
			{
				if (stopped)
				{
					close(opened);
					return;
				}
				server = opened;
				quickTries = 0;
				changed();
				pool.execute(() -> accept(opened));
			}
		}
		catch (IOException e)
		{
			// Another client has it
			run(this::connect);
		}
	}

	private void accept(ServerSocket opened)
	{
		try
		{
			while (true)
			{
				Socket socket = opened.accept();
				run(() -> serve(socket));
			}
		}
		catch (IOException e)
		{
			log.debug("No longer accepting clients", e);
		}
	}

	/** Receives another client's account until it leaves. */
	private void serve(Socket socket)
	{
		try (socket)
		{
			if (!track(socket))
			{
				return;
			}
			Reader reader = reader(socket);
			Writer writer = writer(socket);
			String key = secret.read();
			String theirs = readLine(reader);
			String ours = SecretFile.random();
			send(writer, ours);
			send(writer, proof(key, "host", theirs, ours));
			check(proof(key, "client", theirs, ours), readLine(reader));

			socket.setSoTimeout(SILENCE_MS);
			synchronized (this)
			{
				if (stopped)
				{
					return;
				}
				clients.put(socket, writer);
				SharedWindow arranged = window;
				if (arranged != null)
				{
					timer.execute(() -> sendOrLeave(writer, gson.toJson(new Message(arranged, null, null))));
				}
			}
			while (true)
			{
				String line = readLine(reader, MAX_CHAT_LINE);
				if (!line.isEmpty())
				{
					receive(socket, gson.fromJson(line, Report.class));
				}
			}
		}
		catch (IOException | JsonParseException e)
		{
			log.debug("A client left", e);
		}
		finally
		{
			synchronized (this)
			{
				sockets.remove(socket);
				clients.remove(socket);
				if (accounts.remove(socket) != null)
				{
					updateChat();
					changed();
				}
			}
		}
	}

	private void receive(Socket socket, Report report) throws IOException
	{
		if (report == null)
		{
			throw new IOException("Unexpected message");
		}
		if (report.getChat() == null)
		{
			receiveAccount(socket, report.getAccount());
		}
		else
		{
			receiveChat(socket, report.getChat());
		}
	}

	private void receiveChat(Socket socket, ChatPicture chat) throws IOException
	{
		if (!chat.isValid())
		{
			throw new IOException("Unexpected chat");
		}
		String account;
		synchronized (this)
		{
			if (stopped || socket != asked)
			{
				// Sent just before it was told to stop
				return;
			}
			account = accounts.get(socket).getName();
		}
		listener.onChat(account, chat);
	}

	private synchronized void receiveAccount(Socket socket, AccountSnapshot account) throws IOException
	{
		if (account == null)
		{
			accounts.remove(socket);
		}
		else if (account.isValid())
		{
			accounts.put(socket, account);
		}
		else
		{
			throw new IOException("Unexpected account");
		}
		updateChat();
		changed();
	}

	/** Sends this account to the client that shows the window, until that one closes. */
	private void connect()
	{
		Socket socket = new Socket();
		try (socket)
		{
			if (!track(socket))
			{
				return;
			}
			socket.connect(address(), CONNECT_MS);
			Reader reader = reader(socket);
			Writer writer = writer(socket);
			String key = secret.read();
			String ours = SecretFile.random();
			send(writer, ours);
			String theirs = readLine(reader);
			check(proof(key, "host", ours, theirs), readLine(reader));
			send(writer, proof(key, "client", ours, theirs));

			socket.setSoTimeout(SILENCE_MS);
			synchronized (this)
			{
				if (stopped)
				{
					return;
				}
				upstream = writer;
				quickTries = QUICK_TRIES;
				changed();
				timer.execute(this::sendOwn);
			}
			while (true)
			{
				String line = readLine(reader);
				if (!line.isEmpty())
				{
					follow(gson.fromJson(line, Message.class));
				}
			}
		}
		catch (IOException | JsonParseException e)
		{
			log.debug("Not connected to another client", e);
		}
		finally
		{
			retry(socket);
		}
	}

	private synchronized void follow(Message message)
	{
		if (stopped || message == null)
		{
			return;
		}
		if (message.getWindow() != null && message.getWindow().isValid())
		{
			window = message.getWindow();
			listener.onWindow(window);
		}
		if (message.getWatch() != null)
		{
			listener.onWatch(message.getWatch());
		}
		if (message.getChat() != null && message.getChat().isValid())
		{
			listener.onChatAsked(message.getChat());
		}
	}

	private synchronized void retry(Socket socket)
	{
		sockets.remove(socket);
		upstream = null;
		if (stopped)
		{
			return;
		}
		listener.onChatAsked(ChatRequest.NONE);
		int delay = RETRY_MS;
		if (quickTries > 0)
		{
			quickTries--;
			// Different for each client, so that one gets the port and the rest find it open
			delay = ThreadLocalRandom.current().nextInt(20, 200);
		}
		if (quickTries == 0)
		{
			changed();
		}
		timer.schedule(this::join, delay, TimeUnit.MILLISECONDS);
	}

	private void sendOwn()
	{
		Writer to;
		AccountSnapshot account;
		synchronized (this)
		{
			to = upstream;
			account = own;
		}
		if (to != null)
		{
			sendOrLeave(to, gson.toJson(new Report(account, null)));
		}
	}

	private void beat()
	{
		List<Writer> writers;
		synchronized (this)
		{
			writers = new ArrayList<>(clients.values());
			if (upstream != null)
			{
				writers.add(upstream);
			}
		}
		writers.forEach(writer -> sendOrLeave(writer, ""));
	}

	private static void sendOrLeave(Writer writer, String line)
	{
		try
		{
			send(writer, line);
		}
		catch (IOException e)
		{
			// The thread that reads from it notices too, and tidies up
			log.debug("Couldn't send", e);
		}
	}

	private void changed()
	{
		if (!stopped)
		{
			listener.onChanged(new State(isShowing(), new ArrayList<>(accounts.values())));
		}
	}

	private boolean isShowing()
	{
		return upstream == null && quickTries == 0;
	}

	private void run(Runnable task)
	{
		try
		{
			pool.execute(task);
		}
		catch (RejectedExecutionException e)
		{
			log.debug("Already stopped", e);
		}
	}

	/** Remembers a socket so that stopping closes it. */
	private synchronized boolean track(Socket socket) throws IOException
	{
		if (stopped || sockets.size() >= MAX_CLIENTS)
		{
			return false;
		}
		sockets.add(socket);
		socket.setTcpNoDelay(true);
		socket.setSoTimeout(HANDSHAKE_MS);
		return true;
	}

	private InetSocketAddress address()
	{
		return new InetSocketAddress(InetAddress.getLoopbackAddress(), port);
	}

	private static Reader reader(Socket socket) throws IOException
	{
		return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
	}

	private static Writer writer(Socket socket) throws IOException
	{
		return new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8);
	}

	private static void send(Writer writer, String line) throws IOException
	{
		writer.write(line + "\n");
		writer.flush();
	}

	private static String readLine(Reader reader) throws IOException
	{
		return readLine(reader, MAX_LINE);
	}

	/** Like BufferedReader's, but doesn't let the other side fill up the memory, and throws at the end. */
	private static String readLine(Reader reader, int max) throws IOException
	{
		StringBuilder line = new StringBuilder();
		for (int c = reader.read(); c != '\n'; c = reader.read())
		{
			if (c < 0 || line.length() >= max)
			{
				throw new IOException(c < 0 ? "Closed" : "Line too long");
			}
			line.append((char) c);
		}
		return line.toString();
	}

	private static String proof(String key, String side, String client, String host) throws IOException
	{
		try
		{
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
			return SecretFile.hex(mac.doFinal((side + " " + client + " " + host).getBytes(StandardCharsets.UTF_8)));
		}
		catch (GeneralSecurityException e)
		{
			throw new IOException(e);
		}
	}

	private static void check(String expected, String actual) throws IOException
	{
		if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8)))
		{
			throw new IOException("Wrong key");
		}
	}

	private static void close(Closeable closeable)
	{
		try
		{
			closeable.close();
		}
		catch (IOException e)
		{
			log.debug("Couldn't close", e);
		}
	}
}
