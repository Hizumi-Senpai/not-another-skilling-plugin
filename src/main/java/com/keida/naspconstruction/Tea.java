package com.keida.naspconstruction;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.api.gameval.ItemID;

/** Making a cup of tea in the player's own kitchen, one step at a time, going by what they have on them. The steps are from the OSRS Wiki. */
final class Tea
{
	/** Each from the plainest to the best. What's in them decides what's next, and only the cup how much it helps. */
	private static final List<Integer> DRINKS = List.of(ItemID.POH_CLAYCUP_TEA, ItemID.POH_CLAYCUP_TEA_MILKY, ItemID.POH_CHINACUP_TEA, ItemID.POH_CHINACUP_TEA_MILKY, ItemID.POH_GILTCHINACUP_TEA, ItemID.POH_GILTCHINACUP_TEA_MILKY);
	private static final List<Integer> CUPS = List.of(ItemID.POH_CLAYCUP_EMPTY, ItemID.POH_CHINACUP_EMPTY, ItemID.POH_GILTCHINACUP_EMPTY);
	private static final List<Integer> POTS = List.of(ItemID.POH_TEAPOT_CLAY_EMPTY, ItemID.POH_TEAPOT_PORCELAIN_EMPTY, ItemID.POH_TEAPOT_GILTPORCELAIN_EMPTY);
	private static final List<Integer> LEAVES = List.of(ItemID.POH_TEAPOT_CLAY_LEAVES, ItemID.POH_TEAPOT_PORCELAIN_LEAVES, ItemID.POH_TEAPOT_GILTPORCELAIN_LEAVES);
	private static final List<Integer> TEAPOTS = List.of(ItemID.POH_TEAPOT_CLAY_4, ItemID.POH_TEAPOT_CLAY_3, ItemID.POH_TEAPOT_CLAY_2, ItemID.POH_TEAPOT_CLAY_1,
		ItemID.POH_TEAPOT_PORCELAIN_4, ItemID.POH_TEAPOT_PORCELAIN_3, ItemID.POH_TEAPOT_PORCELAIN_2, ItemID.POH_TEAPOT_PORCELAIN_1,
		ItemID.POH_TEAPOT_GILTPORCELAIN_4, ItemID.POH_TEAPOT_GILTPORCELAIN_3, ItemID.POH_TEAPOT_GILTPORCELAIN_2, ItemID.POH_TEAPOT_GILTPORCELAIN_1);

	private Tea()
	{
	}

	/** @param bag what the player has on them */
	static String next(Map<Integer, Integer> bag)
	{
		boolean cup = hasAny(bag, CUPS);
		boolean leaves = hasAny(bag, LEAVES);
		return hasAny(bag, DRINKS) ? "Drink your tea first"
			: hasAny(bag, TEAPOTS) && cup ? "Use the teapot on the cup"
			: !cup || !(leaves || hasAny(bag, POTS) || hasAny(bag, TEAPOTS)) ? "Take a kettle, a teapot and the best cup there is from your shelves"
			: !leaves ? bag.containsKey(ItemID.POH_TEA_LEAVES) ? "Use the tea leaves on the teapot" : "Take tea leaves from your larder"
			: bag.containsKey(ItemID.POH_KETTLE_BOILED) ? "Use the hot kettle on the teapot"
			: bag.containsKey(ItemID.POH_KETTLE_WATER) ? "Use the full kettle on the stove"
			: bag.containsKey(ItemID.POH_KETTLE_EMPTY) ? "Use the kettle on the sink" : "Take the kettle off the stove once it boils";
	}

	/** What to click in the inventory for that, or nothing. */
	static Set<Integer> use(String step)
	{
		return step.startsWith("Drink") ? new HashSet<>(DRINKS) : step.startsWith("Use the teapot") ? both(TEAPOTS, CUPS)
			: step.startsWith("Use the tea leaves") ? both(List.of(ItemID.POH_TEA_LEAVES), POTS) : step.startsWith("Use the hot kettle") ? both(List.of(ItemID.POH_KETTLE_BOILED), LEAVES)
			: step.startsWith("Use the full kettle") ? Set.of(ItemID.POH_KETTLE_WATER) : step.startsWith("Use the kettle") ? Set.of(ItemID.POH_KETTLE_EMPTY) : Set.of();
	}

	private static Set<Integer> both(List<Integer> first, List<Integer> second)
	{
		return Stream.of(first, second).flatMap(List::stream).collect(Collectors.toSet());
	}

	/** Whether all that's left is to drink it. */
	static boolean isReady(String step)
	{
		return step.startsWith("Drink");
	}

	/** What in the kitchen a step is about, or null for what's done by hand. */
	static String placeOf(String step)
	{
		return Stream.of("shelves", "larder", "sink", "stove").filter(step::contains).findFirst().orElse(null);
	}

	private static boolean hasAny(Map<Integer, Integer> bag, Collection<Integer> items)
	{
		return items.stream().anyMatch(bag::containsKey);
	}
}
