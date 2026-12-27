package com.keida.nasp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;

/** The pieces every page is made of, so they all look alike. */
final class Ui
{
	static final Color GOLD = new Color(240, 200, 90);
	static final Color GREEN = new Color(120, 220, 90);
	static final Color RED = new Color(235, 110, 90);
	static final Color DIM = ColorScheme.LIGHT_GRAY_COLOR;
	static final int TEXT_WIDTH = 190;

	private Ui()
	{
	}

	static JComponent progress(String text, double part)
	{
		// Paints its own text, since the usual one turns dark where the bar is filled.
		JProgressBar bar = new JProgressBar(0, 1000)
		{
			@Override
			protected void paintComponent(Graphics graphics)
			{
				super.paintComponent(graphics);
				FontMetrics metrics = graphics.getFontMetrics(getFont());
				graphics.setFont(getFont());
				graphics.setColor(Color.WHITE);
				graphics.drawString(text, (getWidth() - metrics.stringWidth(text)) / 2, (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
			}
		};
		bar.setValue((int) (part * 1000));
		bar.setFont(FontManager.getRunescapeSmallFont());
		bar.setForeground(new Color(70, 120, 50));
		bar.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		bar.setBorderPainted(false);
		bar.setPreferredSize(new Dimension(0, 18));
		return bar;
	}

	static JButton button(String text, Runnable action)
	{
		JButton button = new JButton(text);
		button.setFont(FontManager.getRunescapeSmallFont());
		button.setFocusable(false);
		button.addActionListener(e -> action.run());
		return button;
	}

	static JPanel card()
	{
		JPanel card = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(new EmptyBorder(6, 6, 6, 6));
		return card;
	}

	static JComponent heading(String left, String right)
	{
		JPanel row = new JPanel(new BorderLayout());
		row.setOpaque(false);
		row.setBorder(new EmptyBorder(8, 2, 0, 2));
		JLabel title = new JLabel(left);
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		row.add(title, BorderLayout.WEST);
		row.add(label(right, DIM), BorderLayout.EAST);
		return row;
	}

	/** A line with a name, an optional second line under it, and a value on the right. */
	static JPanel row(String name, String under, String value, Color valueColor)
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setOpaque(false);
		JPanel left = new JPanel(new DynamicGridLayout(0, 1, 0, 0));
		left.setOpaque(false);
		left.add(label(name, Color.WHITE));
		if (under != null)
		{
			left.add(label(under, DIM));
		}
		row.add(left, BorderLayout.CENTER);
		row.add(label(value, valueColor), BorderLayout.EAST);
		return row;
	}

	static JLabel label(String text, Color color)
	{
		JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
		return label;
	}

	static JLabel text(String text, Color color, Font font)
	{
		return text(text, color, font, TEXT_WIDTH);
	}

	/** Text that wraps. Everything shown comes from this plugin, but escape it anyway since it goes in as HTML. */
	static JLabel text(String text, Color color, Font font, int width)
	{
		String safe = text.replace("&", "&amp;").replace("<", "&lt;");
		JLabel label = new JLabel("<html><div style='width:" + width * 3 / 4 + "px'>" + safe + "</div></html>");
		label.setFont(font);
		label.setForeground(color);
		return label;
	}
}
