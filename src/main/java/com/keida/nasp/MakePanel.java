package com.keida.nasp;

import static com.keida.nasp.Ui.BACK;
import static com.keida.nasp.Ui.DIM;
import static com.keida.nasp.Ui.GOLD;
import static com.keida.nasp.Ui.GREEN;
import static com.keida.nasp.Ui.LINE;
import static com.keida.nasp.Ui.TEXT;
import static com.keida.nasp.Ui.label;
import static com.keida.nasp.Ui.note;
import static com.keida.nasp.Ui.row;
import static com.keida.nasp.Ui.stack;
import static com.keida.nasp.Ui.text;
import static com.keida.nasp.Ui.title;

import com.keida.nasp.core.Supply;
import com.keida.nasp.making.Boost;
import com.keida.nasp.making.Craft;
import com.keida.nasp.making.MakePlan;
import com.keida.nasp.making.Recipe;
import com.keida.nasp.making.Room;
import com.keida.nasp.making.Upgrade;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.api.gameval.ItemID;

/** The page of a skill that comes down to buying things and using them up. They all share this one. */
class MakePanel extends Page
{
	/** In place of one thing for the house: all of them. */
	static final String ALL = "ALL";
	static final String SERVANT = "SERVANT";
	static final String DEMON = "DEMON";
	static final String CHEAP = "CHEAP";
	/** Every teleport in the nexus that farm runs use. */
	static final String FARMING = "FARMING";
	private static final int COLUMNS = 5;
	private static final int SWITCH_TEXT_WIDTH = 125;

	private final Runnable start;
	private final Runnable stop;
	private final Consumer<String> pick;
	private final BiConsumer<String, Boolean> wish;
	private MakeView view;

	/**
	 * @param pick called with the name of what the player would rather make, or null to leave it to the plan
	 * @param wish called with something for the house, and whether the player wants it
	 */
	MakePanel(BiConsumer<JLabel, Integer> icons, Craft craft, Runnable start, Runnable stop, Consumer<String> pick, IntConsumer setGoal, BiConsumer<String, Boolean> wish)
	{
		super(icons, craft.getColor(), setGoal);
		this.start = start;
		this.stop = stop;
		this.pick = pick;
		this.wish = wish;
	}

	/** Must be called on the Swing thread. @param view null if not logged in */
	final void show(MakeView view)
	{
		this.view = view;
		refresh();
	}

	@Override
	void fill()
	{
		JPanel card = Ui.hero();
		if (view == null)
		{
			card.add(note("Log in and I'll work out what to make."));
			add(card);
			return;
		}
		header(view.level, view.goal, view.progress);
		card.add(note("Early version, still being tested."));
		add(card);
		MakePlan.Leg leg = view.now();
		if (leg == null)
		{
			boolean done = view.level >= view.goal;
			card.add(title(done ? "Goal reached" : "Nothing to make yet"));
			card.add(text(done ? "Set a higher goal at the top when you need it." : view.closed.values().stream().findFirst().orElse("Train a few levels first.")));
			unlocks();
			house();
			nexus();
			everything();
			return;
		}
		now(card, leg);
		next();
		unlocks();
		house();
		nexus();
		supplies(leg);
		everything();
		choices(leg);
		if (view.craft != Craft.CONSTRUCTION)
		{
			road();
		}
	}

	private void now(JPanel card, MakePlan.Leg leg)
	{
		card.add(withIcon(Ui.line(null, title(leg.recipe.getName()), null), leg.recipe.getMade()));
		boolean keeping = leg.recipe.isForHouse();
		if (keeping)
		{
			card.add(note(leg.recipe.isHiring() ? "He works in your house." : "For your house. You have the level for it."));
		}
		else
		{
			card.add(row("To level " + leg.to, null, Format.number(leg.count) + " to go", TEXT));
			card.add(row("Suggested", null, Format.xp(leg.recipe.getRate()) + " xp/h", TEXT));
		}
		if (view.actual > 0 && !keeping)
		{
			card.add(row("You", null, Format.xp(view.actual) + " xp/h", view.actual >= leg.recipe.getRate() * 0.8 ? GREEN : GOLD));
		}
		if (view.step == null)
		{
			card.add(note(keeping ? view.ready > 0 ? "You have everything for it." : "Some of it is still missing." : view.ready > 0 ? "You have enough for " + Format.number(view.ready) + " of them." : "You don't have anything for it yet."));
			card.add(Ui.mainButton("Start", start));
			return;
		}
		card.add(Ui.wrap(view.getHead(), GREEN, Ui.bold(), Ui.TEXT_WIDTH));
		if (!view.here)
		{
			view.travel.forEach(t -> card.add(note("> " + t.getText())));
		}
		card.add(text(view.todo));
		if (!leg.recipe.isStacking() && !keeping)
		{
			long loads = (leg.count + leg.recipe.getLoad() - 1) / leg.recipe.getLoad();
			card.add(note(Format.number(loads) + (loads == 1 ? " inventory" : " inventories") + " to go."));
		}
		card.add(Ui.button("Stop", stop));
	}

	/** Training and what to build for the house, in the order it comes up. */
	private void next()
	{
		JPanel card = view.craft != Craft.CONSTRUCTION ? null : section("What's next", "to " + view.goal, true);
		if (card == null)
		{
			return;
		}
		Set<Room> rooms = new HashSet<>(view.rooms);
		List<MakePlan.Leg> legs = view.plan.getLegs().stream().filter(l -> l.to > l.from).collect(Collectors.toList());
		List<Upgrade> wanted = view.wanted.stream().filter(u -> !u.isTeleport()).sorted(Comparator.comparingInt(view::levelFor)).collect(Collectors.toList());
		if (view.unserved)
		{
			String pay = Format.number(Servant.BUTLER.getPay());
			card.add(new SwitchRow(words("A butler", "Brings your planks, so you can stay home. From level " + Servant.BUTLER.getLevel() + ", " + pay + " coins to hire and after every " + Servant.TRIPS_PER_PAY
				+ " trips, two bedrooms with a bed, and a bell to call him with", view.hiring ? GREEN : DIM), view.hiring, () -> wish.accept(SERVANT, !view.hiring)));
		}
		if (view.better)
		{
			card.add(new SwitchRow(words("A demon butler", "Brings " + Servant.DEMON.getCarries() + " planks in about 7 seconds. A butler brings " + Servant.BUTLER.getCarries() + " in 12. From level " + Servant.DEMON.getLevel() + ", "
				+ Format.number(Servant.DEMON.getPay()) + " coins to hire and after every " + Servant.TRIPS_PER_PAY + " trips. That's about " + Format.gp(view.morePay) + " more by level " + view.goal, view.promoting ? GREEN : DIM), view.promoting, () -> wish.accept(DEMON, !view.promoting)));
		}
		if (view.purse > 0)
		{
			card.add(new SwitchRow(words("Servant's moneybag", "Pays your servant for you, so he doesn't stop to ask. From level 58" + (view.ironman ? "" : ", about " + Format.gp(view.purse)) + ". Once it's built you put your coins in",
				view.saving ? GREEN : DIM), view.saving, () -> wish.accept(Upgrade.PURSE, !view.saving)));
		}
		if (view.cheaper != null)
		{
			card.add(new SwitchRow(words("Cheaper route", view.cheaper, view.cheap ? GREEN : DIM), view.cheap, () -> wish.accept(CHEAP, !view.cheap)));
		}
		for (MakePlan.Leg leg : legs)
		{
			wanted.stream().filter(u -> view.levelFor(u) <= leg.from).forEach(u -> card.add(step(u, rooms)));
			wanted.removeIf(u -> view.levelFor(u) <= leg.from);
			card.add(withIcon(words(leg.from + " to " + leg.to + ": " + leg.recipe.getName().toLowerCase(Locale.ENGLISH),
				Format.number(leg.count) + " of them, " + Format.hours(leg.getHours()) + cost(Math.round(leg.count * leg.recipe.cost(view.prices)), Room.of(leg.recipe.getRoom()), rooms), DIM), leg.recipe.getMade()));
		}
		wanted.forEach(u -> card.add(step(u, rooms)));
		view.wanted.stream().filter(Upgrade::isTeleport).collect(Collectors.groupingBy(view::levelFor, TreeMap::new, Collectors.toList())).forEach((level, teleports) -> card.add(withIcon(words(
			(level > 1 && level <= view.level ? "After that: " : at(level)) + Format.count(teleports.size(), "nexus teleport"), teleports.stream().map(Upgrade::getDestination).collect(Collectors.joining(", ")) + cost(teleports.stream().mapToLong(t -> t.cost(view.prices)).sum(), null, rooms), GREEN),
			teleports.get(0).getIcon())));
		if (view.rooms.stream().anyMatch(Room::isByPortal))
		{
			card.add(note("The quest hall, superior garden, portal nexus and achievement gallery go around your portal, and what you train in goes behind another room. You can move any of them later for free, with everything in them."));
		}
		if (view.pay > 0)
		{
			card.add(note("Your servant's pay comes to about " + Format.gp(view.pay) + " by then."));
		}
		if (view.cost > view.coins && !view.ironman)
		{
			card.add(note("All of it takes about " + Format.gp(view.cost) + " more in supplies, rooms" + (view.pay > 0 ? ", pay" : "") + (view.teleports.isEmpty() ? "" : " and runes") + ". You have " + Format.gp(view.coins) + "."));
		}
		if (view.earn != null)
		{
			card.add(note(view.earn));
		}
	}

	/** "At 44: ", or "Ready: " for what the player has the level for. */
	private String at(int level)
	{
		return level <= view.level ? "Ready: " : "At " + level + ": ";
	}

	private JPanel step(Upgrade upgrade, Set<Room> rooms)
	{
		Supply unsold = view.unsold.get(upgrade);
		JPanel words = words(at(view.levelFor(upgrade)) + upgrade.getName(), "For your house" + cost(upgrade.cost(view.prices), upgrade.getRoom(), rooms) + (unsold == null ? "" : ". Still needs: " + unsold.getName()), unsold == null ? GREEN : GOLD);
		return withIcon(words, upgrade.getIcon());
	}

	/** ", 14k" or ", 20k with a new kitchen". @param rooms the ones that still have to be added, without this one after it */
	private String cost(long cost, Room room, Set<Room> rooms)
	{
		boolean adding = room != null && rooms.remove(room);
		long all = cost + (adding ? room.getCost() : 0);
		return (view.ironman || all <= 0 ? "" : ", " + Format.gp(all)) + (adding ? " with a new " + room.getLabel() : "");
	}

	private void supplies(MakePlan.Leg leg)
	{
		long cost = view.have.entrySet().stream().mapToLong(e -> Math.max(0, e.getKey().getQuantity() - e.getValue()) * view.prices.getOrDefault(e.getKey().getItemId(), 0L)).sum();
		JPanel card = section(leg.recipe.isForHouse() ? "Supplies for it" : "Supplies to " + leg.to, cost <= 0 ? "all here" : view.ironman ? "" : "buy " + Format.gp(cost), true);
		if (card == null)
		{
			return;
		}
		for (Map.Entry<Supply, Integer> supply : view.have.entrySet())
		{
			int all = supply.getKey().getQuantity();
			card.add(withIcon(row(supply.getKey().getName(), null, Format.number(supply.getValue()) + " / " + Format.number(all), supply.getValue() >= all ? GREEN : DIM),
				supply.getKey().getItemId()));
		}
		if (view.tip != null)
		{
			card.add(note(view.tip));
		}
	}

	/** What the player wants in their house. The goal follows from it. */
	private void house()
	{
		if (view.house.isEmpty())
		{
			return;
		}
		long on = view.house.stream().filter(w -> w.on).count();
		JPanel card = section("For your house", on == 0 ? "pick some" : on + " picked", true);
		if (card == null)
		{
			return;
		}
		boolean all = on == view.house.size();
		card.add(new SwitchRow(words("All teleports and pools", "Your goal level follows from what you pick", DIM), all, () -> wish.accept(ALL, !all)));
		for (MakeView.Wish thing : view.house)
		{
			card.add(new SwitchRow(withIcon(words(thing.name, thing.about, thing.good ? GREEN : DIM), thing.icon), thing.on, () -> wish.accept(thing.part, !thing.on)));
			if (thing.less != null || thing.more != null)
			{
				JPanel steps = new JPanel(new GridLayout(1, 2, 2, 0));
				steps.setOpaque(false);
				steps.add(Ui.pressable("Stop earlier", LINE, thing.less == null ? null : () -> wish.accept(thing.less, true)));
				steps.add(Ui.pressable("Go further", LINE, thing.more == null ? null : () -> wish.accept(thing.more, true)));
				card.add(steps);
			}
		}
		card.add(Ui.wrap("To build them sooner", TEXT, Ui.bold(), Ui.TEXT_WIDTH));
		for (Boost boost : Boost.values())
		{
			boolean picked = view.boosts.contains(boost);
			card.add(new SwitchRow(words(boost.getLabel(), boost.getAbout(), DIM), picked, () -> wish.accept(boost.name(), !picked)));
		}
		card.add(note("Go into your house in building mode once, and what you already have is ticked off."));
	}

	/** What money can't buy: items to go and get, and quests for more teleports. */
	private void unlocks()
	{
		int count = view.unsold.size() + view.quests.size();
		JPanel card = count == 0 ? null : section("Worth unlocking", count + " to get", false);
		if (card == null)
		{
			return;
		}
		view.unsold.entrySet().stream().sorted(Comparator.comparingInt(e -> view.levelFor(e.getKey()))).forEach(e -> card.add(withIcon(words(e.getValue().getName(),
			at(view.levelFor(e.getKey())) + e.getKey().getName() + ". " + Upgrade.howToGet(e.getValue()), DIM), e.getValue().getItemId())));
		view.quests.forEach((quest, places) -> card.add(words(quest, "Opens in your nexus: " + places, DIM)));
	}

	/** What goes in the portal nexus. */
	private void nexus()
	{
		long on = view.teleports.stream().filter(t -> t.on || t.good).count();
		JPanel card = view.teleports.isEmpty() ? null : section("Nexus teleports", on == 0 ? "pick some" : on + " picked", false);
		if (card == null)
		{
			return;
		}
		card.add(note("Each one takes 1,000 casts of runes, once. They stay when you build a better nexus. The marble one fits 4, the gilded one 8, and the crystalline one all of them."));
		card.add(new SwitchRow(words("The ones for farm runs", "Close to trees and herbs", view.farming ? GREEN : DIM), view.farming, () -> wish.accept(FARMING, !view.farming)));
		for (MakeView.Wish teleport : view.teleports)
		{
			JPanel words = words(teleport.name, teleport.about, teleport.good ? GREEN : DIM);
			card.add(teleport.good ? words : new SwitchRow(words, teleport.on, () -> wish.accept(teleport.part, !teleport.on)));
		}
		if (view.closedTeleports > 0)
		{
			card.add(note(view.closedTeleports + " more take a higher Magic level or a quest."));
		}
	}

	private static JPanel words(String name, String about, Color color)
	{
		JPanel words = stack(0);
		words.add(label(name, TEXT));
		words.add(Ui.wrap(about, color, Ui.small(), SWITCH_TEXT_WIDTH));
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setOpaque(false);
		row.add(words, BorderLayout.CENTER);
		return row;
	}

	/** One list for all of it, for who'd rather go shopping once. */
	private void everything()
	{
		if (view.all.isEmpty())
		{
			return;
		}
		Map<Supply, Long> missing = new LinkedHashMap<>();
		view.all.forEach((s, n) -> missing.put(s, (long) Math.max(0, s.getQuantity() - n)));
		long cost = missing.entrySet().stream().mapToLong(e -> e.getValue() * price(e.getKey())).sum();
		JPanel card = section("Everything to " + view.goal, cost <= 0 ? "all here" : view.ironman ? "" : "buy " + Format.gp(cost), false);
		if (card == null)
		{
			return;
		}
		card.add(note("While you're being guided, type the start of a name at the Grand Exchange and only what's missing comes up."));
		// What costs the most first, and what's there already at the end.
		missing.entrySet().stream().sorted(Comparator.comparingLong((Map.Entry<Supply, Long> e) -> e.getValue() == 0 ? 1 : -e.getValue() * price(e.getKey()))).forEach(e ->
		{
			Supply supply = e.getKey();
			long price = price(supply);
			card.add(withIcon(row(supply.getName(), e.getValue() == 0 || view.ironman ? null : price == 0 ? "can't be bought" : Format.gp(e.getValue() * price),
				Format.number(view.all.get(supply)) + " / " + Format.number(supply.getQuantity()), e.getValue() == 0 ? GREEN : DIM), supply.getItemId()));
		});
	}

	private long price(Supply supply)
	{
		return view.prices.getOrDefault(supply.getItemId(), 0L);
	}

	private void choices(MakePlan.Leg leg)
	{
		JPanel card = section("Make something else", "", true);
		if (card == null)
		{
			return;
		}
		JPanel tiles = new JPanel(new GridLayout(0, COLUMNS, 3, 3));
		tiles.setOpaque(false);
		// Of the kinds of contract, only the best one the player can do.
		List<Recipe> recipes = Recipe.of(view.craft).stream().filter(r -> !r.isContract() || r == Recipe.of(view.craft).stream().filter(c -> c.isContract() && c.getLevel() <= view.level).findFirst().orElse(null))
			.sorted((a, b) -> a.getLevel() - b.getLevel()).collect(Collectors.toList());
		for (Recipe recipe : recipes)
		{
			String closed = view.closed.get(recipe.getName());
			boolean open = recipe.getLevel() <= view.level && closed == null;
			JPanel tile = stack(0);
			tile.add(new ItemTile(icons, recipe.getMade(), 34, BACK, recipe == leg.recipe ? GOLD : LINE, !open, 0));
			JLabel word = label(open ? gpPerXp(recipe) : recipe.getLevel() > view.level ? "Lvl " + recipe.getLevel() : "Locked", open ? TEXT : DIM);
			word.setHorizontalAlignment(JLabel.CENTER);
			tile.add(word);
			tile.setToolTipText(recipe.getName() + ": " + (closed == null ? Format.xp(recipe.getRate()) + " xp/h" : closed));
			if (open)
			{
				Ui.clickable(tile, () -> pick.accept(recipe == leg.recipe ? null : recipe.getName()));
			}
			tiles.add(tile);
		}
		card.add(tiles);
		card.add(note("Under each is what an XP costs, in gp."));
	}

	private String gpPerXp(Recipe recipe)
	{
		double cost = recipe.cost(view.prices) / recipe.getXp();
		return cost < 0 ? "+" + Math.round(-cost) : Long.toString(Math.round(cost));
	}

	private void road()
	{
		long cost = view.plan.getCost();
		JPanel card = section("Road to " + view.goal, Format.hours(view.plan.getHours()) + (cost > 0 ? ", " + Format.gp(cost) : cost < 0 ? ", +" + Format.gp(-cost) : ""), true);
		if (card == null)
		{
			return;
		}
		view.plan.getLegs().forEach(l -> card.add(row(l.from + " to " + l.to, l.recipe.getName(), Format.hours(l.getHours()), TEXT)));
	}
}
