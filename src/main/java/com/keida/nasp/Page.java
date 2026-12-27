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
import java.awt.GridLayout;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.util.ImageUtil;

/** One skill's page in the side panel. Only for the Swing thread. */
abstract class Page extends JPanel
{
	private static final Dimension ICON = new Dimension(36, 32);

	/** Puts an item's picture on a label. */
	final BiConsumer<JLabel, Integer> icons;
	final Color color;
	private final String picture;
	private final GoalPicker goal;
	/** Folds that aren't the way they start out. */
	private final Set<String> flipped = new HashSet<>();
	private List<String> advice = List.of();
	private Look look = Look.BOARD;
	private int tab;
	/** Whether there's something new to show. Nothing's drawn while nobody can see it, or while the player is typing. */
	private boolean stale = true;
	private double part;

	/**
	 * @param color the skill's own
	 * @param picture the file with the picture for the top of the page
	 */
	Page(BiConsumer<JLabel, Integer> icons, Color color, String picture, IntConsumer setGoal)
	{
		super(new DynamicGridLayout(0, 1, 0, 4));
		this.icons = icons;
		this.color = color;
		this.picture = picture;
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

	void setLook(Look newLook)
	{
		look = newLook;
		refresh();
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
		Ui.use(look, color);
		setBackground(look.back);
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
		if (look == Look.ALMANAC)
		{
			JLabel top = new JLabel(new ImageIcon(ImageUtil.loadImageResource(Page.class, picture)));
			top.setBorder(BorderFactory.createMatteBorder(0, 0, 3, 0, look.line));
			add(top);
		}
		goal.set(goalLevel, level);
		JLabel now = label(Integer.toString(level), look.title);
		now.setFont(Ui.bold());
		now.setToolTipText("Your level, and the one you're going for");
		JPanel row = line(now, bar(progress, 1, 8, Ui.accent()), goal);
		row.setBorder(new EmptyBorder(2, 2, 2, 2));
		add(row);
	}

	/** Tabs to choose what's on the page, in the look that has them. */
	void tabs(String... names)
	{
		if (look != Look.TIDY)
		{
			return;
		}
		JPanel tabs = new JPanel(new GridLayout(1, 0, 2, 0));
		tabs.setOpaque(false);
		for (int i = 0; i < names.length; i++)
		{
			int number = i;
			JLabel button = Ui.pressable(names[i], look.card, () ->
			{
				tab = number;
				draw();
			});
			button.setForeground(i == tab ? look.now : look.dim);
			button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, i == tab ? Ui.accent() : look.card),
				button.getBorder()));
			tabs.add(button);
		}
		add(tabs);
	}

	/** Whether what's on this tab shows. Without tabs, everything does. */
	boolean isOn(int number)
	{
		return look != Look.TIDY || tab == number;
	}

	/**
	 * A heading that opens and closes what's under it.
	 *
	 * @param open whether it starts out open. With tabs there's room, so then it always does
	 * @return what to add things to, or null if it's closed
	 */
	JPanel section(String name, String about, boolean open)
	{
		JPanel inside = fold(this, name, look.title, about, look.dim, (open && look != Look.MINIMAL) || (look == Look.TIDY && tab > 0));
		if (inside == null)
		{
			return null;
		}
		JPanel card = card();
		add(card);
		return card;
	}

	/** Like {@link #section}, but inside something else. The key is what it's remembered by. */
	JPanel fold(JPanel in, String name, Color nameColor, String about, Color aboutColor, boolean startsOpen)
	{
		boolean open = startsOpen != flipped.contains(name);
		JLabel title = label((open ? "- " : "+ ") + name, nameColor);
		JPanel row = line(title, null, label(about, aboutColor));
		row.setOpaque(true);
		row.setBackground(look == Look.MINIMAL || in != this ? in.getBackground() : look.card);
		row.setBorder(new EmptyBorder(5, in == this ? 7 : 0, 5, in == this ? 7 : 0));
		Ui.clickable(row, () ->
		{
			if (!flipped.remove(name))
			{
				flipped.add(name);
			}
			draw();
		});
		in.add(row);
		return open ? in : null;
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
