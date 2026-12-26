package com.keida.nasp.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What the next few days of a plan use up, minus what the player already owns. */
public final class BuyList
{
	public static final class Line
	{
		private final Supply need;
		private final int have;
		private final long price;

		Line(Supply need, int have, long price)
		{
			this.need = need;
			this.have = Math.min(have, need.getQuantity());
			this.price = price;
		}

		public Supply getNeed()
		{
			return need;
		}

		public int getHave()
		{
			return have;
		}

		public int getMissing()
		{
			return need.getQuantity() - have;
		}

		public long getCost()
		{
			return price * getMissing();
		}
	}

	private final List<Line> lines = new ArrayList<>();

	/** What it takes to do these once. */
	public BuyList(Collection<Option> options, Map<Integer, Integer> stock, Map<Integer, Long> prices)
	{
		this(options, stock, prices, false);
	}

	/**
	 * @param also things to do besides the plan, once for each time they'd be done
	 * @param days how many days of plantings to cover; 0 is just the run you'd do now
	 * @param countSeeds whether owning a seed is as good as owning the sapling. Not for a run you're about to do.
	 */
	public BuyList(Plan plan, double days, Map<Integer, Integer> stock, Map<Integer, Long> prices, boolean countSeeds, Collection<Option> also)
	{
		this(options(plan, days, also), stock, prices, countSeeds);
	}

	private static List<Option> options(Plan plan, double days, Collection<Option> also)
	{
		List<Option> options = new ArrayList<>();
		for (Plan.Step step : plan.getSteps())
		{
			if (step.getDay() > 0 && step.getDay() >= days)
			{
				continue;
			}
			options.add(step.getOption());
		}
		options.addAll(also);
		return options;
	}

	private BuyList(Collection<Option> options, Map<Integer, Integer> stock, Map<Integer, Long> prices, boolean countSeeds)
	{
		Map<Integer, Supply> needs = new LinkedHashMap<>();
		Map<Integer, Integer> seeds = new LinkedHashMap<>();
		for (Option option : options)
		{
			add(needs, option.getPlant());
			seeds.put(option.getPlant().getItemId(), option.getSeedId());
			if (option.getPayment() != null)
			{
				add(needs, option.getPayment());
			}
		}
		for (Supply need : needs.values())
		{
			int have = stock.getOrDefault(need.getItemId(), 0);
			Integer seed = seeds.get(need.getItemId());
			if (seed != null && seed != need.getItemId() && countSeeds)
			{
				have += stock.getOrDefault(seed, 0);
			}
			lines.add(new Line(need, have, prices.getOrDefault(need.getItemId(), 0L)));
		}
	}

	private static void add(Map<Integer, Supply> needs, Supply extra)
	{
		needs.merge(extra.getItemId(), extra,
			(a, b) -> a.plus(b.getQuantity()));
	}

	public List<Line> getLines()
	{
		return lines;
	}

	public int getMissingItems()
	{
		return (int) lines.stream().filter(l -> l.getMissing() > 0).count();
	}

	public long getCost()
	{
		return lines.stream().mapToLong(Line::getCost).sum();
	}
}
