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
import java.awt.MouseInfo;
import java.awt.PointerInfo;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JComponent;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;

/**
 * A borderless always-on-top window: drag to move. Its content handles dragging edges.
 * It never takes keyboard focus and never sends anything to the game. Use on the Swing thread only.
 */
public class PipWindow
{
	private final JWindow window = new JWindow();
	private final BiConsumer<Point, Double> onMoved;
	private final Supplier<Point> pointer;
	private Dimension baseSize;
	private double scale;
	/** Where the window was put, before any shift to keep it on screen as its content grows. */
	private Point placedAt;
	private boolean movedByContent;
	private Consumer<Point> onClicked = at -> { };
	private Consumer<Point> onRightClicked = at -> { };
	private DragHandler dragHandler;

	/** Lets the content handle some drags itself, given in window coordinates. */
	interface DragHandler
	{
		/** @return whether to handle this drag, instead of it moving the window */
		boolean press(Point at);

		/** Called with how far the pointer is from where it was pressed. */
		void drag(int dx, int dy);

		void release();

		/** Called as the pointer moves over the window. Returns the cursor to show. */
		int hover(Point at);

		/** Called when the pointer leaves the window. */
		void leave();
	}

	/**
	 * @param onMoved called with the new location and scale when the user finishes moving or resizing the window
	 */
	public PipWindow(JComponent content, Dimension baseSize, Point savedLocation, double savedScale,
		BiConsumer<Point, Double> onMoved)
	{
		this(content, baseSize, savedLocation, savedScale, onMoved, PipWindow::pointerLocation);
	}

	PipWindow(JComponent content, Dimension baseSize, Point savedLocation, double savedScale,
		BiConsumer<Point, Double> onMoved, Supplier<Point> pointer)
	{
		this.pointer = pointer;
		this.baseSize = baseSize;
		this.onMoved = onMoved;

		window.setFocusableWindowState(false);
		window.setAlwaysOnTop(true);
		window.setContentPane(content);
		restore(savedLocation, savedScale);

		DragListener drag = new DragListener();
		content.addMouseListener(drag);
		content.addMouseMotionListener(drag);
	}

	/** Moves to a saved location and scale, or the default place if the location is null or off-screen. */
	public final void restore(Point savedLocation, double savedScale)
	{
		scale = WindowGeometry.clampScale(savedScale);
		Dimension size = WindowGeometry.scaled(baseSize, scale);
		placedAt = WindowGeometry.place(savedLocation, size, usableScreens());
		window.setBounds(new Rectangle(placedAt, size));
		window.validate();
	}

	/** Goes back to the default place and scale. */
	void reset()
	{
		restore(null, 1);
		onMoved.accept(placedAt, scale);
	}

	/** Sets what happens when the user clicks the window without dragging it, given where in the window. */
	public void setOnClicked(Consumer<Point> onClicked)
	{
		this.onClicked = onClicked;
	}

	/** Like {@link #setOnClicked}, for the right button. */
	void setOnRightClicked(Consumer<Point> onRightClicked)
	{
		this.onRightClicked = onRightClicked;
	}

	void setDragHandler(DragHandler dragHandler)
	{
		this.dragHandler = dragHandler;
	}

	public void setVisible(boolean visible)
	{
		if (window.isVisible() != visible)
		{
			window.setVisible(visible);
		}
	}

	/** Changes the unscaled size, moving the window only if it would otherwise grow off the screen. */
	public void setBaseSize(Dimension baseSize)
	{
		if (this.baseSize.equals(baseSize))
		{
			return;
		}
		this.baseSize = baseSize;
		window.setBounds(WindowGeometry.resized(placedAt, window.getBounds(), WindowGeometry.scaled(baseSize, scale),
			usableScreens()));
		window.validate();
	}

	/** Changes the size while an edge is being dragged, holding the right or bottom side still if the opposite one moves. */
	void resizeTo(Dimension baseSize, boolean keepRight, boolean keepBottom)
	{
		this.baseSize = baseSize;
		Dimension size = WindowGeometry.scaled(baseSize, scale);
		Rectangle now = window.getBounds();
		placedAt = new Point(keepRight ? now.x + now.width - size.width : now.x,
			keepBottom ? now.y + now.height - size.height : now.y);
		window.setBounds(new Rectangle(placedAt, size));
		window.validate();
		movedByContent = true;
	}

	double scale()
	{
		return scale;
	}

	/** Changes how big everything is, moving the window only if it would otherwise grow off the screen. */
	void setScale(double scale)
	{
		this.scale = WindowGeometry.clampScale(scale);
		window.setBounds(WindowGeometry.resized(placedAt, window.getBounds(),
			WindowGeometry.scaled(baseSize, this.scale), usableScreens()));
		window.validate();
		onMoved.accept(placedAt, this.scale);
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

	static Rectangle usableBounds(GraphicsDevice device)
	{
		GraphicsConfiguration configuration = device.getDefaultConfiguration();
		Rectangle bounds = configuration.getBounds();
		Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);
		return new Rectangle(bounds.x + insets.left, bounds.y + insets.top,
			bounds.width - insets.left - insets.right, bounds.height - insets.top - insets.bottom);
	}

	private static Rectangle keepOffScalingBoundary(Rectangle bounds, Point pointer)
	{
		Rectangle pointerScreen = null;
		Set<Double> scalings = new HashSet<>();
		for (GraphicsDevice device : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices())
		{
			GraphicsConfiguration configuration = device.getDefaultConfiguration();
			scalings.add(configuration.getDefaultTransform().getScaleX());
			if (configuration.getBounds().contains(pointer))
			{
				pointerScreen = configuration.getBounds();
			}
		}
		return scalings.size() > 1 && pointerScreen != null ? WindowGeometry.inside(bounds, pointerScreen) : bounds;
	}

	/** The pointer in the coordinates of the screen it's on, or null if there's no pointer. */
	private static Point pointerLocation()
	{
		PointerInfo info = MouseInfo.getPointerInfo();
		return info == null ? null : info.getLocation();
	}

	/**
	 * Screens with different scaling (e.g. 150% and 100%) each have their own coordinates, and Java enlarges or
	 * shrinks a window that crosses between them. So this works from the pointer's own screen instead of
	 * the mouse event's coordinates, sets the size again with every move, and never leaves a window
	 * sitting across two such screens.
	 */
	private class DragListener extends MouseAdapter
	{
		private Point pressedAt;
		private Point grabbedAt;
		private boolean handledByContent;

		@Override
		public void mousePressed(MouseEvent e)
		{
			Point at = pointer.get();
			if (!SwingUtilities.isLeftMouseButton(e) || at == null)
			{
				return;
			}
			movedByContent = false;
			handledByContent = dragHandler != null && dragHandler.press(e.getPoint());
			pressedAt = at;
			grabbedAt = e.getPoint();
		}

		@Override
		public void mouseDragged(MouseEvent e)
		{
			Point at = pointer.get();
			if (pressedAt == null || at == null)
			{
				return;
			}
			if (!handledByContent)
			{
				moveTo(at);
			}
			else if (window.getGraphicsConfiguration().getBounds().contains(at))
			{
				dragHandler.drag(at.x - pressedAt.x, at.y - pressedAt.y);
			}
		}

		@Override
		public void mouseReleased(MouseEvent e)
		{
			if (SwingUtilities.isRightMouseButton(e))
			{
				if (pressedAt == null && e.getComponent().contains(e.getPoint()))
				{
					onRightClicked.accept(e.getPoint());
				}
				return;
			}
			if (handledByContent && SwingUtilities.isLeftMouseButton(e))
			{
				handledByContent = false;
				pressedAt = null;
				dragHandler.release();
				if (movedByContent)
				{
					onMoved.accept(placedAt, scale);
				}
				return;
			}
			if (pressedAt == null || !SwingUtilities.isLeftMouseButton(e))
			{
				return;
			}
			Point at = pointer.get();
			if (pressedAt.equals(at))
			{
				onClicked.accept(grabbedAt);
			}
			else
			{
				if (at != null)
				{
					moveTo(at);
				}
				placedAt = window.getLocation();
				onMoved.accept(placedAt, scale);
			}
			pressedAt = null;
		}

		@Override
		public void mouseMoved(MouseEvent e)
		{
			e.getComponent().setCursor(Cursor.getPredefinedCursor(
				dragHandler == null ? Cursor.MOVE_CURSOR : dragHandler.hover(e.getPoint())));
		}

		@Override
		public void mouseExited(MouseEvent e)
		{
			if (dragHandler != null)
			{
				dragHandler.leave();
			}
		}

		private void moveTo(Point at)
		{
			Rectangle bounds = new Rectangle(new Point(at.x - grabbedAt.x, at.y - grabbedAt.y),
				WindowGeometry.scaled(baseSize, scale));
			window.setBounds(keepOffScalingBoundary(bounds, at));
			placedAt = window.getLocation();
			window.validate();
		}
	}
}
