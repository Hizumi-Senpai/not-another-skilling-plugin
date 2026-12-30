package com.keida.nasp;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import javax.inject.Inject;
import net.runelite.client.input.MouseAdapter;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * A message with buttons at the top of the screen. It's for when a run is ready, whatever the
 * player is doing.
 */
class RunPrompt extends Overlay
{
	private static final Color BUTTON = new Color(75, 66, 50);
	private static final Color HOVER = new Color(110, 96, 70);
	private static final int WIDTH = 270;
	private static final int HEIGHT = 76;
	private static final int PADDING = 8;
	private static final int BUTTON_HEIGHT = 22;

	private final NaspPlugin plugin;
	private final Runnable[] ready;
	/** Where the mouse is and whether it was pressed on a button, both from the mouse thread. */
	private volatile Point mouse = new Point(-1, -1);
	private boolean pressed;

	final MouseAdapter clicks = new MouseAdapter()
	{
		@Override
		public MouseEvent mouseMoved(MouseEvent event)
		{
			mouse = event.getPoint();
			return event;
		}

		@Override
		public MouseEvent mousePressed(MouseEvent event)
		{
			int button = event.getButton() == MouseEvent.BUTTON1 && plugin.getPrompt() != null ? buttonAt(event.getPoint()) : -1;
			pressed = button >= 0;
			if (pressed)
			{
				// Otherwise the player would also walk to whatever is behind the button.
				event.consume();
				ready[button].run();
			}
			return event;
		}

		@Override
		public MouseEvent mouseReleased(MouseEvent event)
		{
			return swallow(event);
		}

		@Override
		public MouseEvent mouseClicked(MouseEvent event)
		{
			return swallow(event);
		}

		private MouseEvent swallow(MouseEvent event)
		{
			if (pressed)
			{
				event.consume();
			}
			return event;
		}
	};

	@Inject
	RunPrompt(NaspPlugin plugin)
	{
		this.plugin = plugin;
		ready = new Runnable[]{plugin::closePrompt, plugin::snooze, plugin::turnOff};
		setPosition(OverlayPosition.TOP_CENTER);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		String detail = plugin.getPrompt();
		if (detail == null)
		{
			return null;
		}
		draw(graphics, "Farming run ready", detail, new String[]{plugin.isOffering() ? "Go now" : "Okay", plugin.getSnoozeLabel(), "Turn off"}, buttonAt(mouse));
		return new Dimension(WIDTH, HEIGHT);
	}

	static void draw(Graphics2D graphics, String title, String detail, String[] labels, int hovered)
	{
		Sign.back(graphics, 0, 0, WIDTH, HEIGHT);
		graphics.setFont(FontManager.getRunescapeBoldFont());
		centre(graphics, title, WIDTH / 2, 20);
		graphics.setFont(FontManager.getRunescapeSmallFont());
		graphics.setColor(Color.WHITE);
		centre(graphics, detail, WIDTH / 2, 37);
		for (int i = 0; i < labels.length; i++)
		{
			Rectangle spot = button(i);
			graphics.setColor(i == hovered ? HOVER : BUTTON);
			graphics.fillRoundRect(spot.x, spot.y, spot.width, spot.height, 6, 6);
			graphics.setColor(Color.WHITE);
			centre(graphics, labels[i], (int) spot.getCenterX(), spot.y + 16);
		}
	}

	private static void centre(Graphics2D graphics, String text, int x, int y)
	{
		FontMetrics metrics = graphics.getFontMetrics();
		graphics.drawString(text, x - metrics.stringWidth(text) / 2, y);
	}

	/** Buttons share the width evenly along the bottom. */
	private static Rectangle button(int i)
	{
		int width = (WIDTH - PADDING * 4) / 3;
		return new Rectangle(PADDING + i * (width + PADDING), HEIGHT - PADDING - BUTTON_HEIGHT, width, BUTTON_HEIGHT);
	}

	/** @return which button is at this spot on the screen, or -1 */
	private int buttonAt(Point spot)
	{
		Rectangle bounds = getBounds();
		for (int i = 0; i < ready.length; i++)
		{
			if (button(i).contains(spot.x - bounds.x, spot.y - bounds.y))
			{
				return i;
			}
		}
		return -1;
	}
}
