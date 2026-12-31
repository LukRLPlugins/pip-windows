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
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.util.Filepath;

/**
 * Joins the clients open on this computer, so that one of them can show every account.
 * <p>
 * They share a folder. The client that gets the lock in it shows the window, and the others each save their account to a
 * file of their own, which that one reads. When it closes, another gets the lock. Files are saved when something
 * changes, and every few seconds so that the others know the client is still open.
 * <p>
 * The other way, the client with the window only saves how the window is arranged, which skill to watch, and whose chat
 * it needs.
 * <p>
 * Free of the client so it can be unit tested. Use a new one after stopping.
 */
@Slf4j
public final class AccountLink
{
	private static final int POLL_MS = 200;
	/** How often to save when nothing has changed. */
	private static final int BEAT_MS = 3000;
	/** A client that hasn't saved for this long is closed or frozen. */
	private static final int SILENCE_MS = 10_000;
	/** Reading can fail for a moment while a file is being replaced. */
	private static final int UNREADABLE_MS = 1000;
	/** Files left behind by a crash are deleted after this long. */
	private static final int LEFTOVER_MS = 60_000;
	private static final int MAX_ACCOUNT = 16_384;
	private static final int MAX_WINDOW = 65_536;
	/** Chat is saved as a picture. */
	private static final int MAX_CHAT = 2_000_000;
	private static final int MAX_CLIENTS = 20;

	private static final String WINDOW_FILE = "window.json";
	private static final Pattern CLIENT_FILE = Pattern.compile("(account|chat)-([0-9a-f]{16})\\.json(\\.tmp)?");

	/** Gets the folder to share, which nothing else may use. May touch the disk. */
	public interface Folder
	{
		Filepath get() throws IOException;
	}

	@Value
	public static class State
	{
		/** Whether this client should show its window, rather than leaving it to another one. */
		boolean showing;
		List<AccountSnapshot> others;
	}

	/** Called on another thread, and mustn't block. */
	public interface Listener
	{
		void onChanged(State state);

		/** The client that shows the window has rearranged it. */
		void onWindow(SharedWindow window);

		/** The user picked a skill for this account in the shared window. */
		void onWatch(String skill);

		/** The user showed or hid the window from another client, for the client that has it. */
		void onShowAsked(boolean shown);

		/** The client that shows the window wants this account's chat, or has stopped wanting it. */
		void onChatAsked(ChatRequest request);

		/** Another account's chat has arrived, for the client that shows the window. */
		void onChat(String account, ChatPicture chat);
	}

	/** What each of the other clients saves. */
	@Value
	private static class Report
	{
		/** Null while logged out. */
		AccountSnapshot account;
		/** Goes up when there's a new picture in the chat file. 0 when there's none. */
		long chat;
		/** The last time the user showed or hid the window from this client, or null. */
		ShowOrder show;
	}

	/** What the client that shows the window saves. */
	@Value
	private static class Orders
	{
		/** A new one each time a client takes over, which starts the numbers again. */
		String host;
		SharedWindow window;
		/** Whose chat it needs, or null. */
		ChatOrder chat;
		/** The last skill picked for each client. */
		Map<String, WatchOrder> watch;
	}

	/** Numbered, so that asking for the same thing twice counts as two. */
	@Value
	private static class ChatOrder
	{
		String client;
		long number;
		ChatRequest request;
	}

	@Value
	private static class WatchOrder
	{
		long number;
		String skill;
	}

	@Value
	private static class ShowOrder
	{
		long number;
		boolean shown;
	}

	/** Another client, as the one with the window last read it. */
	private static final class Other
	{
		private AccountSnapshot account;
		private long readAt;
		private long chat;
		private long chatRead;
		private ShowOrder show;
	}

	private final Gson gson;
	private final Folder folder;
	private final Listener listener;
	private final ScheduledExecutorService thread;
	private final String id = randomId();
	private final String accountFile = "account-" + id + ".json";
	private final String chatFile = "chat-" + id + ".json";

	private volatile boolean stopped;

	// Everything below is used on the thread only
	private LinkFolder files;
	private State told;
	private long polledAt = System.nanoTime();
	private long savedAt;
	private boolean unsaved;
	/** How many numbers have been given out. */
	private long orders;
	private AccountSnapshot own;
	private SharedWindow window;
	/** Until another client turns out to have the window. */
	private boolean showing = true;

	// While another client has the window
	private boolean joined;
	private long hostSeenAt;
	private String host;
	private long watchFollowed;
	private long chatFollowed;
	private boolean chatAsked;
	private String unsavedChat;
	private long chatPictures;
	/** 0 when there's no picture in the chat file. */
	private long chatSaved;
	private ShowOrder showOrder;

	// While this one has it
	private boolean hosting;
	private final Map<String, Other> others = new TreeMap<>();
	private final Map<String, WatchOrder> watch = new HashMap<>();
	private String chatAccount = "";
	private ChatRequest chatRequest = ChatRequest.NONE;
	private ChatOrder chatOrder;

	public AccountLink(Gson gson, Folder folder, Listener listener)
	{
		this.gson = gson;
		this.folder = folder;
		this.listener = listener;
		thread = Executors.newSingleThreadScheduledExecutor(task ->
		{
			Thread created = new Thread(task, "pip-windows-link");
			created.setDaemon(true);
			return created;
		});
	}

	public void start()
	{
		thread.scheduleWithFixedDelay(this::poll, 0, POLL_MS, TimeUnit.MILLISECONDS);
	}

	/** @return done once this client's files are gone, for those that need to wait for it */
	public synchronized Future<?> stop()
	{
		if (stopped)
		{
			return CompletableFuture.completedFuture(null);
		}
		stopped = true;
		Future<?> left = thread.submit(this::leave);
		// Cancels the polling, but still does the above
		thread.shutdown();
		return left;
	}

	/** Sets this client's account, or null while it's logged out. */
	public void publish(AccountSnapshot account)
	{
		run(() ->
		{
			own = account;
			unsaved |= joined;
		});
	}

	/** Tells the others how the window is arranged. Does nothing unless this client is the one showing it. */
	public void publishWindow(SharedWindow arranged)
	{
		run(() ->
		{
			if (showing && arranged.isValid() && !arranged.equals(window))
			{
				window = arranged;
				unsaved |= hosting;
			}
		});
	}

	/** Asks one account's client for its chat, now or when it joins, and any other to stop sending it. */
	public void askForChat(String account, ChatRequest request)
	{
		run(() ->
		{
			chatAccount = account;
			chatRequest = request;
			updateChat();
		});
	}

	/** Sends this account's chat to the client that shows the window. The picture is made on another thread. */
	public void publishChat(Supplier<ChatPicture> chat)
	{
		run(() ->
		{
			if (chatAsked)
			{
				String json = gson.toJson(chat.get());
				unsavedChat = json.length() <= MAX_CHAT ? json : null;
			}
		});
	}

	/** Asks another account's client to watch a skill. */
	public void watch(String account, String skill)
	{
		run(() -> others.forEach((client, other) ->
		{
			if (other.account != null && other.account.getName().equals(account))
			{
				watch.put(client, new WatchOrder(++orders, skill));
				unsaved = true;
			}
		}));
	}

	/** Asks the client that has the window to show or hide it. */
	public void askToShow(boolean shown)
	{
		run(() ->
		{
			if (joined)
			{
				showOrder = new ShowOrder(++orders, shown);
				unsaved = true;
			}
		});
	}

	/** Runs something that may need saving afterwards. */
	private void run(Runnable task)
	{
		try
		{
			thread.execute(() ->
			{
				if (!stopped)
				{
					task.run();
					save();
				}
			});
		}
		catch (RejectedExecutionException e)
		{
			log.debug("Already stopped", e);
		}
	}

	private void poll()
	{
		if (stopped)
		{
			return;
		}
		long now = System.nanoTime();
		if (passed(polledAt, now, SILENCE_MS))
		{
			// The computer was asleep, so the others need a moment too
			hostSeenAt = now;
		}
		polledAt = now;
		try
		{
			if (files == null)
			{
				files = new LinkFolder(folder.get());
			}
			if (!hosting && files.tryLock())
			{
				takeOver();
			}
			if (hosting)
			{
				readOthers(now);
			}
			else
			{
				follow(now);
			}
		}
		catch (IOException | UncheckedIOException e)
		{
			// If the folder can't be used at all, this client keeps showing its own window
			log.debug("Couldn't use the shared folder", e);
		}
		save();
		tell();
	}

	private void takeOver()
	{
		hosting = true;
		joined = false;
		showing = true;
		host = randomId();
		unsaved = true;
		showOrder = null;
		stopChat();
		delete(accountFile);
	}

	// ---- The client that shows the window ----

	private void readOthers(long now) throws IOException
	{
		List<Matcher> found = new ArrayList<>();
		for (String name : files.list())
		{
			Matcher file = CLIENT_FILE.matcher(name);
			if (file.matches())
			{
				found.add(file);
			}
		}
		for (Matcher file : found)
		{
			if (file.group(1).equals("account") && file.group(3) == null)
			{
				readOther(file.group(2), file.group(), now);
			}
		}
		others.values().removeIf(other -> passed(other.readAt, now, UNREADABLE_MS));
		unsaved |= watch.keySet().retainAll(others.keySet());
		updateChat();
		readChat();
		for (Matcher file : found)
		{
			if (!others.containsKey(file.group(2)))
			{
				deleteLeftover(file.group());
			}
		}
	}

	private void readOther(String client, String name, long now)
	{
		try
		{
			if (files.age(name) > SILENCE_MS)
			{
				return;
			}
			Report report = gson.fromJson(files.read(name, MAX_ACCOUNT), Report.class);
			if (report == null || report.getAccount() != null && !report.getAccount().isValid()
				|| !others.containsKey(client) && others.size() >= MAX_CLIENTS)
			{
				return;
			}
			Other other = others.get(client);
			if (other == null)
			{
				other = new Other();
				// What was asked before this client had the window has been done
				other.show = report.getShow();
				others.put(client, other);
			}
			if (report.getShow() != null && !report.getShow().equals(other.show))
			{
				other.show = report.getShow();
				listener.onShowAsked(other.show.isShown());
			}
			other.account = report.getAccount();
			other.chat = report.getChat();
			other.readAt = now;
		}
		catch (IOException | JsonParseException e)
		{
			log.debug("Couldn't read an account", e);
		}
	}

	private void updateChat()
	{
		String from = null;
		for (Map.Entry<String, Other> entry : others.entrySet())
		{
			AccountSnapshot account = entry.getValue().account;
			if (!chatRequest.isNone() && account != null && account.getName().equals(chatAccount))
			{
				from = entry.getKey();
			}
		}
		if (from == null)
		{
			unsaved |= chatOrder != null;
			chatOrder = null;
		}
		else if (chatOrder == null || !chatOrder.getClient().equals(from) || !chatOrder.getRequest().equals(chatRequest))
		{
			chatOrder = new ChatOrder(from, ++orders, chatRequest);
			unsaved = true;
		}
	}

	private void readChat()
	{
		Other from = chatOrder == null ? null : others.get(chatOrder.getClient());
		if (from == null || from.chat == 0 || from.chat == from.chatRead)
		{
			return;
		}
		try
		{
			ChatPicture chat = gson.fromJson(files.read("chat-" + chatOrder.getClient() + ".json", MAX_CHAT), ChatPicture.class);
			from.chatRead = from.chat;
			if (chat != null && chat.isValid())
			{
				listener.onChat(from.account.getName(), chat);
			}
		}
		catch (IOException | JsonParseException e)
		{
			log.debug("Couldn't read the chat", e);
		}
	}

	private void deleteLeftover(String name)
	{
		try
		{
			if (files.age(name) > LEFTOVER_MS)
			{
				files.delete(name);
			}
		}
		catch (IOException e)
		{
			log.debug("Couldn't delete a leftover file", e);
		}
	}

	// ---- The others ----

	private void follow(long now)
	{
		if (!joined)
		{
			joined = true;
			showing = false;
			unsaved = true;
			hostSeenAt = now;
		}
		Orders latest = readOrders();
		if (latest != null)
		{
			hostSeenAt = now;
			showing = false;
			follow(latest);
		}
		else if (passed(hostSeenAt, now, SILENCE_MS))
		{
			// It's frozen, and a window that doesn't change is worse than two
			showing = true;
			stopChat();
		}
	}

	/** @return null if they can't be read, or are too old */
	private Orders readOrders()
	{
		try
		{
			if (files.age(WINDOW_FILE) > SILENCE_MS)
			{
				return null;
			}
			Orders latest = gson.fromJson(files.read(WINDOW_FILE, MAX_WINDOW), Orders.class);
			return latest == null || latest.getHost() == null ? null : latest;
		}
		catch (IOException | JsonParseException e)
		{
			log.debug("Couldn't read the shared window", e);
			return null;
		}
	}

	private void follow(Orders latest)
	{
		if (!latest.getHost().equals(host))
		{
			host = latest.getHost();
			watchFollowed = 0;
			chatFollowed = 0;
		}
		SharedWindow arranged = latest.getWindow();
		if (arranged != null && arranged.isValid() && !arranged.equals(window))
		{
			window = arranged;
			listener.onWindow(arranged);
		}
		WatchOrder picked = latest.getWatch() == null ? null : latest.getWatch().get(id);
		if (picked != null && picked.getSkill() != null && picked.getNumber() != watchFollowed)
		{
			watchFollowed = picked.getNumber();
			listener.onWatch(picked.getSkill());
		}
		ChatOrder chat = latest.getChat();
		if (chat == null || !id.equals(chat.getClient()) || chat.getRequest() == null || !chat.getRequest().isValid())
		{
			stopChat();
		}
		else if (!chatAsked || chat.getNumber() != chatFollowed)
		{
			chatAsked = true;
			chatFollowed = chat.getNumber();
			listener.onChatAsked(chat.getRequest());
		}
	}

	private void stopChat()
	{
		if (chatAsked)
		{
			chatAsked = false;
			listener.onChatAsked(ChatRequest.NONE);
		}
		unsavedChat = null;
		if (chatSaved != 0)
		{
			// Nobody needs it anymore, so don't leave it lying around
			chatSaved = 0;
			unsaved |= joined;
			delete(chatFile);
		}
	}

	// ---- Both ----

	/** Saves what changed. What can't be saved now is tried again at the next poll. */
	private void save()
	{
		if (files == null || !hosting && !joined)
		{
			return;
		}
		try
		{
			if (unsavedChat != null)
			{
				files.write(chatFile, unsavedChat);
				unsavedChat = null;
				chatSaved = ++chatPictures;
				unsaved = true;
			}
			long now = System.nanoTime();
			if (unsaved || passed(savedAt, now, BEAT_MS))
			{
				if (hosting)
				{
					files.write(WINDOW_FILE, gson.toJson(new Orders(host, window, chatOrder, watch)));
				}
				else
				{
					files.write(accountFile, gson.toJson(new Report(own, chatSaved, showOrder)));
				}
				unsaved = false;
				savedAt = now;
			}
		}
		catch (IOException e)
		{
			log.debug("Couldn't save for the other clients", e);
		}
	}

	private void tell()
	{
		List<AccountSnapshot> accounts = new ArrayList<>();
		for (Other other : others.values())
		{
			if (other.account != null)
			{
				accounts.add(other.account);
			}
		}
		State state = new State(showing, accounts);
		if (!stopped && !state.equals(told))
		{
			told = state;
			listener.onChanged(state);
		}
	}

	private void leave()
	{
		if (files == null)
		{
			return;
		}
		delete(accountFile);
		delete(chatFile);
		if (hosting)
		{
			// Before letting go of the lock, since the next client saves its own
			delete(WINDOW_FILE);
		}
		try
		{
			files.close();
		}
		catch (IOException e)
		{
			log.debug("Couldn't close the shared folder", e);
		}
	}

	private void delete(String name)
	{
		try
		{
			files.delete(name);
		}
		catch (IOException e)
		{
			// The client with the window deletes it later
			log.debug("Couldn't delete a shared file", e);
		}
	}

	private static boolean passed(long since, long now, long ms)
	{
		return now - since > TimeUnit.MILLISECONDS.toNanos(ms);
	}

	private static String randomId()
	{
		return String.format("%016x", ThreadLocalRandom.current().nextLong());
	}
}
