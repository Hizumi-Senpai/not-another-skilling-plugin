package com.keida.nasp;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Counts what's been clicked out of the bank, or out of the tool leprechaun's window. The game takes a moment to hand it over, and quick clicks would go over in that time. */
final class BankClicks
{
	private static final Pattern AMOUNT = Pattern.compile("(?:Withdraw|Remove)-([\\d,]+)");
	/** Ticks after the last click until what's in the inventory can be trusted again, also when a click came to nothing. */
	static final int SETTLED = 3;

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

	private boolean isRecent(int item, int tick)
	{
		return clickedAt.containsKey(item) && tick - clickedAt.get(item) < SETTLED;
	}
}
