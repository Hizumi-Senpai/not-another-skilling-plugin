package com.keida.nasp;

import static com.keida.nasp.Ui.DIM;
import static com.keida.nasp.Ui.card;
import static com.keida.nasp.Ui.heading;
import static com.keida.nasp.Ui.label;
import static com.keida.nasp.Ui.text;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

/** The side panel: a menu of skills, and behind each one its own page. */
class Pages extends PluginPanel
{
	private static final class Skill
	{
		private final Page page;
		private final BufferedImage icon;
		private String status = "";

		private Skill(Page page, BufferedImage icon)
		{
			this.page = page;
			this.icon = icon;
		}
	}

	private final Map<String, Skill> skills = new LinkedHashMap<>();
	private final Consumer<String> opened;
	private String open = "";

	/** @param opened called with the page the player goes to, or "" for the menu */
	Pages(Consumer<String> opened)
	{
		this.opened = opened;
	}

	void add(String name, Page page, BufferedImage icon)
	{
		skills.put(name, new Skill(page, icon));
	}

	/** One line about a skill for the menu. */
	void setStatus(String name, String status)
	{
		skills.get(name).status = status;
		if (open.isEmpty())
		{
			open("");
		}
	}

	/** @param name anything that isn't a page opens the menu */
	final void open(String name)
	{
		open = skills.containsKey(name) ? name : "";
		removeAll();
		if (open.isEmpty())
		{
			add(heading("What are we training?", ""));
			skills.forEach((skill, about) -> add(tile(skill, about)));
			add(text("More skills to come.", DIM, FontManager.getRunescapeSmallFont()));
		}
		else
		{
			add(back());
			add(skills.get(open).page);
		}
		revalidate();
		repaint();
	}

	private void go(String name)
	{
		open(name);
		opened.accept(name);
	}

	private JComponent back()
	{
		JLabel back = label("< All skills", DIM);
		back.setBorder(new EmptyBorder(0, 2, 2, 0));
		clickable(back, () -> go(""));
		return back;
	}

	private JComponent tile(String name, Skill skill)
	{
		JPanel tile = card();
		tile.setLayout(new BorderLayout(8, 0));
		JLabel icon = new JLabel(new ImageIcon(skill.icon));
		icon.setPreferredSize(new Dimension(28, 28));
		tile.add(icon, BorderLayout.WEST);
		JPanel words = new JPanel(new DynamicGridLayout(0, 1, 0, 1));
		words.setOpaque(false);
		JLabel title = label(name, Color.WHITE);
		title.setFont(FontManager.getRunescapeBoldFont());
		words.add(title);
		words.add(label(skill.status, DIM));
		tile.add(words, BorderLayout.CENTER);
		tile.add(label(">", DIM), BorderLayout.EAST);
		clickable(tile, () -> go(name));
		return tile;
	}

	private static void clickable(JComponent thing, Runnable action)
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
				thing.setBackground(ColorScheme.DARKER_GRAY_HOVER_COLOR);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				thing.setBackground(normal);
			}
		});
	}
}
