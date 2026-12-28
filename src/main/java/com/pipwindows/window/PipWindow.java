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

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import javax.swing.JComponent;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;

/**
 * A borderless always-on-top window: drag to move, drag the bottom right corner to resize.
 * It never takes keyboard focus and never sends anything to the game. Use on the Swing thread only.
 */
public class PipWindow
{
	private static final int GRIP = 16;

	private final JWindow window = new JWindow();
	private final BiConsumer<Point, Double> onMoved;
	private Dimension baseSize;
	private double scale;

	/**
	 * @param onMoved called with the new location and scale when the user finishes moving or resizing
	 */
	public PipWindow(JComponent content, Dimension baseSize, Point savedLocation, double savedScale,
		BiConsumer<Point, Double> onMoved)
	{
		this.baseSize = baseSize;
		this.scale = WindowGeometry.clampScale(savedScale);
		this.onMoved = onMoved;

		window.setFocusableWindowState(false);
		window.setAlwaysOnTop(true);
		window.setContentPane(content);
		window.setSize(WindowGeometry.scaled(baseSize, scale));
		window.setLocation(WindowGeometry.place(savedLocation, window.getSize(), usableScreens()));

		DragListener drag = new DragListener();
		content.addMouseListener(drag);
		content.addMouseMotionListener(drag);
	}

	public void setVisible(boolean visible)
	{
		if (window.isVisible() != visible)
		{
			window.setVisible(visible);
		}
	}

	public void setBaseSize(Dimension baseSize)
	{
		this.baseSize = baseSize;
		window.setSize(WindowGeometry.scaled(baseSize, scale));
		window.validate();
	}

	public void setOpacity(int percent)
	{
		GraphicsDevice device = window.getGraphicsConfiguration().getDevice();
		if (device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.TRANSLUCENT))
		{
			window.setOpacity(Math.max(20, Math.min(100, percent)) / 100f);
		}
	}

	public void dispose()
	{
		window.dispose();
	}

	private static List<Rectangle> usableScreens()
	{
		GraphicsEnvironment environment = GraphicsEnvironment.getLocalGraphicsEnvironment();
		List<Rectangle> screens = new ArrayList<>();
		screens.add(usableBounds(environment.getDefaultScreenDevice()));
		for (GraphicsDevice device : environment.getScreenDevices())
		{
			screens.add(usableBounds(device));
		}
		return screens;
	}

	private static Rectangle usableBounds(GraphicsDevice device)
	{
		GraphicsConfiguration configuration = device.getDefaultConfiguration();
		Rectangle bounds = configuration.getBounds();
		Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);
		return new Rectangle(bounds.x + insets.left, bounds.y + insets.top,
			bounds.width - insets.left - insets.right, bounds.height - insets.top - insets.bottom);
	}

	private class DragListener extends MouseAdapter
	{
		private Point pressedAt;
		private Point startLocation;
		private int startWidth;
		private boolean resizing;

		@Override
		public void mousePressed(MouseEvent e)
		{
			if (!SwingUtilities.isLeftMouseButton(e))
			{
				return;
			}
			pressedAt = e.getLocationOnScreen();
			startLocation = window.getLocation();
			startWidth = window.getWidth();
			resizing = inGrip(e);
		}

		@Override
		public void mouseDragged(MouseEvent e)
		{
			if (pressedAt == null)
			{
				return;
			}
			int dx = e.getXOnScreen() - pressedAt.x;
			int dy = e.getYOnScreen() - pressedAt.y;
			if (resizing)
			{
				scale = WindowGeometry.clampScale((startWidth + dx) / (double) baseSize.width);
				window.setSize(WindowGeometry.scaled(baseSize, scale));
				window.validate();
			}
			else
			{
				window.setLocation(startLocation.x + dx, startLocation.y + dy);
			}
		}

		@Override
		public void mouseReleased(MouseEvent e)
		{
			if (pressedAt != null && !pressedAt.equals(e.getLocationOnScreen()))
			{
				onMoved.accept(window.getLocation(), scale);
			}
			pressedAt = null;
		}

		@Override
		public void mouseMoved(MouseEvent e)
		{
			e.getComponent().setCursor(Cursor.getPredefinedCursor(
				inGrip(e) ? Cursor.SE_RESIZE_CURSOR : Cursor.MOVE_CURSOR));
		}

		private boolean inGrip(MouseEvent e)
		{
			return e.getX() >= window.getWidth() - GRIP && e.getY() >= window.getHeight() - GRIP;
		}
	}
}
