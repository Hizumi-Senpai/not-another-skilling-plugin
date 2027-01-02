package com.keida.nasp;

import static com.keida.nasp.Ui.card;
import static com.keida.nasp.Ui.label;
import static com.keida.nasp.Ui.line;
import static com.keida.nasp.Ui.stack;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.ImageUtil;


/** The side panel: a menu of skills, and behind each one its own page. */
class Pages extends PluginPanel
{
	/** Always on screen, so a screenshot or recording shows which version it's about. */
	private static final String VERSION = "0.52.15";
	private static final int SOON_COLUMNS = 7;

	private static final class Skill
	{
		private final Page page;
		private final BufferedImage icon;
		private final boolean early;
		private String status = "";

		private Skill(Page page, BufferedImage icon, boolean early)
		{
			this.early = early;
			this.page = page;
			this.icon = icon;
		}
	}

	private final Map<String, Skill> skills = new LinkedHashMap<>();
	/** Skills that don't have a page yet, with their pictures. */
	private final Map<String, BufferedImage> soon = new LinkedHashMap<>();
	private final BufferedImage chains = ImageUtil.loadImageResource(Pages.class, "chains.png");
	private final Consumer<String> opened;
	private String open = "";

	/** @param opened called with the page the player goes to, or "" for the menu */
	Pages(Consumer<String> opened)
	{
		this.opened = opened;
		setBackground(Ui.BACK);
	}

	void add(String name, Page page, BufferedImage icon)
	{
		skills.put(name, new Skill(page, icon, false));
	}

	/** Adds a skill that works, but that still needs testing. */
	void addEarly(String name, Page page, BufferedImage icon)
	{
		skills.put(name, new Skill(page, icon, true));
	}

	/** Adds a skill that can't be opened yet. */
	void addSoon(String name, BufferedImage icon)
	{
		soon.put(name, icon);
	}

	/** One line about a skill for the menu. */
	void setStatus(String name, String status)
	{
		boolean changed = !status.equals(skills.get(name).status);
		skills.get(name).status = status;
		if (changed && open.isEmpty())
		{
			open("");
		}
	}

	/** @param name anything that isn't a page opens the menu */
	final void open(String name)
	{
		open = skills.containsKey(name) ? name : "";
		Skill shown = skills.get(open);
		removeAll();
		if (shown != null)
		{
			shown.page.drawIfNew();
		}
		if (getParent() != null)
		{
			// What's below the page when it's a short one.
			getParent().setBackground(Ui.BACK);
		}
		add(top(shown != null));
		if (shown == null)
		{
			skills.forEach((skill, about) -> addTile(skill, about, false));
			if (skills.values().stream().anyMatch(s -> s.early))
			{
				add(heading("Early versions, still being tested"));
				skills.forEach((skill, about) -> addTile(skill, about, true));
			}
			add(chained());
		}
		else
		{
			add(shown.page);
		}
		revalidate();
		repaint();
	}

	private void go(String name)
	{
		open(name);
		opened.accept(name);
	}

	private void addTile(String name, Skill skill, boolean early)
	{
		if (skill.early == early)
		{
			add(tile(name, skill));
		}
	}

	private static JLabel heading(String text)
	{
		JLabel title = label(text, Ui.DIM);
		title.setBorder(new EmptyBorder(6, 2, 0, 2));
		return title;
	}

	/** The way back to the menu. */
	private JComponent top(boolean onPage)
	{
		JLabel back = label(onPage ? "< All skills" : "Pick a skill", onPage ? Ui.DIM : Ui.TEXT);
		if (onPage)
		{
			Ui.clickable(back, () -> go(""));
		}
		JPanel top = line(back, null, label(VERSION, Ui.DIM));
		top.setBorder(new EmptyBorder(0, 2, 3, 2));
		return top;
	}

	/** The skills that are still being made, chained up. */
	private JComponent chained()
	{
		JPanel block = new JPanel(new GridLayout(0, SOON_COLUMNS))
		{
			@Override
			protected void paintChildren(Graphics g)
			{
				Graphics2D graphics = (Graphics2D) g.create();
				graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
				super.paintChildren(graphics);
				graphics.dispose();
				g.drawImage(chains, (getWidth() - chains.getWidth()) / 2, (getHeight() - chains.getHeight()) / 2, null);
			}
		};
		block.setBackground(Ui.CARD);
		soon.forEach((name, picture) ->
		{
			JLabel icon = new JLabel(new ImageIcon(picture));
			icon.setPreferredSize(new Dimension(0, chains.getHeight() / ((soon.size() + SOON_COLUMNS - 1) / SOON_COLUMNS)));
			icon.setToolTipText(name + " is on its way");
			block.add(icon);
		});
		JPanel all = stack(4);
		all.add(heading("On their way"));
		all.add(block);
		return all;
	}

	private JComponent tile(String name, Skill skill)
	{
		JLabel icon = new JLabel(new ImageIcon(skill.icon));
		icon.setPreferredSize(new Dimension(32, 32));
		Color color = skill.page.color;
		JPanel words = stack(1);
		JLabel title = label(name, Ui.TEXT);
		title.setFont(Ui.bold());
		words.add(title);
		words.add(label(skill.status, Ui.DIM));
		if (skill.page.getPart() > 0)
		{
			words.add(Ui.bar(skill.page.getPart(), 1, 6, color));
		}
		JPanel tile = card();
		tile.add(line(icon, words, label(">", Ui.DIM)));
		tile.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 3, 0, 0, color), new EmptyBorder(7, 7, 7, 7)));
		Ui.clickable(tile, () -> go(name));
		return tile;
	}
}
