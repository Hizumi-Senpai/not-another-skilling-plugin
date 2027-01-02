package com.keida.naspconstruction;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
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

	/** What it was a moment ago, because the back has to be drawn first. */
	private Dimension size = new Dimension();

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
		panelComponent.getChildren().add(LineComponent.builder().left(text).right(value).build());
	}

	/** Draws the lines added so far under a heading. The box gets wider if that wouldn't fit. */
	Dimension draw(Graphics2D graphics, String heading, Color color)
	{
		Font font = graphics.getFont();
		graphics.setFont(FontManager.getRunescapeBoldFont());
		FontMetrics bold = graphics.getFontMetrics();
		int width = bold.stringWidth(heading);
		panelComponent.setPreferredSize(new Dimension(Math.max(ComponentConstants.STANDARD_WIDTH, width + 2 * MARGIN), 0));
		Sign.back(graphics, 0, 0, size.width, size.height);
		graphics.setColor(color);
		graphics.drawString(heading, Math.max(MARGIN, (size.width - width) / 2), 19);
		graphics.setFont(font);
		size = super.render(graphics);
		return size;
	}
}
