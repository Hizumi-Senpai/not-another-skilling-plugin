package com.keida.nasp;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import net.runelite.client.ui.FontManager;

/** Writes what to do with an item in the bank, so it can be read at a glance. */
final class BankLabels
{
	private static final Color TAKE = Color.WHITE;
	private static final Color NOTED = new Color(255, 170, 60);
	private static final Color PACKED = new Color(120, 220, 90);
	private static final Color BUY = new Color(255, 120, 100);
	private static final Color BADGE = new Color(0, 0, 0, 190);

	private BankLabels()
	{
	}

	/** In the run tab, where there's an empty row under each item to write in. */
	static void under(Graphics2D graphics, Rectangle item, Packing.Line line)
	{
		int y = item.y + item.height;
		if (line.getTakeNow() > 0)
		{
			y = centered(graphics, FontManager.getRunescapeBoldFont(), "Take " + Format.number(line.getTakeNow()), TAKE, item, y);
			if (line.noted)
			{
				centered(graphics, FontManager.getRunescapeFont(), "as notes", NOTED, item, y);
			}
		}
		else if (line.toBuy > 0)
		{
			centered(graphics, FontManager.getRunescapeBoldFont(), "Buy " + Format.number(line.toBuy), BUY, item, y);
		}
		else
		{
			centered(graphics, FontManager.getRunescapeBoldFont(), "Packed", PACKED, item, y);
		}
	}

	/** In the normal bank, where items are packed tight: a dark strip along the bottom of the icon. */
	static void badge(Graphics2D graphics, Rectangle item, Packing.Line line)
	{
		if (line.getTakeNow() <= 0)
		{
			return;
		}
		graphics.setFont(FontManager.getRunescapeSmallFont());
		FontMetrics metrics = graphics.getFontMetrics();
		String text = Format.number(line.getTakeNow()) + (line.noted ? " noted" : "");
		int width = Math.max(item.width, metrics.stringWidth(text) + 4);
		int height = metrics.getAscent();
		int x = item.x + (item.width - width) / 2;
		int y = item.y + item.height - height;
		graphics.setColor(BADGE);
		graphics.fillRect(x, y, width, height + 2);
		graphics.setColor(line.noted ? NOTED : TAKE);
		graphics.drawString(text, x + (width - metrics.stringWidth(text)) / 2, y + height);
	}

	/** @return where the next line down starts */
	private static int centered(Graphics2D graphics, Font font, String text, Color color, Rectangle item, int top)
	{
		graphics.setFont(font);
		FontMetrics metrics = graphics.getFontMetrics();
		int x = item.x + (item.width - metrics.stringWidth(text)) / 2;
		int y = top + metrics.getAscent();
		graphics.setColor(Color.BLACK);
		graphics.drawString(text, x + 1, y + 1);
		graphics.setColor(color);
		graphics.drawString(text, x, y);
		return top + metrics.getAscent() + 1;
	}
}
