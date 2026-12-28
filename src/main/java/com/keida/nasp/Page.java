package com.keida.nasp;

import static com.keida.nasp.Ui.bar;
import static com.keida.nasp.Ui.card;
import static com.keida.nasp.Ui.label;
import static com.keida.nasp.Ui.line;
import static com.keida.nasp.Ui.text;
import static com.keida.nasp.Ui.wrap;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.DynamicGridLayout;

/** One skill's page in the side panel. Only for the Swing thread. */
abstract class Page extends JPanel
{
	private static final Dimension ICON = new Dimension(36, 32);

	/** Puts an item's picture on a label. */
	final BiConsumer<JLabel, Integer> icons;
	final Color color;
	private final GoalPicker goal;
	/** Sections that aren't the way they start out. */
	private final Set<String> flipped = new HashSet<>();
	private List<String> advice = List.of();
	/** Whether there's something new to show. Nothing's drawn while nobody can see it, or while the player is typing. */
	private boolean stale = true;
	private double part;

	/** @param color the skill's own */
	Page(BiConsumer<JLabel, Integer> icons, Color color, IntConsumer setGoal)
	{
		super(new DynamicGridLayout(0, 1, 0, 4));
		this.icons = icons;
		this.color = color;
		// Wait until the click or key press that ended the typing has been dealt with.
		goal = new GoalPicker(setGoal, () -> SwingUtilities.invokeLater(this::catchUp));
		addHierarchyListener(e -> SwingUtilities.invokeLater(this::catchUp));
	}

	/** Adds everything that's on the page. */
	abstract void fill();

	/** Plugins to install or turn on, in words. Shows on the next {@link #refresh}. */
	void setAdvice(List<String> lines)
	{
		advice = lines;
	}

	boolean hasAdvice()
	{
		return !advice.isEmpty();
	}

	void refresh()
	{
		stale = true;
		catchUp();
	}

	private void catchUp()
	{
		if (stale && isShowing() && !goal.isTyping())
		{
			draw();
		}
	}

	/** Draws the page if there's something new, for when it's about to be shown. */
	void drawIfNew()
	{
		if (stale)
		{
			draw();
		}
	}

	final void draw()
	{
		stale = false;
		Ui.use(color);
		setBackground(Ui.BACK);
		removeAll();
		for (String line : advice)
		{
			JPanel card = card();
			card.add(wrap("Plugin needed", Ui.RED, Ui.bold(), Ui.TEXT_WIDTH));
			card.add(text(line));
			add(card);
		}
		fill();
		revalidate();
		repaint();
	}

	/** How far to the goal the player is, from 0 to 1. */
	double getPart()
	{
		return part;
	}

	/** The level, how far it is to the goal, and the goal itself to change. */
	void header(int level, int goalLevel, double progress)
	{
		part = progress;
		goal.set(goalLevel, level);
		JLabel now = label(Integer.toString(level), Ui.TEXT);
		now.setFont(Ui.bold());
		now.setToolTipText("Your level, and the one you're going for");
		JPanel row = line(now, bar(progress, 1, 8, Ui.accent()), goal);
		row.setBorder(new EmptyBorder(2, 2, 2, 2));
		add(row);
	}

	/**
	 * A heading that opens and closes what's under it.
	 *
	 * @param startsOpen whether it's open until the player clicks it
	 * @return what to add things to, or null if it's closed
	 */
	JPanel section(String name, String about, boolean startsOpen)
	{
		boolean open = startsOpen != flipped.contains(name);
		JPanel row = line(label((open ? "- " : "+ ") + name, Ui.TEXT), null, label(about, Ui.DIM));
		row.setOpaque(true);
		row.setBackground(Ui.CARD);
		row.setBorder(new EmptyBorder(5, 7, 5, 7));
		Ui.clickable(row, () ->
		{
			if (!flipped.remove(name))
			{
				flipped.add(name);
			}
			draw();
		});
		add(row);
		if (!open)
		{
			return null;
		}
		JPanel card = card();
		add(card);
		return card;
	}

	/** Puts an item's picture in front of a row. */
	JPanel withIcon(JPanel row, int item)
	{
		JLabel icon = new JLabel();
		icon.setPreferredSize(ICON);
		icons.accept(icon, item);
		row.add(icon, BorderLayout.WEST);
		return row;
	}
}
