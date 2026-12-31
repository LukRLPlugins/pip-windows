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

import com.pipwindows.CharacterName;
import com.pipwindows.GameStates;
import com.pipwindows.PipWindowsConfig;
import com.pipwindows.link.SharedWindow;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import net.runelite.api.Client;
import net.runelite.api.events.GameStateChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.ui.ClientUI;

/**
 * The plugin's one window. It holds every part, and remembers its place and layout for each character. Use on the
 * Swing thread only, except where noted.
 */
@Singleton
public class CanvasWindow
{
	private static final String LOCATION = "windowLocation";
	private static final String SCALE = "windowScale";
	private static final String LAYOUT = "windowParts";
	/** From the first release, where parts were zoomed. Only read, so that version still works with the same settings. */
	private static final String OLD_LAYOUT = "windowLayout";
	// The same for every character, since they're all in it
	private static final String COMBINED_LOCATION = "combinedLocation";
	private static final String COMBINED_SCALE = "combinedScale";
	private static final String COMBINED_LAYOUT = "combinedParts";
	private static final String COMBINED_CHAT = "combinedChat";
	private static final String ROLLED_UP = "windowRolledUp";
	private static final int VISIBILITY_CHECK_MS = 200;
	private static final String RESET = "Reset";
	private static final List<Double> TEXT_SCALES = Arrays.asList(0.75, 1.0, 1.25, 1.5, 2.0);

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientUI clientUi;

	@Inject
	private ConfigManager configManager;

	@Inject
	private PipWindowsConfig config;

	@Inject
	private CharacterName characterName;

	@Inject
	private GameSkin skin;

	private volatile boolean loggedIn;
	/** Whether another client is showing this account in its window. */
	private boolean shownElsewhere;
	/** Whether the window is shared by the accounts in every client, with its own layout. */
	private boolean combined;
	/** The name that this client's own parts have in the shared layout. */
	private String ownName = "";
	private Consumer<SharedWindow> onSharedChanged = shared -> { };
	private Consumer<Boolean> onShowAsked = shown -> { };
	/** Whether the user has hidden the whole window. */
	private boolean hidden;
	/** Whether the user has rolled the window up, so that only its title is left. */
	private boolean rolledUp;
	/** Whether the client that shows the window last said it was hidden. */
	private boolean followedHidden;
	/** The character whose chat the user picked for the shared window, or null for this client's own. */
	private String chatAccount;
	private Runnable onChatChanged = () -> { };
	/** A copy of which parts the layout shows, for other threads. Never changed in place. */
	private volatile Set<Part> shownParts = Collections.emptySet();

	private final Map<Part, Flasher> flashers = new TreeMap<>();
	private final Set<Part> lit = new HashSet<>();
	private Canvas canvas;
	private GameFrame frame;
	private PipWindow window;
	private Timer visibilityTimer;
	private DropDown dropDown;
	/** Where to open a menu. */
	private Rectangle menuPlace;

	/** Opens the window. Call from any thread, before the parts are added. */
	public void startUp()
	{
		SwingUtilities.invokeLater(() ->
		{
			canvas = new Canvas(skin, this::resizing, this::layoutChanged);
			frame = new GameFrame(canvas, canvas.baseSize(), skin);
			frame.setButtonsShown(true);
			canvas.setOnHidden(part -> setShown(part, false));
			window = new PipWindow(frame, frame.baseSize(), saved(LOCATION, Point.class), savedScale(),
				this::saveBounds);
			window.setOnClicked(this::clicked);
			window.setOnRightClicked(this::rightClicked);
			window.setDragHandler(new CanvasDragHandler());
			restoreLayout();
			applyConfig();
			// A Swing timer rather than game ticks, so the window still reacts if the client stops drawing
			visibilityTimer = new Timer(VISIBILITY_CHECK_MS, e -> update());
			visibilityTimer.start();
		});
		clientThread.invokeLater(() ->
		{
			loggedIn = GameStates.isInGame(client.getGameState());
		});
	}

	/** Closes the window. Call from any thread. */
	public void shutDown()
	{
		SwingUtilities.invokeLater(() ->
		{
			visibilityTimer.stop();
			flashers.values().forEach(Flasher::stop);
			flashers.clear();
			closeDropDown();
			window.dispose();
			window = null;
		});
	}

	/**
	 * @param usual the part's unscaled size until the user changes it
	 * @param min the smallest unscaled size that it still works at
	 * @param highlight tells the part when it's on the red alert background
	 * @param onClicked called with where in the part the user clicked
	 */
	public void add(Part part, PartPanel content, Dimension usual, Dimension min, Consumer<Boolean> highlight,
		Consumer<Point> onClicked)
	{
		canvas.add(part, content, usual, min, onClicked);
		flashers.put(part, new Flasher(on ->
		{
			if (on)
			{
				lit.add(part);
			}
			else
			{
				lit.remove(part);
			}
			canvas.setLit(part, on);
			frame.setHighlighted(!lit.isEmpty());
			highlight.accept(on);
		}));
		if (part.isOwn())
		{
			resize();
		}
		else
		{
			// It may have been given a new place
			layoutChanged();
		}
	}

	/** Takes out a part for an account that has gone. */
	public void remove(Part part)
	{
		Flasher flasher = flashers.remove(part);
		if (flasher != null)
		{
			flasher.stop();
			canvas.remove(part);
			publishShownParts();
			resize();
			update();
		}
	}

	/** Whether the user has this part turned on for the current character. Safe on any thread. */
	public boolean isShown(Part part)
	{
		return shownParts.contains(part);
	}

	/** Changes a part's usual unscaled size, for when it shows something else. */
	public void setUsualSize(Part part, Dimension usual, Dimension min)
	{
		if (canvas.setUsualSize(part, usual, min))
		{
			layoutChanged();
		}
	}

	/** Sets whether a part has something to show right now, for ones that come and go. */
	public void setAvailable(Part part, boolean available)
	{
		canvas.setAvailable(part, available);
		resize();
	}

	/** Sets whether another client is showing this account, so this window isn't needed. */
	public void setShownElsewhere(boolean shownElsewhere)
	{
		this.shownElsewhere = shownElsewhere;
		update();
	}

	/**
	 * Sets whether the window is shared by the accounts in every client.
	 *
	 * @param onSharedChanged called when the user rearranges it
	 * @param onShowAsked called when the user shows or hides it here while another client has it
	 */
	public void setCombined(boolean combined, Consumer<SharedWindow> onSharedChanged, Consumer<Boolean> onShowAsked)
	{
		this.onShowAsked = onShowAsked;
		this.onSharedChanged = onSharedChanged;
		if (this.combined != combined)
		{
			this.combined = combined;
			ownName = characterName.get();
			restore();
		}
	}

	/** Shows or hides the whole window, and remembers it. Call from any thread. */
	public void setShown(boolean shown)
	{
		// The rest happens when the setting changes, since the user can also change it in RuneLite's settings
		configManager.setConfiguration(PipWindowsConfig.GROUP, PipWindowsConfig.SHOW_WINDOW, shown);
	}

	/** Hides the window if the user has it shown, and shows it otherwise. Call from any thread. */
	public void toggleShown()
	{
		setShown(!config.showWindow());
	}

	private void setRolledUp(boolean rolledUp)
	{
		// As with hiding, the rest happens when the setting changes
		configManager.setConfiguration(PipWindowsConfig.GROUP, ROLLED_UP, rolledUp);
	}

	/** Sets what to call when the chat is shown, hidden or comes from another account. It may be called for less. */
	public void setOnChatChanged(Runnable onChatChanged)
	{
		this.onChatChanged = onChatChanged;
	}

	/** The account in another client whose chat should be shown, or empty for this client's own. */
	public String chatFrom()
	{
		Set<String> others = canvas.otherAccounts();
		if (!combined || others.isEmpty())
		{
			return "";
		}
		if (chatAccount != null && others.contains(chatAccount))
		{
			return chatAccount;
		}
		// While the one that was picked is away, this client's own is better than nothing, and then anyone who's there
		return ownName.isEmpty() ? others.iterator().next() : "";
	}

	/** Lets the user pick whose chat to show, if there's a choice. */
	public void openChatList()
	{
		if (!canvas.otherAccounts().isEmpty())
		{
			List<String> accounts = chatAccounts();
			openList(Part.CHAT, 0, accounts, accounts.indexOf(shownChatAccount()), picked -> pickChat(accounts.get(picked)));
		}
	}

	/** The characters whose chat can be shown, with this client's own first. */
	private List<String> chatAccounts()
	{
		List<String> accounts = new ArrayList<>(canvas.otherAccounts());
		if (!characterName.get().isEmpty())
		{
			accounts.add(0, characterName.get());
		}
		return accounts;
	}

	private String shownChatAccount()
	{
		return chatFrom().isEmpty() ? characterName.get() : chatFrom();
	}

	private void pickChat(String account)
	{
		saveChatAccount(account);
		if (!canvas.currentLayout().isShown(Part.CHAT))
		{
			canvas.setShown(Part.CHAT, true);
		}
		layoutChanged();
	}

	private void saveChatAccount(String account)
	{
		chatAccount = account;
		if (account == null)
		{
			configManager.unsetConfiguration(PipWindowsConfig.GROUP, COMBINED_CHAT);
		}
		else
		{
			configManager.setConfiguration(PipWindowsConfig.GROUP, COMBINED_CHAT, account);
		}
	}

	/** Arranges the window like the client that's showing it, to be ready to take over. */
	public void follow(SharedWindow shared)
	{
		configManager.setConfiguration(PipWindowsConfig.GROUP, COMBINED_LAYOUT, shared.getLayout());
		configManager.setConfiguration(PipWindowsConfig.GROUP, COMBINED_SCALE, shared.getScale());
		if (shared.getX() != null)
		{
			configManager.setConfiguration(PipWindowsConfig.GROUP, COMBINED_LOCATION, new Point(shared.getX(), shared.getY()));
		}
		saveChatAccount(shared.getChat());
		setRolledUp(shared.isRolledUp());
		followedHidden = shared.isHidden();
		setShown(!followedHidden);
		if (combined)
		{
			restore();
		}
	}

	/** How the shared window is arranged. */
	public SharedWindow shared()
	{
		Point location = savedLocation();
		return new SharedWindow(canvas.currentLayout().save(ownName), location == null ? null : location.x,
			location == null ? null : location.y, window.scale(), chatAccount, hidden, rolledUp);
	}

	private void restore()
	{
		canvas.setEditing(false);
		restoreLayout();
		window.restore(savedLocation(), savedScale());
	}

	/** Starts flashing a part, unless the user is already looking at that account's game. */
	public void flash(Part part, FlashStyle style)
	{
		// Other clients say themselves whether they're being looked at
		if (flashers.containsKey(part) && (!part.isOwn() || !clientUi.isFocused()))
		{
			flashers.get(part).start(style);
		}
	}

	public void stopFlashing(Part part)
	{
		if (flashers.containsKey(part))
		{
			flashers.get(part).stop();
		}
	}

	/** Whether a part is flashing, or staying lit, because of an alert that the user hasn't seen yet. */
	public boolean isAlerting(Part part)
	{
		Flasher flasher = flashers.get(part);
		return flasher != null && flasher.isOn();
	}

	/** Whether another client is showing this account in its window. */
	public boolean isShownElsewhere()
	{
		return shownElsewhere;
	}

	/** Whether the window is shared by the accounts in every client. */
	public boolean isCombined()
	{
		return combined;
	}

	/**
	 * Opens a list of choices under a part's heading. Clicking the window again closes it.
	 *
	 * @param headingHeight the heading's unscaled height
	 * @param selected index of the current choice
	 * @param onPicked called with the index the user picks
	 */
	public void openList(Part part, int headingHeight, List<String> options, int selected, IntConsumer onPicked)
	{
		Rectangle heading = canvas.heading(part, headingHeight);
		Point corner = canvas.getLocationOnScreen();
		heading.translate(corner.x, corner.y);
		openDropDown(heading, canvas.scale(), options, selected, onPicked);
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		loggedIn = GameStates.isInGame(event.getGameState());
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (window != null)
			{
				restore();
			}
		});
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (PipWindowsConfig.GROUP.equals(event.getGroup()))
		{
			SwingUtilities.invokeLater(this::applyConfig);
		}
	}

	private void applyConfig()
	{
		if (window != null)
		{
			window.setOpacity(config.opacity());
			boolean nowRolledUp = Boolean.TRUE.equals(
				configManager.getConfiguration(PipWindowsConfig.GROUP, ROLLED_UP, Boolean.class));
			if (hidden == config.showWindow() || rolledUp != nowRolledUp)
			{
				shownChanged(!config.showWindow(), nowRolledUp);
			}
			update();
		}
	}

	private void shownChanged(boolean hidden, boolean rolledUp)
	{
		boolean asking = hidden != this.hidden && hidden != followedHidden;
		this.hidden = hidden;
		this.rolledUp = rolledUp;
		frame.setRolledUp(rolledUp);
		closeDropDown();
		if (canvas.isEditing())
		{
			edit(false);
		}
		publishShownParts();
		resize();
		if (combined && !shownElsewhere)
		{
			onSharedChanged.accept(shared());
		}
		else if (combined && asking)
		{
			onShowAsked.accept(!hidden);
		}
	}

	private void update()
	{
		if (window == null)
		{
			return;
		}
		if (combined && !characterName.get().equals(ownName))
		{
			ownName = characterName.get();
			restore();
		}
		frame.refreshSkin();
		frame.setTitle(canvas.isEditing() ? "Editing" : config.showCharacterName() ? title() : "", canvas.isEditing());
		boolean focused = clientUi.isFocused();
		// The other accounts are still worth seeing while this one is logged out
		boolean wanted = !shownElsewhere && (loggedIn || !canvas.otherAccounts().isEmpty())
			&& canvas.isWorthShowing();
		// Back in the game (or nothing left to show), so the alerts have done their job
		flashers.forEach((part, flasher) ->
		{
			if (!wanted || focused && part.isOwn())
			{
				flasher.stop();
			}
		});
		// Editing is easier with the game in view, so that keeps the window up
		boolean visible = wanted && !hidden && (config.showWhen() == ShowWhen.ALWAYS || !focused || canvas.isEditing());
		if (dropDown != null && (!visible || dropDown.isPointerGone()))
		{
			closeDropDown();
		}
		window.setVisible(visible);
	}

	private String title()
	{
		int accounts = canvas.otherAccounts().size() + (characterName.get().isEmpty() ? 0 : 1);
		return canvas.otherAccounts().isEmpty() ? characterName.get() : accounts + (accounts == 1 ? " account" : " accounts");
	}

	private void clicked(Point at)
	{
		flashers.values().forEach(Flasher::stop);
		if (closeDropDown())
		{
			return;
		}
		if (frame.isOnEdit(at))
		{
			edit(!canvas.isEditing());
			return;
		}
		if (frame.isOnRollUp(at))
		{
			setRolledUp(!rolledUp);
			return;
		}
		Point inCanvas = SwingUtilities.convertPoint(frame, at, canvas);
		if (canvas.contains(inCanvas))
		{
			canvas.clicked(inCanvas);
		}
	}

	private void rightClicked(Point at)
	{
		flashers.values().forEach(Flasher::stop);
		closeDropDown();
		Point inCanvas = SwingUtilities.convertPoint(frame, at, canvas);
		Part part = canvas.contains(inCanvas) ? canvas.partAt(inCanvas) : null;
		Point corner = frame.getLocationOnScreen();
		menuPlace = new Rectangle(corner.x + at.x, corner.y + at.y, 0, 0);
		if (part == null)
		{
			openWindowMenu();
		}
		else
		{
			openPartMenu(part);
		}
	}

	/** What can be done with the part that was right-clicked. */
	private void openPartMenu(Part part)
	{
		Menu menu = new Menu();
		menu.add(canvas.isEditing() ? "Done editing" : "Edit", () -> edit(!canvas.isEditing()));
		menu.add("Hide " + part.toString().toLowerCase(), () -> setShown(part, false));
		List<String> accounts = chatAccounts();
		if (part.equals(Part.CHAT) && accounts.size() > 1)
		{
			for (String account : accounts)
			{
				if (account.equals(shownChatAccount()))
				{
					menu.selected = menu.rows.size();
				}
				menu.add("Chat: " + account, () -> pickChat(account));
			}
		}
		menu.open();
	}

	/** What can be done with the whole window. */
	private void openWindowMenu()
	{
		Menu menu = new Menu();
		if (!rolledUp)
		{
			menu.add(canvas.isEditing() ? "Done editing" : "Edit", () -> edit(!canvas.isEditing()));
		}
		menu.add(rolledUp ? "Roll down" : "Roll up", () -> setRolledUp(!rolledUp));
		menu.add("Hide window", () -> setShown(false));
		menu.open();
	}

	/** The rest of what can be changed, under the parts in edit mode. */
	private void updateButtons()
	{
		canvas.clearButtons();
		if (canvas.isEditing())
		{
			hiddenParts().forEach(part -> canvas.addButton("+ " + nameOf(part), () -> setShown(part, true)));
			canvas.addButton("Text -", () -> changeTextSize(-1));
			canvas.addButton("Text +", () -> changeTextSize(1));
			canvas.addButton(RESET, this::openReset);
		}
	}

	/** @param direction 1 for the next bigger size, or -1 for the next smaller one */
	private void changeTextSize(int direction)
	{
		double now = window.scale();
		TEXT_SCALES.stream().filter(scale -> (scale - now) * direction > 0.01)
			.min(Comparator.comparingDouble(scale -> Math.abs(scale - now))).ifPresent(window::setScale);
	}

	private void openReset()
	{
		menuPlace = canvas.buttonBounds(RESET);
		Point corner = canvas.getLocationOnScreen();
		menuPlace.translate(corner.x, corner.y);
		// It can't be undone, so make sure
		Menu sure = new Menu();
		sure.add("Reset everything", this::reset);
		sure.add("Cancel", () -> { });
		sure.open();
	}

	private List<Part> hiddenParts()
	{
		List<Part> hidden = new ArrayList<>(canvas.parts());
		hidden.removeIf(canvas.currentLayout()::isShown);
		return hidden;
	}

	/** A part's name in a list, with whose it is if there are several. */
	private String nameOf(Part part)
	{
		String account = part.isOwn() ? ownName : part.getAccount();
		return canvas.otherAccounts().isEmpty() || account.isEmpty() || part.equals(Part.CHAT) ? part.toString()
			: account + ": " + part.toString().toLowerCase();
	}

	private void setShown(Part part, boolean shown)
	{
		// Its account may have gone while the menu was open
		if (canvas.parts().contains(part))
		{
			canvas.setShown(part, shown);
			layoutChanged();
		}
	}

	/** Puts the parts, their sizes, the text size and the window's place back to how they were at first. */
	private void reset()
	{
		edit(false);
		if (combined)
		{
			saveChatAccount(null);
		}
		// In a shared window, the accounts are placed beside each other again
		canvas.setLayout(combined ? Layout.load(null, ownName) : new Layout());
		layoutChanged();
		window.reset();
	}

	/** Opens a list where the menu is or was. */
	private void openMenuList(List<String> rows, int selected, IntConsumer onPicked)
	{
		openDropDown(menuPlace, window.scale(), rows, selected, onPicked);
	}

	private void edit(boolean editing)
	{
		canvas.setEditing(editing);
		updateButtons();
		resize();
		update();
	}

	private void openDropDown(Rectangle below, double scale, List<String> options, int selected, IntConsumer onPicked)
	{
		dropDown = new DropDown(SwingUtilities.getWindowAncestor(frame), below, skin, options, selected, scale, picked ->
		{
			closeDropDown();
			onPicked.accept(picked);
		});
	}

	/** @return whether it was open */
	private boolean closeDropDown()
	{
		if (dropDown == null)
		{
			return false;
		}
		dropDown.dispose();
		dropDown = null;
		return true;
	}

	private void resize()
	{
		frame.configure(rolledUp ? new Dimension(canvas.baseSize().width, 0) : canvas.baseSize(), true);
		window.setBaseSize(frame.baseSize());
	}

	/** Makes the window follow an edge that's being dragged. */
	private void resizing()
	{
		frame.configure(canvas.baseSize(), true);
		window.resizeTo(frame.baseSize(), canvas.isLeftMoving(), canvas.isTopMoving());
	}

	private void layoutChanged()
	{
		publishShownParts();
		resize();
		if (!combined)
		{
			save(LAYOUT, canvas.currentLayout().save());
		}
		// The client that shows the window decides, and this one only follows
		else if (!shownElsewhere)
		{
			configManager.setConfiguration(PipWindowsConfig.GROUP, COMBINED_LAYOUT, canvas.currentLayout().save(ownName));
			onSharedChanged.accept(shared());
		}
	}

	private void restoreLayout()
	{
		String shared = combined ? configManager.getConfiguration(PipWindowsConfig.GROUP, COMBINED_LAYOUT) : null;
		chatAccount = combined ? configManager.getConfiguration(PipWindowsConfig.GROUP, COMBINED_CHAT) : null;
		canvas.setOwnName(combined ? ownName : null);
		// Before the layout, so that the other parts don't take the chat's place
		canvas.setChatFrom(chatFrom());
		canvas.setLayout(shared != null ? Layout.load(shared, ownName) : characterLayout());
		publishShownParts();
		resize();
	}

	private Layout characterLayout()
	{
		String own = configManager.getRSProfileConfiguration(PipWindowsConfig.GROUP, LAYOUT);
		String ownOld = configManager.getRSProfileConfiguration(PipWindowsConfig.GROUP, OLD_LAYOUT);
		String shared = configManager.getConfiguration(PipWindowsConfig.GROUP, LAYOUT);
		// A character's own layout comes first, even an old one
		return own != null ? Layout.load(own)
			: ownOld != null ? Layout.loadOld(ownOld)
			: shared != null ? Layout.load(shared)
			: Layout.loadOld(configManager.getConfiguration(PipWindowsConfig.GROUP, OLD_LAYOUT));
	}

	private void publishShownParts()
	{
		Set<Part> shown = new TreeSet<>(canvas.parts());
		shown.addAll(Part.OWN);
		shown.removeIf(part -> !canvas.currentLayout().isShown(part));
		if (hidden || rolledUp)
		{
			// It isn't drawn or shared while nobody can see it. The others still need to notice when to alert
			shown.remove(Part.CHAT);
		}
		shownParts = shown;
		updateButtons();
		canvas.setChatFrom(chatFrom());
		onChatChanged.run();
	}

	private void saveBounds(Point location, double scale)
	{
		if (!combined)
		{
			save(LOCATION, location);
			save(SCALE, scale);
		}
		else if (!shownElsewhere)
		{
			configManager.setConfiguration(PipWindowsConfig.GROUP, COMBINED_LOCATION, location);
			configManager.setConfiguration(PipWindowsConfig.GROUP, COMBINED_SCALE, scale);
			onSharedChanged.accept(shared());
		}
	}

	/** Saves for this character, and as the starting point for characters that have nothing saved yet. */
	private void save(String key, Object value)
	{
		configManager.setConfiguration(PipWindowsConfig.GROUP, key, value);
		if (configManager.getRSProfileKey() != null)
		{
			configManager.setRSProfileConfiguration(PipWindowsConfig.GROUP, key, value);
		}
	}

	private <T> T saved(String key, Class<T> type)
	{
		T own = configManager.getRSProfileConfiguration(PipWindowsConfig.GROUP, key, type);
		return own != null ? own : configManager.getConfiguration(PipWindowsConfig.GROUP, key, type);
	}

	private Point savedLocation()
	{
		Point shared = combined ? saved(COMBINED_LOCATION, Point.class) : null;
		// Until the shared window has been moved, it starts where this character's was
		return shared != null ? shared : saved(LOCATION, Point.class);
	}

	private double savedScale()
	{
		Double shared = combined ? saved(COMBINED_SCALE, Double.class) : null;
		Double scale = shared != null ? shared : saved(SCALE, Double.class);
		return scale == null ? 1 : scale;
	}

	/** Rows and what each one does. */
	private class Menu
	{
		private final List<String> rows = new ArrayList<>();
		private final List<Runnable> actions = new ArrayList<>();
		/** The row for what's already chosen, or -1. */
		private int selected = -1;

		private void add(String row, Runnable action)
		{
			rows.add(row);
			actions.add(action);
		}

		private void open()
		{
			openMenuList(rows, selected, picked -> actions.get(picked).run());
		}
	}

	/** Passes drags to the canvas in its own coordinates. */
	private class CanvasDragHandler implements PipWindow.DragHandler
	{
		@Override
		public boolean press(Point at)
		{
			boolean handled = !rolledUp && canvas.press(SwingUtilities.convertPoint(frame, at, canvas));
			if (handled)
			{
				closeDropDown();
			}
			return handled;
		}

		@Override
		public void drag(int dx, int dy)
		{
			canvas.drag(dx, dy);
		}

		@Override
		public void release()
		{
			canvas.release();
		}

		@Override
		public int hover(Point at)
		{
			return rolledUp ? Cursor.MOVE_CURSOR : canvas.hover(SwingUtilities.convertPoint(frame, at, canvas));
		}

		@Override
		public void leave()
		{
			canvas.leave();
		}
	}
}
