package com.keida.nasp;

import static com.keida.nasp.Ui.DIM;
import static com.keida.nasp.Ui.GOLD;
import static com.keida.nasp.Ui.GREEN;
import static com.keida.nasp.Ui.RED;
import static com.keida.nasp.Ui.button;
import static com.keida.nasp.Ui.card;
import static com.keida.nasp.Ui.heading;
import static com.keida.nasp.Ui.label;
import static com.keida.nasp.Ui.row;
import static com.keida.nasp.Ui.text;

import com.keida.nasp.core.Supply;
import com.keida.nasp.sailing.Method;
import com.keida.nasp.sailing.Refit;
import com.keida.nasp.sailing.Voyage;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;

/** The Sailing page: what to do now, where to go for it, what to put on the boat, and the road to the goal. */
class SailingPanel extends Page
{
	private static final int SWITCH_TEXT_WIDTH = 160;

	private final BiConsumer<JLabel, Integer> icons;
	private final BiConsumer<String, Boolean> flip;
	private final Runnable start;
	private final Runnable stop;
	private final GoalPicker goal;
	/** Redraws with the newest information that came in while the player was typing. */
	private Runnable waiting;
	private List<String> advice = List.of();

	/**
	 * @param icons puts an item's picture on a label
	 * @param flip called with a setting's name when the player flips its switch
	 */
	SailingPanel(BiConsumer<JLabel, Integer> icons, BiConsumer<String, Boolean> flip, Runnable start, Runnable stop, IntConsumer setGoal)
	{
		this.icons = icons;
		this.flip = flip;
		this.start = start;
		this.stop = stop;
		goal = new GoalPicker(setGoal, () ->
		{
			Runnable redraw = waiting;
			waiting = null;
			if (redraw != null)
			{
				SwingUtilities.invokeLater(redraw);
			}
		});
		show((SailingView) null);
	}

	void setAdvice(List<String> lines)
	{
		advice = lines;
	}

	/** Must be called on the Swing thread. @param view null if not logged in */
	final void show(SailingView view)
	{
		if (goal.isTyping())
		{
			waiting = () -> show(view);
			return;
		}
		waiting = null;
		removeAll();
		for (String line : advice)
		{
			JPanel card = card();
			card.add(text("Plugin needed", RED, FontManager.getRunescapeBoldFont()));
			card.add(text(line, Color.WHITE, FontManager.getRunescapeSmallFont()));
			add(card);
		}
		if (view == null)
		{
			JPanel card = card();
			card.add(text("Log in and I'll work out the fastest way to your next Sailing level.", DIM, FontManager.getRunescapeSmallFont()));
			add(card);
		}
		else
		{
			add(Ui.progress("Sailing " + view.level + " / " + view.goal, view.progress));
			now(view);
			switches(view);
			boat(view);
			road(view);
		}
		revalidate();
		repaint();
	}

	private void now(SailingView view)
	{
		JPanel card = card();
		add(card);
		if (view.level >= view.goal)
		{
			card.add(text("Goal reached", GOLD, FontManager.getRunescapeBoldFont()));
			card.add(text("Set a higher one below when you need it.", Color.WHITE, FontManager.getRunescapeSmallFont()));
			return;
		}
		if (view.method == null)
		{
			card.add(text("Nothing to do", GOLD, FontManager.getRunescapeBoldFont()));
			card.add(text("Everything that's open to you is switched off. Turn something on below.", Color.WHITE, FontManager.getRunescapeSmallFont()));
			return;
		}
		card.add(text(view.method.getLabel(), GOLD, FontManager.getRunescapeBoldFont()));
		card.add(row("Suggested", null, Format.xp(view.suggested) + " xp/h", Color.WHITE));
		card.add(row("You", null, view.actual == 0 ? "not measured yet" : Format.xp(view.actual) + " xp/h",
			view.actual == 0 ? DIM : view.actual >= view.suggested * 0.9 ? GREEN : GOLD));
		card.add(row("To level " + view.goal, null, Format.number(view.xpLeft) + " xp", Color.WHITE));
		if (view.finishing)
		{
			card.add(text("Finishing the tasks you've taken first.", DIM, FontManager.getRunescapeSmallFont()));
		}
		if (!view.guiding)
		{
			card.add(button("Show me the way", start));
			return;
		}
		if (view.racing)
		{
			card.add(text("Good luck! For the racing line, use the Barracuda Trials Pathfinder plugin.", DIM, FontManager.getRunescapeSmallFont()));
		}
		else if (view.stop != null)
		{
			card.add(text(view.stop.title, GREEN, FontManager.getRunescapeBoldFont()));
			if (!view.arrived)
			{
				view.travel.forEach(t -> card.add(text("> " + t, DIM, FontManager.getRunescapeSmallFont())));
			}
			view.stop.todo.forEach(t -> card.add(text(t, Color.WHITE, FontManager.getRunescapeSmallFont())));
			if (!view.pathFound)
			{
				card.add(text("Shortest Path didn't find a way there, so follow the arrow or your map.", DIM, FontManager.getRunescapeSmallFont()));
			}
		}
		else if (view.boatless)
		{
			card.add(text("You don't have a boat yet. You get your first one in the Pandemonium quest.", Color.WHITE, FontManager.getRunescapeSmallFont()));
		}
		else if (view.method == Method.SALVAGING)
		{
			card.add(text("Look for " + Method.wreckName(view.level) + " shipwrecks and hook them. They're the biggest you can do.", Color.WHITE,
				FontManager.getRunescapeSmallFont()));
		}
		else if (view.method.isTrial())
		{
			card.add(text("Talk to " + SailingGuide.master(view.method) + " to start a run.", Color.WHITE, FontManager.getRunescapeSmallFont()));
		}
		else
		{
			card.add(text("Finding the quickest way...", DIM, FontManager.getRunescapeSmallFont()));
		}
		card.add(button("Stop", stop));
	}

	private void switches(SailingView view)
	{
		add(heading("Train with", ""));
		JPanel card = card();
		flip(card, view, "sailCharting", Method.CHARTING, Method.CHARTING.getLabel());
		flip(card, view, "sailCouriers", Method.COURIERS, Method.COURIERS.getLabel());
		Method trial = view.level >= Method.GWENITH.getLevel() ? Method.GWENITH : view.level >= Method.JUBBLY.getLevel() ? Method.JUBBLY : Method.TEMPOR;
		flip(card, view, "sailTrials", trial, "Barracuda Trials");
		flip(card, view, "sailSalvaging", Method.SALVAGING, Method.SALVAGING.getLabel());
		add(card);
	}

	private void flip(JPanel card, SailingView view, String setting, Method method, String name)
	{
		boolean locked = view.locked.contains(method);
		boolean on = view.on.contains(method);
		JPanel text = new JPanel(new DynamicGridLayout(0, 1, 0, 0));
		text.setOpaque(false);
		text.add(label(name, locked ? DIM : Color.WHITE));
		text.add(text(view.notes.getOrDefault(method, ""), DIM, FontManager.getRunescapeSmallFont(), SWITCH_TEXT_WIDTH));
		card.add(new SwitchRow(text, on, locked ? null : () -> flip.accept(setting, !on)));
	}

	private void boat(SailingView view)
	{
		if (view.health != null)
		{
			add(heading("Your boat is damaged", view.health));
			JPanel mend = card();
			mend.add(text("Use repair kits while you're aboard. Shipwright Seb at the Shipyard can also fix it, for 50 coins a point.", Color.WHITE, FontManager.getRunescapeSmallFont()));
			add(mend);
		}
		Refit refit = view.refit;
		if (refit == null)
		{
			return;
		}
		add(heading("Next for your boat", view.cost > 0 ? Format.gp(view.cost) : ""));
		JPanel card = card();
		card.add(label(refit.getName(), GOLD));
		card.add(text(refit.getWhy() + ".", Color.WHITE, FontManager.getRunescapeSmallFont()));
		card.add(row("Needs", null, refit.getSailing() + " Sailing" + (refit.getConstruction() > 1 ? ", " + refit.getConstruction() + " Construction" : ""),
			view.level >= refit.getSailing() ? GREEN : DIM));
		card.add(text("Pick Customise-boat on any shipwright to build it.", DIM, FontManager.getRunescapeSmallFont()));
		for (Map.Entry<Supply, Integer> material : view.have.entrySet())
		{
			int all = material.getKey().getQuantity();
			JPanel row = row(material.getKey().getName(), null, Format.number(material.getValue()) + " / " + Format.number(all), material.getValue() >= all ? GREEN : DIM);
			JLabel icon = new JLabel();
			icon.setPreferredSize(new Dimension(36, 32));
			icons.accept(icon, material.getKey().getItemId());
			row.add(icon, BorderLayout.WEST);
			card.add(row);
		}
		add(card);
	}

	private void road(SailingView view)
	{
		goal.set(view.goal, view.level);
		JPanel title = new JPanel(new BorderLayout());
		title.setOpaque(false);
		title.setBorder(new EmptyBorder(8, 0, 0, 2));
		title.add(goal, BorderLayout.WEST);
		title.add(label(view.level >= view.goal ? "reached" : view.road.isReached() ? Format.hours(view.road.getHours()) : "", DIM), BorderLayout.EAST);
		add(title);
		if (view.road.getLegs().isEmpty())
		{
			return;
		}
		JPanel card = card();
		for (Voyage.Leg leg : view.road.getLegs())
		{
			card.add(row(leg.getFrom() + " to " + leg.getTo(), leg.getMethod().getLabel(), Format.hours(leg.getHours()), Color.WHITE));
		}
		if (!view.road.isReached())
		{
			card.add(text("That's as far as it goes with what's switched on.", RED, FontManager.getRunescapeSmallFont()));
		}
		add(card);
	}
}
