package com.keida.nasp;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import net.runelite.client.ui.FontManager;

/** A small sign floating over a patch or gardener: a picture of the item to use, its name, and what to do. */
final class Sign
{
	static final Color GOLD = new Color(240, 200, 90);
	private static final Color BACKGROUND = new Color(30, 26, 20, 215);
	private static final int PADDING = 6;
	private static final int GAP = 6;
	/** Room for the game's own arrow between the sign and the spot it's about. */
	private static final int LIFT = 48;

	private Sign()
	{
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

		graphics.setColor(BACKGROUND);
		graphics.fillRoundRect(left, top, width, height, 8, 8);
		graphics.setColor(GOLD);
		graphics.drawRoundRect(left, top, width - 1, height - 1, 8, 8);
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
