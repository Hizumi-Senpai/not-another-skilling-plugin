package com.keida.nasp;

import static com.keida.nasp.Ui.card;
import static com.keida.nasp.Ui.label;
import static com.keida.nasp.Ui.line;
import static com.keida.nasp.Ui.stack;

import java.awt.Color;
import java.awt.Dimension;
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
	private final Consumer<Look> picked;
	private Look look;
	private String open = "";

	/**
	 * @param opened called with the page the player goes to, or "" for the menu
	 * @param picked called when the player picks another look
	 */
	Pages(Look look, Consumer<String> opened, Consumer<Look> picked)
	{
		this.look = look;
		this.opened = opened;
		this.picked = picked;
	}

	void add(String name, Page page, BufferedImage icon)
	{
		page.setLook(look);
		skills.put(name, new Skill(page, icon));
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

	void setLook(Look newLook)
	{
		if (newLook != look)
		{
			look = newLook;
			skills.values().forEach(s -> s.page.setLook(newLook));
			open(open);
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
		Ui.use(look, shown == null ? Ui.GOLD : shown.page.color);
		setBackground(look.back);
		if (getParent() != null)
		{
			// What's below the page when it's a short one.
			getParent().setBackground(look.back);
		}
		add(top(shown != null));
		if (shown == null)
		{
			skills.forEach((skill, about) -> add(tile(skill, about)));
			add(Ui.note("More skills to come."));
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

	/** The way back to the menu, and the look to change with a click. */
	private JComponent top(boolean onPage)
	{
		JLabel back = label(onPage ? "< All skills" : "Pick a skill", onPage ? look.dim : look.title);
		if (onPage)
		{
			Ui.clickable(back, () -> go(""));
		}
		JLabel looks = label("Look: " + look + " >", look.now);
		looks.setToolTipText("Click for the next one: " + look.next());
		Ui.clickable(looks, () ->
		{
			Look next = look.next();
			setLook(next);
			picked.accept(next);
		});
		JPanel top = line(back, null, looks);
		top.setBorder(new EmptyBorder(0, 2, 3, 2));
		return top;
	}

	private JComponent tile(String name, Skill skill)
	{
		JLabel icon = new JLabel(new ImageIcon(skill.icon));
		icon.setPreferredSize(new Dimension(32, 32));
		Color color = look == Look.BOARD ? skill.page.color : Ui.accent();
		JPanel words = stack(1);
		JLabel title = label(name, look.title);
		title.setFont(Ui.bold());
		words.add(title);
		words.add(label(skill.status, look.dim));
		if (skill.page.getPart() > 0 && look != Look.MINIMAL)
		{
			words.add(Ui.bar(skill.page.getPart(), 1, 6, color));
		}
		JPanel tile = card();
		tile.add(line(icon, words, label(">", look.dim)));
		if (look != Look.MINIMAL)
		{
			tile.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 3, 0, 0, color), tile.getBorder()));
		}
		Ui.clickable(tile, () -> go(name));
		return tile;
	}
}
