package com.keida.naspconstruction;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.ComponentConstants;
import net.runelite.client.ui.overlay.components.LineComponent;

/** A box with a heading and a few lines that looks like our signs and messages, and not like RuneLite's own boxes. */
abstract class SignBox extends OverlayPanel
{
	private static final int MARGIN = 8;
	/** Room for the heading. */
	private static final int TOP = 24;
	/** Between a name and its number, and how wide the box gets for those. */
	private static final int GAP = 14;
	private static final int WIDEST = 260;

	/** What it was a moment ago, because the back has to be drawn first. */
	private Dimension size = new Dimension();
	/** The names with a number behind them, to make room for. */
	private final List<String> rows = new ArrayList<>();

	SignBox(NaspConstructionPlugin plugin)
	{
		super(plugin);
		setPosition(OverlayPosition.TOP_LEFT);
		panelComponent.setBackgroundColor(null);
		panelComponent.setBorder(new Rectangle(MARGIN, TOP, MARGIN, MARGIN));
	}

	void line(String text)
	{
		line(text, Color.WHITE);
	}

	void line(String text, Color color)
	{
		panelComponent.getChildren().add(LineComponent.builder().left(text).leftColor(color).build());
	}

	void line(String text, String value)
	{
		rows.add(text + value);
		panelComponent.getChildren().add(LineComponent.builder().left(text).right(value).build());
	}

	/** Draws the lines added so far under a heading. The box gets wider if that or a row wouldn't fit. */
	Dimension draw(Graphics2D graphics, String heading, Color color)
	{
		Font font = graphics.getFont();
		int row = Math.min(WIDEST, rows.stream().mapToInt(graphics.getFontMetrics()::stringWidth).max().orElse(-GAP) + GAP);
		rows.clear();
		graphics.setFont(FontManager.getRunescapeBoldFont());
		FontMetrics bold = graphics.getFontMetrics();
		int width = bold.stringWidth(heading);
		panelComponent.setPreferredSize(new Dimension(Math.max(ComponentConstants.STANDARD_WIDTH, Math.max(width, row) + 2 * MARGIN), 0));
		Sign.back(graphics, 0, 0, size.width, size.height);
		graphics.setColor(color);
		graphics.drawString(heading, Math.max(MARGIN, (size.width - width) / 2), 19);
		graphics.setFont(font);
		size = super.render(graphics);
		return size;
	}
}
