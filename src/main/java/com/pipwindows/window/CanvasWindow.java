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
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
	private static final int VISIBILITY_CHECK_MS = 200;
	private static final List<String> TEXT_SIZES = Arrays.asList("Small", "Normal", "Large", "Larger", "Huge");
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
	private boolean othersIncluded;
	/** A copy of which parts the layout shows, for other threads. Never changed in place. */
	private volatile Set<Part> shownParts = EnumSet.noneOf(Part.class);

	private final Map<Part, Flasher> flashers = new EnumMap<>(Part.class);
	private final Set<Part> lit = EnumSet.noneOf(Part.class);
	private Canvas canvas;
	private GameFrame frame;
	private PipWindow window;
	private Timer visibilityTimer;
	private DropDown dropDown;

	/** Opens the window. Call from any thread, before the parts are added. */
	public void startUp()
	{
		SwingUtilities.invokeLater(() ->
		{
			canvas = new Canvas(skin, this::resizing, this::layoutChanged);
			frame = new GameFrame(canvas, canvas.baseSize(), skin);
			frame.setMenuShown(true);
			window = new PipWindow(frame, frame.baseSize(), saved(LOCATION, Point.class), savedScale(),
				this::saveBounds);
			window.setOnClicked(this::clicked);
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
		resize();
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

	/** Sets whether the layout has a place for other accounts. */
	public void setOthersIncluded(boolean included)
	{
		othersIncluded = included;
		if (includeOthers())
		{
			layoutChanged();
		}
	}

	/** @return whether that changed the layout */
	private boolean includeOthers()
	{
		if (canvas.currentLayout().isShown(Part.OTHER_INVENTORIES) == othersIncluded)
		{
			return false;
		}
		canvas.setShown(Part.OTHER_INVENTORIES, othersIncluded);
		return true;
	}

	/** Starts flashing a part, unless the user is already looking at the game. */
	public void flash(Part part, FlashStyle style)
	{
		if (!clientUi.isFocused())
		{
			flashers.get(part).start(style);
		}
	}

	public void stopFlashing(Part part)
	{
		flashers.get(part).stop();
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
				canvas.setEditing(false);
				restoreLayout();
				window.restore(saved(LOCATION, Point.class), savedScale());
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
			update();
		}
	}

	private void update()
	{
		if (window == null)
		{
			return;
		}
		frame.refreshSkin();
		frame.setTitle(canvas.isEditing() ? "Editing" : config.showCharacterName() ? characterName.get() : "",
			canvas.isEditing());
		boolean focused = clientUi.isFocused();
		// The other accounts are still worth seeing while this one is logged out
		boolean wanted = !shownElsewhere && (loggedIn || canvas.isShowing(Part.OTHER_INVENTORIES))
			&& canvas.isWorthShowing();
		if (focused || !wanted)
		{
			// Back in the game (or nothing left to show), so the alerts have done their job
			flashers.values().forEach(Flasher::stop);
		}
		// Editing is easier with the game in view, so that keeps the window up
		boolean visible = wanted && (config.showWhen() == ShowWhen.ALWAYS || !focused || canvas.isEditing());
		if (dropDown != null && (!visible || dropDown.isPointerGone()))
		{
			closeDropDown();
		}
		window.setVisible(visible);
	}

	private void clicked(Point at)
	{
		flashers.values().forEach(Flasher::stop);
		if (closeDropDown())
		{
			return;
		}
		if (frame.isOnMenu(at))
		{
			if (canvas.isEditing())
			{
				edit(false);
			}
			else
			{
				openMenu();
			}
			return;
		}
		Point inCanvas = SwingUtilities.convertPoint(frame, at, canvas);
		if (canvas.contains(inCanvas))
		{
			canvas.clicked(inCanvas);
		}
	}

	private void openMenu()
	{
		List<String> rows = new ArrayList<>();
		rows.add("Edit");
		rows.add("Text size");
		List<Part> parts = new ArrayList<>(EnumSet.complementOf(EnumSet.of(Part.OTHER_INVENTORIES)));
		for (Part part : parts)
		{
			rows.add((canvas.currentLayout().isShown(part) ? "Hide " : "Show ") + part.toString().toLowerCase());
		}
		rows.add("Reset layout");

		openTitleList(rows, -1, picked ->
		{
			int part = picked - 2;
			if (picked == 0)
			{
				edit(true);
			}
			else if (picked == 1)
			{
				openTitleList(TEXT_SIZES, TEXT_SCALES.indexOf(window.scale()),
					size -> window.setScale(TEXT_SCALES.get(size)));
			}
			else if (part < parts.size())
			{
				canvas.setShown(parts.get(part), !canvas.currentLayout().isShown(parts.get(part)));
				layoutChanged();
			}
			else
			{
				canvas.setLayout(new Layout());
				includeOthers();
				layoutChanged();
			}
		});
	}

	/** Opens a list under the menu button. */
	private void openTitleList(List<String> rows, int selected, IntConsumer onPicked)
	{
		Rectangle title = new Rectangle(frame.getLocationOnScreen(), frame.titleSize());
		int listWidth = (int) Math.round(DropDown.width() * window.scale());
		title.x = title.x + title.width - listWidth;
		openDropDown(title, window.scale(), rows, selected, onPicked);
	}

	private void edit(boolean editing)
	{
		canvas.setEditing(editing);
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
		frame.configure(canvas.baseSize(), true);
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
		save(LAYOUT, canvas.currentLayout().save());
	}

	private void restoreLayout()
	{
		String own = configManager.getRSProfileConfiguration(PipWindowsConfig.GROUP, LAYOUT);
		String ownOld = configManager.getRSProfileConfiguration(PipWindowsConfig.GROUP, OLD_LAYOUT);
		String shared = configManager.getConfiguration(PipWindowsConfig.GROUP, LAYOUT);
		// A character's own layout comes first, even an old one
		canvas.setLayout(own != null ? Layout.load(own)
			: ownOld != null ? Layout.loadOld(ownOld)
			: shared != null ? Layout.load(shared)
			: Layout.loadOld(configManager.getConfiguration(PipWindowsConfig.GROUP, OLD_LAYOUT)));
		includeOthers();
		publishShownParts();
		resize();
	}

	private void publishShownParts()
	{
		Set<Part> shown = EnumSet.noneOf(Part.class);
		for (Part part : Part.values())
		{
			if (canvas.currentLayout().isShown(part))
			{
				shown.add(part);
			}
		}
		shownParts = shown;
	}

	private void saveBounds(Point location, double scale)
	{
		save(LOCATION, location);
		save(SCALE, scale);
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

	private double savedScale()
	{
		Double scale = saved(SCALE, Double.class);
		return scale == null ? 1 : scale;
	}

	/** Passes drags to the canvas in its own coordinates. */
	private class CanvasDragHandler implements PipWindow.DragHandler
	{
		@Override
		public boolean press(Point at)
		{
			boolean handled = canvas.press(SwingUtilities.convertPoint(frame, at, canvas));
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
			return canvas.hover(SwingUtilities.convertPoint(frame, at, canvas));
		}

		@Override
		public void leave()
		{
			canvas.leave();
		}
	}
}
