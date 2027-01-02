package com.keida.naspconstruction.making;

import com.keida.naspconstruction.core.SpendStyle;
import com.keida.naspconstruction.core.Supply;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.runelite.api.Experience;
import net.runelite.api.gameval.ItemID;

/** What to make from here to the goal, and what that takes. */
public final class MakePlan
{
	/** One thing to make for a while. */
	public static final class Leg
	{
		public final Recipe recipe;
		public final int from;
		public int to;
		public long count;

		private Leg(Recipe recipe, int from)
		{
			this.recipe = recipe;
			this.from = from;
		}

		public double getHours()
		{
			return recipe.hoursFor(count);
		}
	}

	public static final int SLOTS = 28;

	private final List<Leg> legs = new ArrayList<>();
	private final Map<Integer, Long> prices;

	/** @param recipes what the player can make once they have the level @param favourite the name of what they'd rather make as soon as they can, or null */
	public MakePlan(List<Recipe> recipes, int xp, int goal, SpendStyle style, Map<Integer, Long> prices, String favourite)
	{
		this.prices = prices;
		double now = xp;
		for (int level = Experience.getLevelForXp(xp); level < goal; level++)
		{
			Recipe best = best(recipes, level, style, prices, favourite);
			if (best == null)
			{
				break;
			}
			Leg leg = legs.isEmpty() ? null : legs.get(legs.size() - 1);
			if (leg == null || leg.recipe != best)
			{
				leg = new Leg(best, level);
				legs.add(leg);
			}
			long count = (long) Math.ceil(Math.max(0, Experience.getXpForLevel(level + 1) - now) / best.getXp());
			leg.count += count;
			leg.to = level + 1;
			now += count * best.getXp();
		}
	}

	/** The fastest that costs no more for each XP than the player wants to spend, or the cheapest if they all do, and of those that cost the same the fastest. */
	private static Recipe best(List<Recipe> recipes, int level, SpendStyle style, Map<Integer, Long> prices, String favourite)
	{
		List<Recipe> open = recipes.stream().filter(r -> r.getLevel() <= level).collect(Collectors.toList());
		return open.stream().filter(r -> r.getName().equals(favourite)).findFirst()
			.orElseGet(() -> open.stream().filter(r -> r.cost(prices) / r.getXp() <= style.getGpPerXp()).max(Comparator.comparingDouble(Recipe::getRate))
				.orElseGet(() -> open.stream().min(Comparator.<Recipe>comparingDouble(r -> r.cost(prices) / r.getXp()).thenComparing(Comparator.comparingDouble(Recipe::getRate).reversed())).orElse(null)));
	}

	/** Puts something in front of the training. */
	public void buildFirst(Recipe recipe, int level, long count)
	{
		Leg leg = new Leg(recipe, level);
		leg.to = level;
		leg.count = count;
		legs.add(0, leg);
	}

	public List<Leg> getLegs()
	{
		return legs;
	}

	public double getHours()
	{
		return legs.stream().mapToDouble(Leg::getHours).sum();
	}

	/** How many times an inventory has to be filled. */
	public long getLoads()
	{
		return legs.stream().mapToLong(l -> (l.count + l.recipe.getLoad() - 1) / l.recipe.getLoad()).sum();
	}

	/** What all of it costs after selling what's made. Less than nothing is a profit. */
	public long getCost()
	{
		return Math.round(legs.stream().mapToDouble(l -> l.count * l.recipe.cost(prices)).sum());
	}

	/** Everything from here to the goal: what goes into every leg, and whatever else the player wants to end up with. */
	public List<Supply> shopping(List<Supply> others)
	{
		Map<Integer, Supply> needs = new LinkedHashMap<>();
		// A saw is enough once.
		legs.forEach(l -> shopping(l).stream().filter(s -> !needs.containsKey(s.getItemId()) || l.recipe.getTools().stream().noneMatch(t -> t.getItemId() == s.getItemId())).forEach(s -> s.addTo(needs)));
		others.forEach(o -> o.addTo(needs));
		return new ArrayList<>(needs.values());
	}

	/** Everything that goes into a leg. */
	public static List<Supply> shopping(Leg leg)
	{
		Map<Integer, Supply> needs = new LinkedHashMap<>();
		leg.recipe.getInputs().forEach(i -> new Supply(i.getItemId(), i.getName(), (int) Math.min(Integer.MAX_VALUE, i.getQuantity() * leg.count)).addTo(needs));
		leg.recipe.getTools().forEach(t -> t.addTo(needs));
		return new ArrayList<>(needs.values());
	}

	/** Nails stack, and so does what takes more than an inventory, such as runes. */
	public static Supply pile(Supply part, int many)
	{
		return part.getItemId() == ItemID.NAILS || many > SLOTS ? Supply.stacking(part.getItemId(), part.getName(), many) : new Supply(part.getItemId(), part.getName(), many);
	}

	/** What to take out of the bank for one inventory, or for all of it if it stacks. @param others what has to fit next to it */
	public static List<Supply> load(Recipe recipe, long left, List<Supply> others)
	{
		List<Supply> load = new ArrayList<>(recipe.getTools());
		load.addAll(others);
		Map<Boolean, Integer> slots = recipe.getInputs().stream().collect(Collectors.partitioningBy(i -> recipe.isStacking() || i.getItemId() == ItemID.NAILS, Collectors.summingInt(Supply::getQuantity)));
		int room = SLOTS - load.size() - (slots.get(true) > 0 ? 1 : 0);
		long count = Math.max(1, Math.min(left, others.isEmpty() || slots.get(false) == 0 ? recipe.getLoad() : Math.min(recipe.getLoad(), room / slots.get(false))));
		for (Supply input : recipe.getInputs())
		{
			int many = (int) (input.getQuantity() * count);
			load.add(recipe.isStacking() ? Supply.stacking(input.getItemId(), input.getName(), many) : pile(input, many));
		}
		return load;
	}
}
