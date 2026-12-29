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

import com.pipwindows.PipWindowsConfig;
import java.awt.Dimension;
import java.awt.Point;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.ClientUI;

/**
 * What every display needs around its {@link PipWindow}: a position remembered per character, showing and
 * hiding, and flashing. Use on the Swing thread only.
 */
public class DisplayWindow
{
	private static final String LOCATION = "Location";
	private static final String SCALE = "Scale";
	private static final int VISIBILITY_CHECK_MS = 200;

	private final ConfigManager configManager;
	private final ClientUI clientUi;
	private final String keyPrefix;
	private final BooleanSupplier wanted;
	private final Supplier<String> characterName;
	private final GameSkin skin;
	private final JComponent content;
	private final GameFrame frame;
	private final PipWindow window;
	private final Flasher flasher;
	private final Timer visibilityTimer;
	private ShowWhen showWhen = ShowWhen.ALWAYS;
	private FlashStyle flashStyle = FlashStyle.OFF;
	private Consumer<Point> onContentClicked = at -> { };
	private DropDown dropDown;

	/**
	 * @param keyPrefix start of the config keys the position is saved under
	 * @param baseSize the content's unscaled size, without the frame around it
	 * @param defaultLeft how far left of the screen corner to open the first time, so windows don't overlap
	 * @param wanted whether the display currently has something to show
	 * @param characterName the name to show above the content
	 * @param highlight tells the content when it's on the red alert background
	 */
	public DisplayWindow(ConfigManager configManager, ClientUI clientUi, GameSkin skin, String keyPrefix,
		JComponent content, Dimension baseSize, int defaultLeft, BooleanSupplier wanted, Supplier<String> characterName,
		Consumer<Boolean> highlight)
	{
		this.configManager = configManager;
		this.clientUi = clientUi;
		this.keyPrefix = keyPrefix;
		this.wanted = wanted;
		this.characterName = characterName;
		this.skin = skin;
		this.content = content;

		frame = new GameFrame(content, baseSize, skin);
		flasher = new Flasher(highlighted ->
		{
			frame.setHighlighted(highlighted);
			highlight.accept(highlighted);
		});
		window = new PipWindow(frame, frame.baseSize(), saved(LOCATION, Point.class), savedScale(), defaultLeft,
			this::saveBounds);
		window.setOnClicked(this::clicked);
		// A Swing timer rather than game ticks, so the window still reacts if the client stops drawing
		visibilityTimer = new Timer(VISIBILITY_CHECK_MS, e -> update());
		visibilityTimer.start();
	}

	/** Sets what happens when the user clicks the content, given where in the content's own coordinates. */
	public void setOnContentClicked(Consumer<Point> onContentClicked)
	{
		this.onContentClicked = onContentClicked;
	}

	/**
	 * Opens a list of choices beside the window, or closes it if it's already open.
	 *
	 * @param selected index of the current choice
	 * @param onPicked called with the index the user picks
	 */
	public void toggleDropDown(List<String> options, int selected, IntConsumer onPicked)
	{
		if (closeDropDown())
		{
			return;
		}
		double scale = frame.getWidth() / (double) frame.baseSize().width;
		dropDown = new DropDown(SwingUtilities.getWindowAncestor(frame), skin, options, selected, scale, picked ->
		{
			closeDropDown();
			onPicked.accept(picked);
		});
	}

	/** Whether a config key only holds a window's saved position, so displays can ignore changes to it. */
	public static boolean isPositionKey(String key)
	{
		return key.endsWith(LOCATION) || key.endsWith(SCALE);
	}

	/** Moves the window to where the current character last had it. Call when the character changes. */
	public void restoreBounds()
	{
		window.restore(saved(LOCATION, Point.class), savedScale());
	}

	public void configure(Dimension baseSize, boolean nameShown, int opacity, ShowWhen showWhen, FlashStyle flashStyle)
	{
		this.showWhen = showWhen;
		this.flashStyle = flashStyle;
		frame.configure(baseSize, nameShown);
		window.setBaseSize(frame.baseSize());
		window.setOpacity(opacity);
		if (flashStyle == FlashStyle.OFF)
		{
			flasher.stop();
		}
		update();
	}

	/** Starts flashing, unless the user is already looking at the game. */
	public void flash()
	{
		if (!clientUi.isFocused())
		{
			flasher.start(flashStyle);
		}
	}

	public void stopFlashing()
	{
		flasher.stop();
	}

	public void dispose()
	{
		visibilityTimer.stop();
		flasher.stop();
		closeDropDown();
		window.dispose();
	}

	private void update()
	{
		frame.refreshSkin();
		frame.setCharacterName(characterName.get());
		boolean focused = clientUi.isFocused();
		boolean show = wanted.getAsBoolean();
		if (focused || !show)
		{
			// Back in the game (or nothing left to show), so the alert has done its job
			flasher.stop();
		}
		boolean visible = show && (showWhen == ShowWhen.ALWAYS || !focused);
		if (dropDown != null && (!visible || dropDown.isPointerGone()))
		{
			closeDropDown();
		}
		window.setVisible(visible);
	}

	private void clicked(Point at)
	{
		flasher.stop();
		Point inContent = SwingUtilities.convertPoint(frame, at, content);
		if (content.contains(inContent))
		{
			onContentClicked.accept(inContent);
		}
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

	private void saveBounds(Point location, double scale)
	{
		save(LOCATION, location);
		save(SCALE, scale);
	}

	/** Saves for this character, and as the starting point for characters that have no position yet. */
	private void save(String key, Object value)
	{
		configManager.setConfiguration(PipWindowsConfig.GROUP, keyPrefix + key, value);
		if (configManager.getRSProfileKey() != null)
		{
			configManager.setRSProfileConfiguration(PipWindowsConfig.GROUP, keyPrefix + key, value);
		}
	}

	private <T> T saved(String key, Class<T> type)
	{
		T own = configManager.getRSProfileConfiguration(PipWindowsConfig.GROUP, keyPrefix + key, type);
		return own != null ? own : configManager.getConfiguration(PipWindowsConfig.GROUP, keyPrefix + key, type);
	}

	private double savedScale()
	{
		Double scale = saved(SCALE, Double.class);
		return scale == null ? 1 : scale;
	}
}
