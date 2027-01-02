package com.keida.naspsailing;

import static com.keida.naspsailing.Ui.BACK;
import static com.keida.naspsailing.Ui.DIM;
import static com.keida.naspsailing.Ui.GOLD;
import static com.keida.naspsailing.Ui.GREEN;
import static com.keida.naspsailing.Ui.LINE;
import static com.keida.naspsailing.Ui.RED;
import static com.keida.naspsailing.Ui.TEXT;
import static com.keida.naspsailing.Ui.TEXT_WIDTH;
import static com.keida.naspsailing.Ui.label;
import static com.keida.naspsailing.Ui.note;
import static com.keida.naspsailing.Ui.row;
import static com.keida.naspsailing.Ui.small;
import static com.keida.naspsailing.Ui.stack;
import static com.keida.naspsailing.Ui.text;
import static com.keida.naspsailing.Ui.title;
import static com.keida.naspsailing.Ui.wrap;

import com.keida.naspsailing.core.Supply;
import com.keida.naspsailing.sailing.Method;
import com.keida.naspsailing.sailing.Refit;
import com.keida.naspsailing.sailing.SeaQuest;
import com.keida.naspsailing.sailing.Voyage;
import java.awt.Color;
import java.awt.GridLayout;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** The Sailing page: what to do now, where to go for it, what to put on the boat, and the road to the goal. */
class SailingPanel extends Page
{
	private static final Color SKILL = new Color(90, 170, 215);
	private static final Color ON_BACK = new Color(28, 58, 76);

	private final BiConsumer<String, Boolean> flip;
	private final Runnable start;
	private final Runnable stop;
	private final Consumer<String> errand;
	private SailingView view;

	/**
	 * @param icons puts an item's picture on a label
	 * @param flip called with a setting's name when the player flips its switch
	 * @param errand called with what to get or who to hire, or with nothing to go on with training
	 */
	SailingPanel(BiConsumer<JLabel, Integer> icons, BiConsumer<String, Boolean> flip, Runnable start, Runnable stop, Consumer<String> errand, IntConsumer setGoal)
	{
		super(icons, SKILL, setGoal);
		this.flip = flip;
		this.start = start;
		this.stop = stop;
		this.errand = errand;
	}

	/** Must be called on the Swing thread. @param view null if not logged in */
	final void show(SailingView view)
	{
		this.view = view;
		refresh();
	}

	@Override
	void fill()
	{
		if (view == null)
		{
			JPanel card = Ui.hero();
			card.add(note("Log in and I'll work out the fastest way to your next Sailing level."));
			add(card);
			return;
		}
		header(view.level, view.goal, view.progress);
		JPanel card = Ui.hero();
		now(card);
		add(card);
		switches();
		if (view.health != null)
		{
			JPanel mend = section("Your boat is damaged", view.health, true);
			if (mend != null)
			{
				mend.add(text("Use repair kits while you're aboard. Shipwright Seb at the Shipyard can also fix it, for 50 coins a point."));
			}
		}
		if (view.guiding && !view.clicks)
		{
			clicks();
		}
		quests();
		boat();
		parts();
		crew();
		boats();
		road();
	}

	private void now(JPanel card)
	{
		if (view.level >= view.goal)
		{
			card.add(title("Goal reached"));
			card.add(text("Set a higher one at the top when you need it."));
			return;
		}
		if (view.method == null)
		{
			card.add(title("Nothing to do"));
			card.add(text("Everything that's open to you is switched off. Turn something on below."));
			return;
		}
		card.add(title(view.method.getLabel()));
		if (view.suggested > 0)
		{
			card.add(row("Suggested", null, Format.xp(view.suggested) + " xp/h", TEXT));
		}
		card.add(row("You", null, view.actual == 0 ? "not measured yet" : Format.xp(view.actual) + " xp/h",
			view.actual == 0 ? DIM : view.actual >= view.suggested * 0.9 ? GREEN : GOLD));
		card.add(row("To level " + view.goal, null, Format.number(view.xpLeft) + " xp", TEXT));
		if (view.finishing)
		{
			card.add(note("Finishing the tasks you've taken first."));
		}
		if (view.method == Method.COURIERS)
		{
			card.add(row("New tasks on the boards", null, "after " + view.untilNew + " more", DIM));
		}
		if (!view.guiding)
		{
			card.add(Ui.mainButton("Show me the way", start));
			return;
		}
		if (view.racing)
		{
			card.add(note("Good luck! Follow the green line."));
		}
		else if (view.stop != null)
		{
			card.add(wrap(view.stop.title, GREEN, Ui.bold(), TEXT_WIDTH));
			if (!view.arrived)
			{
				view.travel.forEach(t -> card.add(note("> " + t)));
			}
			view.stop.shopping.forEach((name, n) -> card.add(row(name, null, Format.number(n), TEXT)));
			view.stop.todo.forEach(t -> card.add(text(t)));
			if (!view.pathFound)
			{
				card.add(note("Shortest Path didn't find a way there, so follow the arrow or your map."));
			}
		}
		else if (view.boatless)
		{
			card.add(text("You don't have a boat yet. You get your first one in the Pandemonium quest."));
		}
		else if (!view.todo.isEmpty())
		{
			view.todo.forEach(t -> card.add(text(t)));
		}
		else if (view.method.isTrial())
		{
			card.add(text("Talk to " + SailingGuide.master(view.method) + " to start a run."));
		}
		else
		{
			card.add(note("Finding the quickest way..."));
		}
		card.add(Ui.button("Stop", stop));
	}

	/** They're off until the player wants them, and hard to find among the settings. */
	private void clicks()
	{
		JPanel card = section("Easier clicks", "off", true);
		if (card == null)
		{
			return;
		}
		card.add(text("A left click can do what's up next: take the helm, set the sails, open the cargo hold, get on and off, and use your teleports. Hold shift for the usual click."));
		card.add(Ui.button("Turn on", () ->
		{
			flip.accept("leftClickTeleports", true);
			flip.accept("sailClicks", true);
		}));
	}

	private void quests()
	{
		JPanel card = view.quests.isEmpty() ? null : section("Worth unlocking", Format.xp(view.quests.stream().mapToInt(SeaQuest::getXp).sum()) + " xp", true);
		if (card == null)
		{
			return;
		}
		view.quests.forEach(q -> card.add(row(q.getQuest().getName(), null, Format.number(q.getXp()) + " xp", TEXT)));
		card.add(note("Quests you have the Sailing level for. They're quicker than training, but look up what else they take."));
	}

	private void switches()
	{
		JPanel card = section("Train with", view.on.stream().filter(m -> !view.locked.contains(m)).count() + " on", true);
		if (card == null)
		{
			return;
		}
		Method trial = view.level >= Method.GWENITH.getLevel() ? Method.GWENITH : view.level >= Method.JUBBLY.getLevel() ? Method.JUBBLY : Method.TEMPOR;
		Map<String, Method> settings = new LinkedHashMap<>();
		settings.put("sailCharting", Method.CHARTING);
		settings.put("sailCouriers", Method.COURIERS);
		settings.put("sailTrials", trial);
		settings.put("sailSalvaging", Method.SALVAGING);
		settings.put("sailTrawling", Method.TRAWLING);
		settings.put("sailBounties", Method.BOUNTIES);
		JPanel tiles = new JPanel(new GridLayout(0, 3, 3, 5));
		tiles.setOpaque(false);
		settings.forEach((setting, method) ->
		{
			boolean locked = view.locked.contains(method);
			boolean on = view.on.contains(method);
			String name = method == trial ? "Barracuda Trials" : method.getLabel();
			String about = view.notes.getOrDefault(method, "");
			Runnable change = locked ? null : () -> flip.accept(setting, !on);
			JPanel tile = stack(2);
			tile.add(new ItemTile(icons, Pictures.of(method), 38, on && !locked ? ON_BACK : BACK,
				method == view.method ? GOLD : on && !locked ? SKILL : LINE, locked || !on, 0));
			JLabel word = label(locked ? "Lvl " + method.getLevel() : method == trial ? "Trials" : method == Method.CHARTING ? "Charts"
				: method == Method.COURIERS ? "Tasks" : method == Method.SALVAGING ? "Wrecks" : method == Method.TRAWLING ? "Trawling" : "Bounties", on && !locked ? TEXT : DIM);
			word.setHorizontalAlignment(JLabel.CENTER);
			tile.add(word);
			tile.setToolTipText(name + (about.isEmpty() ? "" : ": " + about));
			if (change != null)
			{
				Ui.clickable(tile, change);
			}
			tiles.add(tile);
		});
		card.add(tiles);
		card.add(note("Click one to turn it on or off."));
	}

	private void boat()
	{
		Refit refit = view.refit;
		JPanel card = refit == null ? null : section("Next for your boat", view.cost > 0 ? Format.gp(view.cost) : "", true);
		if (card == null)
		{
			return;
		}
		card.add(label(refit.getName(), GOLD));
		card.add(text(refit.getWhy() + "." + (view.saves > 0 ? " Saves " + Format.hours(view.saves) + " on the way to " + view.goal + "." : "")));
		card.add(row("Needs", null, refit.getSailing() + " Sailing" + (refit.getConstruction() > 1 ? ", " + refit.getConstruction() + " Construction" : ""),
			view.level < refit.getSailing() ? DIM : refit.isTooHard(view.construction) ? RED : GREEN));
		card.add(note(view.planless ? "First find its plans, in a locked box on " + refit.getPlans() + "."
			: "A shipwright at the port where your " + (view.boat == null ? "boat" : view.boat.getKind()) + " is docked takes you to where you build it" + (view.construction >= refit.getConstruction() || refit.isTooHard(view.construction) ? "."
			: ". Your Construction level is too low, so you pay a fee on top.")));
		for (Map.Entry<Supply, Integer> material : view.have.entrySet())
		{
			int all = material.getKey().getQuantity();
			card.add(withIcon(row(material.getKey().getName(), null, Format.number(material.getValue()) + " / " + Format.number(all),
				material.getValue() >= all ? GREEN : DIM), material.getKey().getItemId()));
		}
		if (view.blocker != null && !view.planless)
		{
			card.add(note("You still need: " + view.blocker + "."));
		}
		else if (view.level >= refit.getSailing() && !refit.isTooHard(view.construction))
		{
			errand(card, refit.getName(), view.planless ? "Find the plans" : "Get this now");
		}
	}

	/** Starts an errand, or stops the one the player is on. */
	private void errand(JPanel card, String name, String start)
	{
		boolean now = view.errand.equals(name);
		card.add(now ? Ui.button("Leave it for now", () -> errand.accept("")) : Ui.mainButton(start, () -> errand.accept(name)));
	}

	/** Everything that can go on the boat now and what opens next, for who'd rather do their shopping once. */
	private void parts()
	{
		int now = view.ready.size();
		int later = view.later.size();
		if (now + later == 0 || (now + later == 1 && view.refit != null && (now == 1 ? view.ready : view.later).get(0).getName().equals(view.refit.getName())))
		{
			return;
		}
		long cost = sum(view.prices);
		long more = sum(view.laterPrices);
		JPanel card = section("Boat parts", cost + more > 0 ? Format.gp(cost + more) : "", true);
		if (card == null)
		{
			return;
		}
		if (now > 0)
		{
			card.add(label("You can build these now", GOLD));
			prices(card, view.ready, view.prices, false);
		}
		if (later > 0)
		{
			card.add(label("Next, up to level " + view.goal, GOLD));
			prices(card, view.later, view.laterPrices, true);
		}
		card.add(note("For your " + view.readyBoat.getKind() + "." + (later > 0 ? " Parts for later wait in your bank, and I'll tell you when you can build them." : "")));
		// Once it's all bought there's still the building to do.
		boolean ahead = more > 0 || view.errand.equals(Errands.AHEAD);
		if (ahead)
		{
			errand(card, Errands.AHEAD, now == 0 ? "Buy them all ahead" : "Get all " + (now + later));
		}
		if (now > 0)
		{
			if (ahead && !view.errand.equals(Errands.ALL))
			{
				card.add(Ui.button("Only " + (now == 1 ? "the one" : "the " + now) + " for now", () -> errand.accept(Errands.ALL)));
			}
			else
			{
				errand(card, Errands.ALL, now == 1 ? "Get it now" : "Get all " + now);
			}
		}
	}

	private static long sum(List<Long> prices)
	{
		return prices.stream().mapToLong(Long::longValue).sum();
	}

	private static void prices(JPanel card, List<Refit> parts, List<Long> prices, boolean levels)
	{
		for (int i = 0; i < parts.size(); i++)
		{
			Refit part = parts.get(i);
			card.add(row(part.getName(), levels ? "At level " + part.getSailing() : part.getWhy(), prices.get(i) > 0 ? Format.gp(prices.get(i)) : "Have it", prices.get(i) > 0 ? TEXT : GREEN));
		}
	}

	private void crew()
	{
		JPanel card = view.crew == null ? null : section("Crew you can hire", view.crew.getName(), view.errand.equals(view.crew.getName()));
		if (card == null)
		{
			return;
		}
		card.add(text(view.crew.getName() + ", at " + view.crew.getPlace() + ". It's free. Crewmates load crates, hook salvage and work your nets."));
		errand(card, view.crew.getName(), "Take me there");
	}

	private void boats()
	{
		JPanel card = view.boats.isEmpty() ? null : section("Your boats", Integer.toString(view.boats.size()), false);
		if (card != null)
		{
			view.boats.forEach((boat, place) -> card.add(row(boat, null, place, TEXT)));
		}
	}

	private void road()
	{
		boolean done = view.level >= view.goal;
		JPanel card = view.road.getLegs().isEmpty() ? null
			: section("Road to " + view.goal, done ? "reached" : view.road.isReached() ? Format.hours(view.road.getHours()) : "", false);
		if (card == null)
		{
			return;
		}
		for (Voyage.Leg leg : view.road.getLegs())
		{
			card.add(row(leg.getFrom() + " to " + leg.getTo(), leg.getMethod().getLabel(), Format.hours(leg.getHours()), TEXT));
		}
		if (!view.road.isReached())
		{
			card.add(wrap("That's as far as it goes with what's switched on.", RED, small(), TEXT_WIDTH));
		}
	}
}
