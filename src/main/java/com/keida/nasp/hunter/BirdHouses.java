package com.keida.nasp.hunter;

import com.keida.nasp.core.Need;
import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.PatchReading;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.runelite.api.Quest;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;

/**
 * The four bird house spots on Fossil Island. Levels are from the OSRS Wiki (read 26 December 2026). What Time Tracking
 * saves about them is read the way it does (BSD 2-Clause).
 */
public final class BirdHouses
{
	public static final String KIND = "BIRD_HOUSE";
	/** Where they are, by the name {@link com.keida.nasp.farming.Teleport} has for it. */
	public static final String AREA = "Fossil Island";
	private static final int MINUTES = 50;
	/** Any cheap seed does, and what goes in doesn't change what comes out. */
	private static final int SEEDS = 10;

	private static final Need VOYAGE = Need.quest(Quest.BONE_VOYAGE);

	private static final List<Slot> SLOTS = List.of(
		spot("Fossil Island meadow, north", VarPlayerID.BIRDHOUSE_TRANSMIT_A, 3676, 3882),
		spot("Fossil Island meadow, south", VarPlayerID.BIRDHOUSE_TRANSMIT_B, 3679, 3814),
		spot("Fossil Island valley, north", VarPlayerID.BIRDHOUSE_TRANSMIT_C, 3768, 3760),
		spot("Fossil Island valley, south", VarPlayerID.BIRDHOUSE_TRANSMIT_D, 3762, 3755));

	/** In the order the game numbers them, which is also by level. */
	private static final List<Supply> HOUSES = List.of(
		new Supply(ItemID.BIRDHOUSE_NORMAL, "Bird house", 1),
		new Supply(ItemID.BIRDHOUSE_OAK, "Oak bird house", 1),
		new Supply(ItemID.BIRDHOUSE_WILLOW, "Willow bird house", 1),
		new Supply(ItemID.BIRDHOUSE_TEAK, "Teak bird house", 1),
		new Supply(ItemID.BIRDHOUSE_MAPLE, "Maple bird house", 1),
		new Supply(ItemID.BIRDHOUSE_MAHOGANY, "Mahogany bird house", 1),
		new Supply(ItemID.BIRDHOUSE_YEW, "Yew bird house", 1),
		new Supply(ItemID.BIRDHOUSE_MAGIC, "Magic bird house", 1),
		new Supply(ItemID.BIRDHOUSE_REDWOOD, "Redwood bird house", 1));
	private static final int[] LEVELS = {5, 14, 24, 34, 44, 49, 59, 74, 89};
	/** How often a roll gives a nest, up to 50 Hunter. That doubles by 99. From the OSRS Wiki (read 29 December 2026). */
	private static final double[] NESTS = {0.15, 0.187, 0.192, 0.195, 0.21, 0.225, 0.24, 0.255, 0.262};
	private static final int ROLLS = 5;

	private static final List<Supply> SEED_KINDS = List.of(
		Supply.stacking(ItemID.BARLEY_SEED, "Barley seed", SEEDS),
		Supply.stacking(ItemID.HAMMERSTONE_HOP_SEED, "Hammerstone seed", SEEDS),
		Supply.stacking(ItemID.ASGARNIAN_HOP_SEED, "Asgarnian seed", SEEDS),
		Supply.stacking(ItemID.JUTE_SEED, "Jute seed", SEEDS),
		Supply.stacking(ItemID.POTATO_SEED, "Potato seed", SEEDS),
		Supply.stacking(ItemID.ONION_SEED, "Onion seed", SEEDS),
		Supply.stacking(ItemID.CABBAGE_SEED, "Cabbage seed", SEEDS));

	/** The same one every time, since a new one counts as a change. */
	private static final Map<Integer, Option> HELD = new HashMap<>();

	private BirdHouses()
	{
	}

	public static boolean isHouse(Slot slot)
	{
		return slot.getKind().equals(KIND);
	}

	public static List<Slot> slots()
	{
		return SLOTS;
	}

	public static int lowestLevel()
	{
		return LEVELS[0];
	}

	/**
	 * What to put up: the best house the level allows, or the best one there's enough of for an ironman.
	 *
	 * @param spots how many spots need one
	 * @return null if the level is too low
	 */
	public static Option best(int hunter, int spots, Map<Integer, Integer> owned, Map<Integer, Long> prices, boolean canBuy)
	{
		int best = -1;
		int stocked = -1;
		for (int i = 0; i < LEVELS.length && LEVELS[i] <= hunter; i++)
		{
			best = i;
			if (owned.getOrDefault(HOUSES.get(i).getItemId(), 0) >= Math.max(1, spots))
			{
				stocked = i;
			}
		}
		if (best < 0)
		{
			return null;
		}
		int pick = !canBuy && stocked >= 0 ? stocked : best;
		return new Option("BIRD_HOUSE_" + pick, HOUSES.get(pick).getName(), KIND, LEVELS[pick], 0, MINUTES, HOUSES.get(pick), -1,
			seeds(spots, owned, prices));
	}

	/** What was planned, with the house and the seeds that are in the inventory if those are others. */
	public static Option held(Option planned, Map<Integer, Integer> bag)
	{
		Supply house = pick(HOUSES, planned.getPlant(), bag);
		Supply seeds = pick(SEED_KINDS, planned.getPayment(), bag);
		if (house == planned.getPlant() && seeds == planned.getPayment())
		{
			return planned;
		}
		int kind = HOUSES.indexOf(house);
		return HELD.computeIfAbsent(kind * SEED_KINDS.size() + SEED_KINDS.indexOf(seeds),
			k -> new Option("BIRD_HOUSE_" + kind, house.getName(), KIND, LEVELS[kind], 0, MINUTES, house, -1, seeds));
	}

	private static Supply pick(List<Supply> kinds, Supply planned, Map<Integer, Integer> bag)
	{
		Predicate<Supply> held = s -> bag.getOrDefault(s.getItemId(), 0) >= s.getQuantity();
		return held.test(planned) ? planned : kinds.stream().filter(held).findFirst().orElse(planned);
	}

	/**
	 * Slots to have free for what comes out of full houses: more nests than the average, since it's down to luck, and one for the feathers.
	 *
	 * @param key of the kind of house, from {@link #best}
	 */
	public static int room(String key, int houses, int hunter)
	{
		if (houses == 0)
		{
			return 0;
		}
		double roll = NESTS[Integer.parseInt(key.substring(key.lastIndexOf('_') + 1))] * (1 + Math.max(0, hunter - 50) / 49.0);
		// There's also up to one with seeds in each.
		double seeds = 0.004 + 0.8 * (hunter - 1) / 98;
		double spread = Math.sqrt(houses * (ROLLS * roll * (1 - roll) + seeds * (1 - seeds)));
		return (int) Math.ceil(houses * (ROLLS * roll + seeds) + spread) + 1;
	}

	/** Seeds there are already enough of, or else the cheapest. */
	private static Supply seeds(int spots, Map<Integer, Integer> owned, Map<Integer, Long> prices)
	{
		Supply cheapest = null;
		for (Supply seed : SEED_KINDS)
		{
			if (owned.getOrDefault(seed.getItemId(), 0) >= Math.max(1, spots) * SEEDS)
			{
				return seed;
			}
			long price = prices.getOrDefault(seed.getItemId(), 0L);
			if (cheapest == null || (price > 0 && price < prices.getOrDefault(cheapest.getItemId(), Long.MAX_VALUE)))
			{
				cheapest = seed;
			}
		}
		return cheapest;
	}

	/** @param saved Time Tracking's note, "value:time seen", or null if there is none */
	public static PatchReading read(String saved, long now)
	{
		String[] parts = saved == null ? new String[0] : saved.split(":");
		if (parts.length != 2 || !parts[0].matches("\\d{1,3}") || !parts[1].matches("\\d{1,18}"))
		{
			return PatchReading.of(PatchReading.State.UNSEEN, 0);
		}
		int value = Integer.parseInt(parts[0]);
		if (value == 0)
		{
			return PatchReading.of(PatchReading.State.EMPTY, 0);
		}
		if (value > HOUSES.size() * 3)
		{
			return PatchReading.of(PatchReading.State.UNSEEN, 0);
		}
		// Every house has three values, and only the last one has seeds in it.
		if (value % 3 != 0)
		{
			return PatchReading.of(PatchReading.State.BUILT, 0);
		}
		long left = Long.parseLong(parts[1]) + MINUTES * 60 - now;
		return left <= 0 ? PatchReading.of(PatchReading.State.READY, 0) : PatchReading.of(PatchReading.State.GROWING, (left + 59) / 60);
	}

	public static Set<Integer> items()
	{
		Set<Integer> items = new HashSet<>();
		HOUSES.forEach(h -> items.add(h.getItemId()));
		SEED_KINDS.forEach(s -> items.add(s.getItemId()));
		return items;
	}

	/** The key is where Time Tracking saves this spot. */
	private static Slot spot(String place, int varp, int x, int y)
	{
		return new Slot("birdhouse." + varp, place, KIND, 1, x, y, VOYAGE);
	}
}
