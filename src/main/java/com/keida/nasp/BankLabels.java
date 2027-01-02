package com.keida.nasp;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.client.ui.FontManager;

/** Writes what to do with an item in the bank, so it can be read at a glance. */
final class BankLabels
{
	private static final Color TAKE = Color.WHITE;
	private static final Color NAME = new Color(255, 200, 120);
	/** Every other column is empty, so a name can be this wide. */
	private static final int NAME_WIDTH = 90;
	/** From the left of an item to where the next one's name can start. */
	private static final int FIRST_WIDTH = 68;
	/** Four items with a column between them. */
	private static final int HEADING_WIDTH = 324;
	private static final Color NOTED = new Color(255, 170, 60);
	private static final Color BUY = new Color(255, 120, 100);
	private static final List<String> ACTIONS = List.of("Break", "Rub", "Drink", "Open", "Empty", "Teleport");
	/** What something also lets the player do, but is never the next step. */
	private static final Set<String> IDLE = Set.of("Wear", "Wield", "Equip", "Check", "Inspect", "Use", "Drop", "Destroy");
	/** Longer than this is the name of a place to go to. */
	private static final int LONGEST = 10;
	private static final Color BADGE = new Color(0, 0, 0, 190);

	private BankLabels()
	{
	}

	/** What goes above the first item, or null. @param wrong whether to flip the Note switch first @param top whether this is the part to click now @param left how many things still have to come out */
	static String heading(Packing.Line line, boolean wrong, boolean top, int left)
	{
		if (line.getTakeNow() <= 0 || line.isSwap())
		{
			return top && line.isTaken() ? "All packed" : null;
		}
		String note = "urn " + (line.noted ? "on" : "off") + " Note";
		return !top ? wrong ? "Then t" + note + " and take these" : "Then take these" : wrong ? "T" + note + ", then take these" : clicking(line.getTakeNow(), left);
	}

	private static String clicking(int amount, int left)
	{
		return BankClicks.isTyped(amount) ? "Click here. If it asks, type " + Format.number(amount) : left > 1 ? "Keep clicking here, the next one moves over" : "Last one, click here";
	}

	/** In the empty row above an item. @param clicking whether to draw a box around it as well, because that's the spot to click */
	static void heading(Graphics2D graphics, Rectangle first, String text, boolean clicking)
	{
		Color color = clicking || text.equals("All packed") ? Ui.GREEN : NOTED;
		graphics.setColor(color);
		graphics.fillRect(first.x, first.y - 23, HEADING_WIDTH, 1);
		if (clicking)
		{
			graphics.drawRect(first.x - 2, first.y - 2, first.width + 3, first.height);
			graphics.drawRect(first.x - 3, first.y - 3, first.width + 5, first.height + 2);
		}
		graphics.setFont(FontManager.getRunescapeBoldFont());
		shadowed(graphics, text, color, first.x, first.y - 8);
	}

	/**
	 * In the run tab, where there's an empty row under each item to write in.
	 *
	 * @param left where the tag buttons next to the first column end
	 * @param wrong whether to flip the Note switch first
	 */
	static void under(Graphics2D graphics, Rectangle item, int left, Packing.Line line, boolean wrong)
	{
		boolean turnOff = wrong && !line.noted;
		int y = item.y + item.height;
		graphics.setFont(FontManager.getRunescapeSmallFont());
		// There's less room under the first column, where names have to start further to the right.
		int width = Math.min(NAME_WIDTH, item.x - left + FIRST_WIDTH);
		for (String part : wrap(graphics.getFontMetrics(), width, line.need.getName(), line.isSwap() || turnOff ? 1 : 2))
		{
			y = centered(graphics, FontManager.getRunescapeSmallFont(), part, NAME, item, left, y);
		}
		if (line.isSwap())
		{
			y = centered(graphics, FontManager.getRunescapeBoldFont(), "Deposit note", NOTED, item, left, y);
			centered(graphics, FontManager.getRunescapeFont(), "then take " + Format.number(line.getTakeNow()), TAKE, item, left, y);
		}
		else if (line.getTakeNow() > 0)
		{
			y = centered(graphics, FontManager.getRunescapeBoldFont(), "Take " + Format.number(line.getTakeNow()), TAKE, item, left, y);
			if (turnOff)
			{
				centered(graphics, FontManager.getRunescapeFont(), "Turn off Note", BUY, item, left, y);
			}
		}
		else if (line.toBuy > 0)
		{
			centered(graphics, FontManager.getRunescapeBoldFont(), "Buy " + Format.number(line.toBuy), BUY, item, left, y);
		}
		else
		{
			centered(graphics, FontManager.getRunescapeBoldFont(), "Packed", Ui.GREEN, item, left, y);
		}
	}

	/** Breaks a name between words to fit under an item. What doesn't fit is cut off. */
	static List<String> wrap(FontMetrics metrics, int width, String name, int most)
	{
		List<String> lines = new ArrayList<>();
		String line = "";
		for (String word : name.split(" "))
		{
			String longer = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && metrics.stringWidth(longer) > width)
			{
				if (lines.size() == most - 1)
				{
					line += "..";
					break;
				}
				lines.add(line);
				longer = word;
			}
			line = longer;
		}
		lines.add(line);
		return lines;
	}

	/** What to say about something that isn't in the bank to point at, or null if it is. The game has nothing to say about those. */
	static String hover(Packing.Line line, boolean ironman, boolean wrong)
	{
		if (line.isSwap())
		{
			return line.need.getName() + "</br>Yours are noted. Deposit them, then take " + Format.number(line.getTakeNow());
		}
		if (line.getTakeNow() > 0)
		{
			return wrong ? line.need.getName() + "</br>Turn " + (line.noted ? "on" : "off") + " Note at the bottom first</br>Hold shift to take it anyway" : null;
		}
		return line.need.getName() + "</br>" + (line.isTaken() ? "Already packed" + (line.hasSpare() ? "</br>Hold shift to take more" : "") : ironman ? "You still need " + Format.number(line.toBuy)
			: "Buy " + Format.number(line.toBuy) + (line.price > 0 ? ", about " + Format.gp(line.price) + " each" : ""));
	}

	/** In the normal bank, where items are packed tight: a dark strip along the bottom of the icon. */
	static void badge(Graphics2D graphics, Rectangle item, Packing.Line line)
	{
		if (line.getTakeNow() <= 0 || line.isSwap())
		{
			return;
		}
		strip(graphics, item, Format.number(line.getTakeNow()) + (line.noted ? " noted" : ""), line.noted ? NOTED : TAKE);
	}

	/** The word for what to do with something that isn't used on anything: "Break", "Rub", "Drink". @param offers what the game lets the player do with it */
	static String action(String[] offers)
	{
		List<String> all = Arrays.stream(offers).filter(o -> o != null && !IDLE.contains(o)).collect(Collectors.toList());
		return ACTIONS.stream().filter(a -> all.stream().anyMatch(o -> o.contains(a))).findFirst()
			.orElse(all.isEmpty() ? "Use" : all.get(0).length() > LONGEST ? "Teleport" : all.get(0));
	}

	/** On something in the inventory, what to do with it. */
	static void word(Graphics2D graphics, Rectangle item, String text)
	{
		strip(graphics, item, text, Ui.GREEN);
	}

	private static void strip(Graphics2D graphics, Rectangle item, String text, Color color)
	{
		graphics.setFont(FontManager.getRunescapeSmallFont());
		FontMetrics metrics = graphics.getFontMetrics();
		int width = Math.max(item.width, metrics.stringWidth(text) + 4);
		int height = metrics.getAscent();
		int x = item.x + (item.width - width) / 2;
		int y = item.y + item.height - height;
		graphics.setColor(BADGE);
		graphics.fillRect(x, y, width, height + 2);
		graphics.setColor(color);
		graphics.drawString(text, x + (width - metrics.stringWidth(text)) / 2, y + height);
	}

	/** @return where the next line down starts */
	private static int centered(Graphics2D graphics, Font font, String text, Color color, Rectangle item, int left, int top)
	{
		graphics.setFont(font);
		FontMetrics metrics = graphics.getFontMetrics();
		int x = Math.max(left, item.x + (item.width - metrics.stringWidth(text)) / 2);
		shadowed(graphics, text, color, x, top + metrics.getAscent());
		return top + metrics.getAscent() + 1;
	}

	private static void shadowed(Graphics2D graphics, String text, Color color, int x, int y)
	{
		graphics.setColor(Color.BLACK);
		graphics.drawString(text, x + 1, y + 1);
		graphics.setColor(color);
		graphics.drawString(text, x, y);
	}
}
