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
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.JComponent;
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
	private static final String LAYOUT = "windowLayout";
	private static final int VISIBILITY_CHECK_MS = 200;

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
			canvas = new Canvas(skin, this::layoutChanged);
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
	 * @param size the part's unscaled size
	 * @param highlight tells the part when it's on the red alert background
	 * @param onClicked called with where in the part the user clicked
	 */
	public void add(Part part, JComponent content, Dimension size, Consumer<Boolean> highlight, Consumer<Point> onClicked)
	{
		canvas.add(part, content, size, onClicked);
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

	/** Changes a part's unscaled size. */
	public void setSize(Part part, Dimension size)
	{
		canvas.setSize(part, size);
		resize();
	}

	/** Sets whether a part has something to show right now, for ones that come and go. */
	public void setAvailable(Part part, boolean available)
	{
		canvas.setAvailable(part, available);
		resize();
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
		openDropDown(heading, canvas.scale(part), options, selected, onPicked);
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
				canvas.setArranging(false);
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
		frame.setTitle(canvas.isArranging() ? "Drag to arrange" : config.showCharacterName() ? characterName.get() : "",
			canvas.isArranging());
		boolean focused = clientUi.isFocused();
		boolean wanted = loggedIn && canvas.isWorthShowing();
		if (focused || !wanted)
		{
			// Back in the game (or nothing left to show), so the alerts have done their job
			flashers.values().forEach(Flasher::stop);
		}
		// Arranging is easier with the game in view, so that keeps the window up
		boolean visible = wanted && (config.showWhen() == ShowWhen.ALWAYS || !focused || canvas.isArranging());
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
			if (canvas.isArranging())
			{
				arrange(false);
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
		rows.add("Arrange and resize");
		for (Part part : Part.values())
		{
			rows.add((canvas.currentLayout().isShown(part) ? "Hide " : "Show ") + part.toString().toLowerCase());
		}
		rows.add("Reset layout");

		double scale = frame.getWidth() / (double) frame.baseSize().width;
		Rectangle title = new Rectangle(frame.getLocationOnScreen(), frame.titleSize());
		int listWidth = (int) Math.round(DropDown.width() * scale);
		title.x = title.x + title.width - listWidth;
		openDropDown(title, scale, rows, -1, picked ->
		{
			if (picked == 0)
			{
				arrange(true);
			}
			else if (picked <= Part.values().length)
			{
				Part part = Part.values()[picked - 1];
				canvas.setShown(part, !canvas.currentLayout().isShown(part));
				layoutChanged();
			}
			else
			{
				canvas.setLayout(new Layout());
				layoutChanged();
			}
		});
	}

	private void arrange(boolean arranging)
	{
		canvas.setArranging(arranging);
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

	private void layoutChanged()
	{
		publishShownParts();
		resize();
		save(LAYOUT, canvas.currentLayout().save());
	}

	private void restoreLayout()
	{
		canvas.setLayout(Layout.load(saved(LAYOUT, String.class)));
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
			return canvas.press(SwingUtilities.convertPoint(frame, at, canvas));
		}

		@Override
		public void drag(Point at)
		{
			canvas.drag(SwingUtilities.convertPoint(frame, at, canvas));
		}

		@Override
		public void release()
		{
			canvas.release();
		}

		@Override
		public int cursor(Point at)
		{
			return canvas.cursor(SwingUtilities.convertPoint(frame, at, canvas));
		}
	}
}
