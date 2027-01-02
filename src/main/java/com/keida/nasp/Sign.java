package com.keida.nasp;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;
import net.runelite.client.ui.FontManager;

/** A small sign floating over a patch or gardener: a picture of the item to use, its name, and what to do. */
final class Sign
{
	static final Color GOLD = Ui.GOLD;
	private static final Color BACKGROUND = new Color(30, 26, 20, 225);
	private static final int PADDING = 6;
	private static final int GAP = 6;
	/** Room for "1." in front of a step, and how big its number is on what to click. */
	private static final int NUMBER = 16;
	private static final int BADGE = 18;
	/** Room for the game's own arrow between the sign and the spot it's about. */
	static final int LIFT = 48;

	private Sign()
	{
	}

	/** The dark back with a gold edge that everything we put on screen has. Leaves the colour on gold. */
	static void back(Graphics2D graphics, int x, int y, int width, int height)
	{
		graphics.setColor(BACKGROUND);
		graphics.fillRoundRect(x, y, width, height, 8, 8);
		graphics.setColor(GOLD);
		graphics.setStroke(new BasicStroke(1));
		graphics.drawRoundRect(x, y, width - 1, height - 1, 8, 8);
	}

	/** A one-line sign to the left of a spot, for when what's above that shouldn't be covered. */
	static void drawBefore(Graphics2D graphics, String text, Rectangle spot)
	{
		FontMetrics bold = graphics.getFontMetrics(FontManager.getRunescapeBoldFont());
		int width = bold.stringWidth(text) + PADDING * 2;
		drawAt(graphics, text, Math.max(width / 2, spot.x - GAP - width / 2), (int) spot.getCenterY() - bold.getHeight() / 2 - PADDING);
	}

	/** A one-line sign whose top edge sits at this spot. */
	static void drawAt(Graphics2D graphics, String text, int x, int top)
	{
		FontMetrics bold = graphics.getFontMetrics(FontManager.getRunescapeBoldFont());
		int width = bold.stringWidth(text) + PADDING * 2;
		int height = bold.getHeight() + PADDING * 2;
		back(graphics, x - width / 2, top, width, height);
		graphics.setFont(FontManager.getRunescapeBoldFont());
		graphics.drawString(text, x - width / 2 + PADDING, top + PADDING + bold.getAscent());
	}

	/** How high a list of steps is. */
	static int height(Graphics2D graphics, int steps)
	{
		return PADDING * 2 + steps * graphics.getFontMetrics(FontManager.getRunescapeFont()).getHeight();
	}

	/** Numbered steps, with the one to do now in gold. @param first the number of the first one @param bottom the height on screen the sign ends at */
	static void steps(Graphics2D graphics, List<Visit.Step> steps, int first, int now, int x, int bottom)
	{
		FontMetrics bold = graphics.getFontMetrics(FontManager.getRunescapeBoldFont());
		FontMetrics plain = graphics.getFontMetrics(FontManager.getRunescapeFont());
		int width = steps.stream().mapToInt(s -> bold.stringWidth(s.text)).max().orElse(0) + NUMBER + PADDING * 2;
		int height = height(graphics, steps.size());
		int left = x - width / 2;
		int y = bottom - height;
		back(graphics, left, y, width, height);
		y += PADDING;
		for (int i = 0; i < steps.size(); i++)
		{
			graphics.setFont(i == now ? FontManager.getRunescapeBoldFont() : FontManager.getRunescapeFont());
			graphics.setColor(i == now ? GOLD : i < now ? Ui.DIM : Color.WHITE);
			graphics.drawString(Visit.number(first + i), left + PADDING, y + plain.getAscent());
			graphics.drawString(steps.get(i).text, left + PADDING + (first + i > 0 ? NUMBER : 0), y + plain.getAscent());
			y += plain.getHeight();
		}
	}

	/** What to click now: it glows, with an arrow over it and the number of the step on its corner. */
	static void next(Graphics2D graphics, Rectangle spot, int number)
	{
		double wave = Math.sin(System.currentTimeMillis() / 250.0);
		graphics.setColor(new Color(GOLD.getRed(), GOLD.getGreen(), GOLD.getBlue(), (int) (55 + 35 * wave)));
		graphics.fillRect(spot.x, spot.y, spot.width, spot.height);
		int x = (int) spot.getCenterX();
		int y = spot.y - 5 - (int) (3 * wave);
		Polygon arrow = new Polygon(new int[]{x, x - 11, x - 4, x - 4, x + 4, x + 4, x + 11}, new int[]{y, y - 12, y - 12, y - 24, y - 24, y - 12, y - 12}, 7);
		graphics.setColor(GOLD);
		graphics.fillPolygon(arrow);
		graphics.setColor(Color.BLACK);
		graphics.setStroke(new BasicStroke(1));
		graphics.drawPolygon(arrow);
		graphics.setFont(FontManager.getRunescapeBoldFont());
		FontMetrics bold = graphics.getFontMetrics();
		graphics.setColor(GOLD);
		graphics.fillOval(spot.x - BADGE / 2, spot.y - BADGE / 2, BADGE, BADGE);
		graphics.setColor(Color.BLACK);
		String text = Integer.toString(number);
		graphics.drawString(text, spot.x - bold.stringWidth(text) / 2, spot.y + bold.getAscent() / 2 - 1);
	}

	/**
	 * @param icon the item's picture, or null to leave it out
	 * @param title the item, or null to only show what to do
	 * @param x the middle of the spot on screen
	 * @param y the height of the spot on screen; the sign goes above it
	 */
	static void draw(Graphics2D graphics, BufferedImage icon, String title, String todo, int x, int y)
	{
		FontMetrics bold = graphics.getFontMetrics(FontManager.getRunescapeBoldFont());
		FontMetrics plain = graphics.getFontMetrics(FontManager.getRunescapeFont());
		int textWidth = Math.max(title == null ? 0 : bold.stringWidth(title), plain.stringWidth(todo));
		int textHeight = (title == null ? 0 : bold.getHeight()) + plain.getHeight();
		int iconWidth = icon == null ? 0 : icon.getWidth() + GAP;
		int width = PADDING * 2 + iconWidth + textWidth;
		int height = PADDING * 2 + Math.max(icon == null ? 0 : icon.getHeight(), textHeight);
		int left = x - width / 2;
		int top = y - LIFT - height;

		back(graphics, left, top, width, height);
		if (icon != null)
		{
			graphics.drawImage(icon, left + PADDING, top + (height - icon.getHeight()) / 2, null);
		}

		int textLeft = left + PADDING + iconWidth;
		int line = top + (height - textHeight) / 2;
		if (title != null)
		{
			graphics.setFont(FontManager.getRunescapeBoldFont());
			graphics.setColor(Color.WHITE);
			graphics.drawString(title, textLeft, line + bold.getAscent());
			line += bold.getHeight();
		}
		graphics.setFont(FontManager.getRunescapeFont());
		graphics.setColor(GOLD);
		graphics.drawString(todo, textLeft, line + plain.getAscent());
	}
}
