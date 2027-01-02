package com.keida.naspsailing;

import com.keida.naspsailing.core.Supply;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.runelite.api.gameval.ItemID;

/** What to take out of the bank: tools for charting, repair kits, coins, and materials for the boat. */
final class Packing
{
	static final class Line
	{
		final Supply need;
		/** Still to come out of the bank. */
		final int toTake;
		final int toBuy;
		private final boolean stacks;

		Line(Supply need, int carried, int owned)
		{
			this.need = need;
			stacks = need.isStacking() || need.getItemId() == ItemID.COINS;
			toTake = Math.max(0, need.getQuantity() - carried);
			toBuy = Math.max(0, need.getQuantity() - owned);
		}

		/** How many of these can come out of the bank right now. */
		int getTakeNow()
		{
			return Math.max(0, toTake - toBuy);
		}

		/** Whether the player has all of it. */
		boolean isTaken()
		{
			return toTake == 0;
		}

		boolean isStacking()
		{
			return stacks;
		}
	}

	private final List<Line> lines = new ArrayList<>();

	/** @param carried what's in the inventory or worn @param owned that and the bank together */
	Packing(Collection<Supply> gear, Map<Integer, Integer> carried, Map<Integer, Integer> owned)
	{
		Map<Integer, Supply> needs = new LinkedHashMap<>();
		gear.forEach(g -> g.addTo(needs));
		needs.forEach((id, need) -> lines.add(new Line(need, carried.getOrDefault(id, 0), owned.getOrDefault(id, 0))));
	}

	/** Everything on the list, whether or not it still has to be taken out. */
	List<Line> getLines()
	{
		return lines;
	}

	List<Integer> getItems()
	{
		return lines.stream().map(l -> l.need.getItemId()).collect(Collectors.toList());
	}

	/** With what a click takes out now in front, so one spot in the bank can be clicked until it's all out. What you have to type an amount for comes after the rest. @param wrong whether the Note switch has to be flipped first */
	List<Line> inOrder(Predicate<Line> wrong)
	{
		return lines.stream().sorted(Comparator.comparingInt(l -> rank(l, wrong.test(l)))).collect(Collectors.toList());
	}

	private static int rank(Line line, boolean wrong)
	{
		return line.getTakeNow() > 0 ? wrong ? 2 : BankClicks.isTyped(line.getTakeNow()) ? 1 : 0 : line.isTaken() ? 5 : 4;
	}

	/** What can come out of the bank right now. */
	List<Line> getToTake()
	{
		return lines.stream().filter(l -> l.getTakeNow() > 0).collect(Collectors.toList());
	}
}
