package com.keida.nasp.farming;

import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;
import net.runelite.api.gameval.ItemID;

/**
 * Works out how much stamina a run needs from how far it is on foot. Potion effects and run energy are from
 * the OSRS Wiki (read 26 December 2026).
 */
public enum Stamina
{
	NONE("Don't pack any", 0, 0),
	/** 20% energy and 70% less drain for 2 minutes. */
	REGULAR("Stamina potion", 2000, 200, ItemID._1DOSESTAMINA, ItemID._2DOSESTAMINA, ItemID._3DOSESTAMINA, ItemID._4DOSESTAMINA),
	/** 40% energy and 70% less drain for 4 minutes. */
	EXTENDED("Extended stamina potion", 4000, 400, ItemID._1DOSE2STAMINA, ItemID._2DOSE2STAMINA, ItemID._3DOSE2STAMINA, ItemID._4DOSE2STAMINA),
	/** All of it, but it doesn't slow the drain. */
	POOL("Pool in my house", 0, 0);

	private static final int FULL = 10_000;
	/** Drink below this, which is about when most people do. */
	public static final int LOW = 3_000;
	/** Don't bother for the last few steps. */
	private static final int NEARLY_THERE = 40;
	/** Ticks spent standing still at a patch, getting energy back. */
	private static final int WORK_TICKS = 25;
	/** From one patch to the next at the same place. */
	private static final int NEXT_DOOR = 40;
	private static final int ELSEWHERE = 120;
	/** About how long it takes to go home, walk to the pool and drink, on the way to somewhere else. */
	private static final int DETOUR_TICKS = 12;

	/** Rough tiles on foot to each place from its closest teleport, until a real run has been measured. */
	private static final Map<String, Integer> TILES = new LinkedHashMap<>();

	static
	{
		TILES.put("Farming Guild", 40);
		TILES.put("Varrock", 45);
		TILES.put("Lumbridge", 45);
		TILES.put("Falador farm", 80);
		TILES.put("Falador", 45);
		TILES.put("Taverley", 60);
		TILES.put("Gnome Stronghold", 100);
		TILES.put("Nemus Retreat", 80);
		TILES.put("Kastori", 60);
		TILES.put("Catherby", 75);
		TILES.put("Brimhaven", 50);
		TILES.put("Lletya", 40);
		TILES.put("Fossil Island", 80);
		TILES.put("Tai Bwo Wannai", 60);
	}

	private final String label;
	private final int restores;
	private final int lasts;
	/** By doses, from one to four. */
	private final int[] potions;

	Stamina(String label, int restores, int lasts, int... potions)
	{
		this.label = label;
		this.restores = restores;
		this.lasts = lasts;
		this.potions = potions;
	}

	/**
	 * How far each patch is on foot.
	 *
	 * @param measured tiles counted on an earlier run, or 0 if there hasn't been one
	 */
	public static List<Integer> legs(List<Slot> patches, ToIntFunction<Slot> measured)
	{
		List<Integer> legs = new ArrayList<>();
		Set<String> visited = new HashSet<>();
		for (Slot patch : patches)
		{
			String place = TILES.keySet().stream().filter(patch.getPlace()::startsWith).findFirst().orElse(patch.getPlace());
			boolean first = visited.add(place);
			int known = measured.applyAsInt(patch);
			legs.add(known > 0 ? known : first ? TILES.getOrDefault(place, ELSEWHERE) : NEXT_DOOR);
		}
		return legs;
	}

	/** Energy that running takes per tick. */
	private static int drain(int agility, int weight)
	{
		int load = Math.min(Math.max(weight, 0), 64);
		return (int) ((60 + 67 * load / 64) * (1 - agility / 300.0));
	}

	/** Whether the player would run out, and then walk for longer than it takes to go home for a drink first. */
	public static boolean isTooFar(int tiles, int energy, int agility, int weight)
	{
		return energy < (tiles / 2 - DETOUR_TICKS) * drain(agility, weight);
	}

	/** How many times a run is worth going home for. */
	public static int drinksFor(List<Integer> legs, int agility, int weight)
	{
		int energy = FULL;
		int drinks = 0;
		for (int leg : legs)
		{
			if (isTooFar(leg, energy, agility, weight) && energy < FULL)
			{
				energy = FULL;
				drinks++;
			}
			energy = Math.min(FULL, Math.max(0, energy - leg / 2 * drain(agility, weight)) + WORK_TICKS * (agility / 10 + 15));
		}
		return drinks;
	}

	/** Plays the run out tick by tick and counts the doses it takes. */
	public int dosesFor(List<Integer> legs, int agility, int weight)
	{
		if (potions.length == 0)
		{
			return 0;
		}
		int left = legs.stream().mapToInt(Integer::intValue).sum();
		int drain = drain(agility, weight);
		int recovery = agility / 10 + 15;
		int energy = FULL;
		int active = 0;
		int doses = 0;
		for (int leg : legs)
		{
			for (int tile = 0; tile < leg; tile += 2)
			{
				if (energy < LOW && active == 0 && left > NEARLY_THERE)
				{
					energy = Math.min(FULL, energy + restores);
					active = lasts;
					doses++;
				}
				energy = Math.max(0, energy - (active > 0 ? (int) (drain * 0.3) : drain));
				active = Math.max(0, active - 1);
				left -= 2;
			}
			energy = Math.min(FULL, energy + WORK_TICKS * recovery);
			active = Math.max(0, active - WORK_TICKS);
		}
		return doses;
	}

	/**
	 * The potions to bring for this many doses: what's already carried, then the smallest one in the bank that's enough,
	 * then full ones.
	 */
	public Supply pack(int doses, Map<Integer, Integer> carried, Map<Integer, Integer> owned)
	{
		if (doses <= 0 || potions.length == 0)
		{
			return null;
		}
		for (Map<Integer, Integer> where : List.of(carried, owned))
		{
			for (int size = 1; size <= 4; size++)
			{
				int count = (doses + size - 1) / size;
				// More than one potion is only sensible if they're full.
				if (where.getOrDefault(potions[size - 1], 0) >= count && (count == 1 || size == 4))
				{
					return supply(size, count);
				}
			}
		}
		return supply(4, (doses + 3) / 4);
	}

	private Supply supply(int size, int count)
	{
		return new Supply(potions[size - 1], label + "(" + size + ")", count);
	}

	public boolean isOwned(Map<Integer, Integer> owned)
	{
		for (int potion : potions)
		{
			if (owned.getOrDefault(potion, 0) > 0)
			{
				return true;
			}
		}
		return false;
	}

	public static Set<Integer> allItems()
	{
		Set<Integer> ids = new HashSet<>();
		for (Stamina stamina : values())
		{
			for (int potion : stamina.potions)
			{
				ids.add(potion);
			}
		}
		return ids;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
