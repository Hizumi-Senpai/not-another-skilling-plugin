package com.keida.nasp;

import com.keida.nasp.core.Option;
import com.keida.nasp.core.Supply;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Getting ready for a run: look in the bank, buy what's missing, take it all out. */
final class Packing
{
	enum Step
	{
		CHECK("First, check your bank"),
		BUY("Buy what's missing"),
		TAKE("Take these out"),
		READY("Ready");

		private final String label;

		Step(String label)
		{
			this.label = label;
		}

		String getLabel()
		{
			return label;
		}
	}

	static final class Line
	{
		final Supply need;
		/** Still to come out of the bank, or to be swapped from notes. */
		final int toTake;
		final int toBuy;
		final long price;

		Line(Supply need, int carried, int owned, long price)
		{
			this.need = need;
			toTake = Math.max(0, need.getQuantity() - carried);
			toBuy = Math.max(0, need.getQuantity() - owned);
			this.price = price;
		}
	}

	private final List<Line> lines = new ArrayList<>();
	private final Step step;

	/**
	 * @param planting what goes in each patch on this run
	 * @param extras tools and coins to bring
	 * @param carried what's in the inventory, leaving out saplings that are noted because those can't be planted
	 * @param owned inventory and bank together
	 * @param checked whether the bank has been opened recently enough to trust
	 * @param canBuy false for ironmen
	 */
	Packing(Collection<Option> planting, Collection<Supply> extras, Map<Integer, Integer> carried, Map<Integer, Integer> owned, boolean checked, boolean canBuy,
		Map<Integer, Long> prices)
	{
		Map<Integer, Supply> needs = new LinkedHashMap<>();
		for (Option option : planting)
		{
			add(needs, option.getPlant());
			if (option.getPayment() != null)
			{
				add(needs, option.getPayment());
			}
		}
		// Nothing to plant means nothing worth a trip to the bank.
		if (!needs.isEmpty())
		{
			extras.forEach(e -> add(needs, e));
		}
		for (Supply need : needs.values())
		{
			int id = need.getItemId();
			lines.add(new Line(need, carried.getOrDefault(id, 0), owned.getOrDefault(id, 0), prices.getOrDefault(id, 0L)));
		}

		if (lines.stream().allMatch(l -> l.toTake == 0))
		{
			step = Step.READY;
		}
		else if (!checked)
		{
			step = Step.CHECK;
		}
		else if (canBuy && isShort())
		{
			step = Step.BUY;
		}
		else
		{
			// An ironman who's short takes what there is and goes.
			step = lines.stream().anyMatch(l -> l.toTake > l.toBuy) ? Step.TAKE : Step.READY;
		}
	}

	private static void add(Map<Integer, Supply> needs, Supply extra)
	{
		needs.merge(extra.getItemId(), extra,
			(a, b) -> new Supply(a.getItemId(), a.getName(), a.getQuantity() + b.getQuantity()));
	}

	Step getStep()
	{
		return step;
	}

	/** Whether something needed isn't in the inventory or the bank as far as we know. */
	boolean isShort()
	{
		return lines.stream().anyMatch(l -> l.toBuy > 0);
	}

	/** Every item for this run, whether or not it still has to be taken out. */
	Set<Integer> getItems()
	{
		return lines.stream().map(l -> l.need.getItemId()).collect(Collectors.toSet());
	}

	/** What to buy or take right now, depending on the step. */
	List<Line> getTodo()
	{
		if (step == Step.BUY)
		{
			return lines.stream().filter(l -> l.toBuy > 0).collect(Collectors.toList());
		}
		return step == Step.TAKE ? lines.stream().filter(l -> l.toTake > l.toBuy).collect(Collectors.toList()) : List.of();
	}

	int amount(Line line)
	{
		return step == Step.BUY ? line.toBuy : line.toTake - line.toBuy;
	}

	long getCost()
	{
		return lines.stream().mapToLong(l -> l.toBuy * l.price).sum();
	}
}
