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
import com.keida.nasp.making.Craft;
import com.keida.nasp.making.MakePlan;
import com.keida.nasp.making.Recipe;
import java.awt.GridLayout;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** The page of a skill that comes down to buying things and using them up. They all share this one. */
class MakePanel extends Page
{
	private static final int COLUMNS = 5;

	private final Runnable start;
	private final Runnable stop;
	private final Consumer<String> pick;
	private MakeView view;

	/** @param pick called with the name of what the player would rather make, or null to leave it to the plan */
	MakePanel(BiConsumer<JLabel, Integer> icons, Craft craft, Runnable start, Runnable stop, Consumer<String> pick, IntConsumer setGoal)
	{
		super(icons, craft.getColor(), setGoal);
		this.start = start;
		this.stop = stop;
		this.pick = pick;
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
			return;
		}
		now(card, leg);
		supplies(leg);
		choices(leg);
		road();
	}

	private void now(JPanel card, MakePlan.Leg leg)
	{
		card.add(withIcon(Ui.line(null, title(leg.recipe.getName()), null), leg.recipe.getMade()));
		card.add(row("To level " + leg.to, null, Format.number(leg.count) + " to go", TEXT));
		card.add(row("Suggested", null, Format.xp(leg.recipe.getRate()) + " xp/h", TEXT));
		if (view.actual > 0)
		{
			card.add(row("You", null, Format.xp(view.actual) + " xp/h", view.actual >= leg.recipe.getRate() * 0.8 ? GREEN : GOLD));
		}
		if (view.step == null)
		{
			card.add(note(view.ready > 0 ? "You have enough for " + Format.number(view.ready) + " of them." : "You don't have anything for it yet."));
			card.add(Ui.mainButton("Start", start));
			return;
		}
		card.add(Ui.wrap(view.getHead(), GREEN, Ui.bold(), Ui.TEXT_WIDTH));
		if (!view.here)
		{
			view.travel.forEach(t -> card.add(note("> " + t.getText())));
		}
		card.add(text(view.todo));
		if (!leg.recipe.isStacking())
		{
			card.add(note(Format.number((leg.count + leg.recipe.getLoad() - 1) / leg.recipe.getLoad()) + " inventories to go."));
		}
		card.add(Ui.button("Stop", stop));
	}

	private void supplies(MakePlan.Leg leg)
	{
		long cost = view.have.entrySet().stream().mapToLong(e -> Math.max(0, e.getKey().getQuantity() - e.getValue()) * view.prices.getOrDefault(e.getKey().getItemId(), 0L)).sum();
		JPanel card = section("Supplies to " + leg.to, cost <= 0 ? "all here" : view.ironman ? "" : "buy " + Format.gp(cost), true);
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

	private void choices(MakePlan.Leg leg)
	{
		JPanel card = section("Make something else", "", true);
		if (card == null)
		{
			return;
		}
		JPanel tiles = new JPanel(new GridLayout(0, COLUMNS, 3, 3));
		tiles.setOpaque(false);
		List<Recipe> recipes = Recipe.of(view.craft).stream().sorted((a, b) -> a.getLevel() - b.getLevel()).collect(Collectors.toList());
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
