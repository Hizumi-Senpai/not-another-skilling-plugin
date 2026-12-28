package com.keida.nasp;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import net.runelite.api.gameval.ItemID;

/** What to put on at the bank, so it doesn't take up a slot in the inventory. */
final class Wardrobe
{
	/** These work just as well worn, and nobody has to click them. Teleports do, and that's a click more when they're worn. */
	private static final List<Integer> HANDY = List.of(ItemID.FAIRY_ENCHANTED_SECATEURS);

	private Wardrobe()
	{
	}

	/**
	 * @param carried what the run needs that's in the inventory now
	 * @param slots where an item is worn, or -1 if it can't be
	 * @param taken where the player is wearing something already. Swapping wouldn't make any room
	 * @param tight whether there's too little room, so it's worth wearing teleports as well
	 */
	static Set<Integer> toWear(Collection<Integer> carried, IntUnaryOperator slots, Set<Integer> taken, boolean tight)
	{
		Set<Integer> wear = new HashSet<>();
		Set<Integer> full = new HashSet<>(taken);
		for (int item : carried)
		{
			int slot = tight || HANDY.contains(item) ? slots.applyAsInt(item) : -1;
			if (slot >= 0 && full.add(slot))
			{
				wear.add(item);
			}
		}
		return wear;
	}
}
