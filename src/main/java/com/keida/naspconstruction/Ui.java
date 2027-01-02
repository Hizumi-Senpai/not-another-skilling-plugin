package com.keida.naspconstruction;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;

/** The pieces every page is made of, and their colours. Only for the Swing thread. */
final class Ui
{
	static final Color GOLD = new Color(240, 200, 90);
	static final Color GREEN = new Color(120, 220, 90);
	static final Color BLUE = new Color(111, 168, 220);
	static final Color RED = new Color(235, 110, 90);
	static final int TEXT_WIDTH = 196;
	static final Color BACK = new Color(0x282828);
	static final Color CARD = new Color(0x1e1e1e);
	static final Color LINE = new Color(0x3f3f3f);
	static final Color TEXT = Color.WHITE;
	static final Color DIM = new Color(0xa5a5a5);

	/** The colour of the skill whose page is being drawn. */
	private static Color accent = GOLD;

	private Ui()
	{
	}

	/** Bars and main buttons made after this are in this colour. */
	static void use(Color skill)
	{
		accent = skill;
	}

	static Color accent()
	{
		return accent;
	}

	static Font small()
	{
		return FontManager.getRunescapeSmallFont();
	}

	static Font bold()
	{
		return FontManager.getRunescapeBoldFont();
	}

	/** A bar that's filled up so far, in one piece or several. */
	static JComponent bar(double part, int pieces, int height, Color color)
	{
		JComponent bar = new JComponent()
		{
			@Override
			protected void paintComponent(Graphics graphics)
			{
				int filled = (int) Math.round(getWidth() * part);
				int top = (getHeight() - height) / 2;
				graphics.setColor(LINE);
				graphics.fillRect(0, top, getWidth(), height);
				graphics.setColor(color);
				graphics.fillRect(0, top, filled, height);
				graphics.setColor(CARD);
				for (int i = 1; i < pieces; i++)
				{
					graphics.fillRect(getWidth() * i / pieces - 1, top, 2, height);
				}
			}
		};
		bar.setPreferredSize(new Dimension(0, height));
		return bar;
	}

	/** The one thing to press on a page. */
	static JComponent mainButton(String text, Runnable action)
	{
		JLabel button = pressable(text, new Color(accent.getRed() / 2, accent.getGreen() / 2, accent.getBlue() / 2), action);
		button.setFont(bold());
		button.setBorder(new EmptyBorder(6, 4, 6, 4));
		return button;
	}

	static JComponent button(String text, Runnable action)
	{
		return pressable(text, LINE, action);
	}

	/** @param action what a click does, or null if it can't be used now */
	static JLabel pressable(String text, Color color, Runnable action)
	{
		JLabel button = label(text, action == null ? LINE : Color.WHITE);
		button.setHorizontalAlignment(JLabel.CENTER);
		button.setBorder(new EmptyBorder(4, 6, 4, 6));
		button.setBackground(action == null ? CARD : color);
		button.setOpaque(true);
		if (action != null)
		{
			clickable(button, action);
		}
		return button;
	}

	static void clickable(JComponent thing, Runnable action)
	{
		Color normal = thing.getBackground();
		thing.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		thing.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseReleased(MouseEvent e)
			{
				if (e.getButton() == MouseEvent.BUTTON1 && thing.contains(e.getPoint()))
				{
					action.run();
				}
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				if (thing.isOpaque())
				{
					thing.setBackground(normal.brighter());
				}
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				thing.setBackground(normal);
			}
		});
	}

	/** Things under each other. */
	static JPanel stack(int gap)
	{
		JPanel stack = new JPanel(new DynamicGridLayout(0, 1, 0, gap));
		stack.setOpaque(false);
		return stack;
	}

	static JPanel card()
	{
		JPanel card = stack(4);
		card.setOpaque(true);
		card.setBackground(CARD);
		card.setBorder(new EmptyBorder(7, 7, 7, 7));
		return card;
	}

	/** The card with what to do now. */
	static JPanel hero()
	{
		JPanel card = card();
		card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(2, 0, 0, 0, accent), card.getBorder()));
		return card;
	}

	/** Something on the left, something in the middle that takes what's left, and something on the right. Any can be null. */
	static JPanel line(JComponent left, JComponent middle, JComponent right)
	{
		JPanel line = new JPanel(new BorderLayout(5, 0));
		line.setOpaque(false);
		if (left != null)
		{
			line.add(left, BorderLayout.WEST);
		}
		if (middle != null)
		{
			line.add(middle, BorderLayout.CENTER);
		}
		if (right != null)
		{
			line.add(right, BorderLayout.EAST);
		}
		return line;
	}

	/** A line with a name, an optional second line under it, and a value on the right. */
	static JPanel row(String name, String under, String value, Color valueColor)
	{
		return line(null, names(name, TEXT, under), label(value, valueColor));
	}

	/** A name with an optional smaller line under it. */
	static JPanel names(String name, Color color, String under)
	{
		JPanel names = stack(0);
		names.add(label(name, color));
		if (under != null)
		{
			names.add(label(under, DIM));
		}
		return names;
	}

	static JLabel label(String text, Color color)
	{
		JLabel label = new JLabel(text);
		label.setFont(small());
		label.setForeground(color);
		return label;
	}

	static JComponent title(String text)
	{
		return wrap(text, GOLD, bold(), TEXT_WIDTH);
	}

	static JComponent text(String text)
	{
		return wrap(text, TEXT, small(), TEXT_WIDTH);
	}

	static JComponent note(String text)
	{
		return wrap(text, DIM, small(), TEXT_WIDTH);
	}

	/** Text that goes on on the next line. Labels do that too with HTML, but those take many times longer to make. */
	static JComponent wrap(String text, Color color, Font font, int width)
	{
		List<String> lines = new ArrayList<>();
		JComponent wrapped = new JComponent()
		{
			@Override
			protected void paintComponent(Graphics graphics)
			{
				Object hints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
				if (hints instanceof Map)
				{
					((Graphics2D) graphics).addRenderingHints((Map<?, ?>) hints);
				}
				graphics.setFont(font);
				graphics.setColor(getForeground());
				FontMetrics metrics = graphics.getFontMetrics();
				for (int i = 0; i < lines.size(); i++)
				{
					graphics.drawString(lines.get(i), 0, i * metrics.getHeight() + metrics.getAscent());
				}
			}
		};
		wrapped.setForeground(color);
		FontMetrics metrics = wrapped.getFontMetrics(font);
		String line = "";
		for (String word : text.split(" "))
		{
			String longer = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && metrics.stringWidth(longer) > width)
			{
				lines.add(line);
				longer = word;
			}
			line = longer;
		}
		lines.add(line);
		wrapped.setPreferredSize(new Dimension(width, lines.size() * metrics.getHeight()));
		return wrapped;
	}
}
