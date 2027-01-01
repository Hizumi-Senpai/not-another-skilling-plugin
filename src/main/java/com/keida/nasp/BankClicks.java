package com.keida.nasp;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Counts what's been clicked out of the bank, or out of the tool leprechaun's window. The game takes a moment to hand it over, and quick clicks would go over in that time. */
final class BankClicks
{
	private static final Pattern AMOUNT = Pattern.compile("(?:Withdraw|Remove)-([\\d,]+)");
	/** Ticks after the last click until what's in the inventory can be trusted again, also when a click came to nothing. */
	static final int SETTLED = 5;
	/** More clicks than this for one item is too many. With 100 as the player's own amount, that's nothing below 200. */
	private static final int MANY = 15;

	/** By item: how many there will be once every click has gone through, and when the last one was. */
	private final Map<Integer, Integer> coming = new HashMap<>();
	private final Map<Integer, Integer> clickedAt = new HashMap<>();

	/** @param carried how many the player has as far as we know */
	void click(int item, String option, int carried, int tick)
	{
		Matcher amount = AMOUNT.matcher(option);
		boolean all = option.startsWith("Withdraw-All") || option.startsWith("Remove-All");
		if (all || amount.matches())
		{
			coming.put(item, all ? Integer.MAX_VALUE : (int) Math.min(Integer.MAX_VALUE, (isRecent(item, tick) ? coming.get(item) : carried) + Long.parseLong(amount.group(1).replace(",", ""))));
			clickedAt.put(item, tick);
		}
	}

	/** Whether enough is on its way. */
	boolean isEnough(int item, int needed, int tick)
	{
		return isRecent(item, tick) && coming.get(item) >= needed;
	}

	/** How many still have to be clicked out. @param carried how many the player has as far as we know */
	int missing(int item, int needed, int carried, int tick)
	{
		return Math.max(0, needed - (isRecent(item, tick) ? coming.get(item) : carried));
	}

	/**
	 * What to click to have the right amount with as few clicks as possible, and never too many.
	 *
	 * @param verb "Withdraw" in the bank, "Remove" with the tool leprechaun
	 * @param options what there is to pick for this item, such as "Withdraw-10"
	 * @param missing how many to take, more than 0
	 * @param stock how many there are in there
	 * @return null to leave the usual click
	 */
	static String best(String verb, Collection<String> options, int missing, int stock)
	{
		if (stock <= missing && options.contains(verb + "-All"))
		{
			return verb + "-All";
		}
		List<Integer> amounts = amounts(options, missing);
		// Typing it once beats clicking all day, and from then on that amount has an option of its own.
		return amounts.isEmpty() ? null : clicks(amounts, missing) > MANY && options.contains(verb + "-X") ? verb + "-X"
			: options.stream().filter(o -> offered(o) == amounts.get(0)).findFirst().orElse(null);
	}

	/** How many clicks that takes, or 0 if there's nothing to pick. */
	static int count(Collection<String> options, int missing, int stock)
	{
		return stock <= missing && options.stream().anyMatch(o -> o.endsWith("-All")) ? 1 : clicks(amounts(options, missing), missing);
	}

	/** The amounts to use, from high to low. Without the highest it can be fewer clicks: five times 10 and not 14, 14, 14, 5, 1, 1 and 1. */
	private static List<Integer> amounts(Collection<String> options, int missing)
	{
		List<Integer> amounts = options.stream().map(BankClicks::offered).filter(n -> n > 0 && n <= missing).map(Long::intValue)
			.sorted(Comparator.reverseOrder()).collect(Collectors.toList());
		return IntStream.range(0, amounts.size()).mapToObj(n -> amounts.subList(n, amounts.size())).min(Comparator.comparingInt(a -> clicks(a, missing))).orElse(amounts);
	}

	/** The number in "Withdraw-1,000", or 0 without one. */
	private static long offered(String option)
	{
		Matcher amount = AMOUNT.matcher(option);
		return amount.matches() ? Long.parseLong(amount.group(1).replace(",", "")) : 0;
	}

	/** How many clicks it takes with these amounts, from high to low. */
	private static int clicks(List<Integer> amounts, int missing)
	{
		int clicks = 0;
		int left = missing;
		for (int amount : amounts)
		{
			clicks += left / amount;
			left %= amount;
		}
		return clicks;
	}

	private boolean isRecent(int item, int tick)
	{
		return clickedAt.containsKey(item) && tick - clickedAt.get(item) < SETTLED;
	}
}
