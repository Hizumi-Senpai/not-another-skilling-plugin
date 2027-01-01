package com.keida.nasp.farming;

import com.keida.nasp.core.Option;
import com.keida.nasp.core.Supply;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.api.gameval.ItemID;

/** Bringing back what died with the Resurrect Crops spell. What it takes is from the OSRS Wiki (read 27 December 2026). */
public final class Revival
{
	public static final int LEVEL = 78;
	/** What the game calls the Arceuus spellbook. */
	public static final int SPELLBOOK = 3;
	public static final List<Integer> POUCHES = List.of(ItemID.DIVINE_RUNE_POUCH, ItemID.DIVINE_RUNE_POUCH_TROUVER, ItemID.BH_RUNE_POUCH, ItemID.BH_RUNE_POUCH_TROUVER);
	private static final int EARTH = 25;
	private static final int BLOOD = 8;
	private static final int NATURE = 12;
	private static final int SOUL = 8;
	/** What one spell takes. Any of the runes in a need will do, and the plain one goes first. */
	private static final List<Need> NEEDS = List.of(new Need(EARTH, ItemID.EARTHRUNE, ItemID.DUSTRUNE, ItemID.MUDRUNE, ItemID.LAVARUNE), new Need(BLOOD, ItemID.BLOODRUNE),
		new Need(NATURE, ItemID.NATURERUNE), new Need(SOUL, ItemID.SOULRUNE, ItemID.AETHERRUNE));
	private static final Map<Integer, String> NAMES = Map.of(ItemID.EARTHRUNE, "Earth rune", ItemID.DUSTRUNE, "Dust rune", ItemID.MUDRUNE, "Mud rune", ItemID.LAVARUNE, "Lava rune",
		ItemID.BLOODRUNE, "Blood rune", ItemID.NATURERUNE, "Nature rune", ItemID.SOULRUNE, "Soul rune", ItemID.AETHERRUNE, "Aether rune");
	/** Every rune the spell can take. */
	public static final Set<Integer> RUNES = NAMES.keySet();
	/** Worn, these give as many earth runes as it takes. */
	private static final Set<Integer> EARTH_STAVES = Set.of(ItemID.STAFF_OF_EARTH, ItemID.EARTH_BATTLESTAFF, ItemID.MYSTIC_EARTH_STAFF, ItemID.LAVA_BATTLESTAFF,
		ItemID.MYSTIC_LAVA_STAFF, ItemID.MUD_BATTLESTAFF, ItemID.MYSTIC_MUD_STAFF, ItemID.DUST_BATTLESTAFF, ItemID.MYSTIC_DUST_BATTLESTAFF, ItemID.TOME_OF_EARTH);

	private Revival()
	{
	}

	private static final class Need
	{
		private final int amount;
		private final List<Integer> kinds;

		private Need(int amount, Integer... kinds)
		{
			this.amount = amount;
			this.kinds = List.of(kinds);
		}

		private int shortOf(Map<Integer, Integer> runes)
		{
			return Math.max(0, amount - kinds.stream().mapToInt(k -> runes.getOrDefault(k, 0)).sum());
		}

		/** How many of one kind to have, on top of what's there, or null if no single kind is enough. */
		private Supply topUp(Map<Integer, Integer> runes, Map<Integer, Integer> all)
		{
			int more = shortOf(runes);
			return kinds.stream().filter(k -> all.getOrDefault(k, 0) - runes.getOrDefault(k, 0) >= more).findFirst()
				.map(k -> Supply.stacking(k, NAMES.get(k), runes.getOrDefault(k, 0) + more)).orElse(null);
		}
	}

	private static Stream<Need> needs(Set<Integer> worn)
	{
		return NEEDS.stream().skip(worn.stream().anyMatch(EARTH_STAVES::contains) ? 1 : 0);
	}

	/** @param runes what's carried, in a pouch too @param worn what's worn */
	public static boolean hasRunes(Map<Integer, Integer> runes, Set<Integer> worn)
	{
		return needs(worn).allMatch(n -> n.shortOf(runes) == 0);
	}

	/** Whether there's enough for one spell, without having to mix two kinds from the bank. @param all everything the player has, with what's carried */
	public static boolean canAdd(Map<Integer, Integer> carried, Map<Integer, Integer> all, Set<Integer> worn)
	{
		return needs(worn).allMatch(n -> n.topUp(carried, all) != null);
	}

	/** What to add for one spell. @param all everything the player has, with what's carried */
	public static List<Supply> missing(Map<Integer, Integer> carried, Map<Integer, Integer> all, Set<Integer> worn)
	{
		return needs(worn).filter(n -> n.shortOf(carried) > 0).map(n -> n.topUp(carried, all)).filter(s -> s != null).collect(Collectors.toList());
	}

	/** A normal pouch only takes three kinds, so this is the one to carry next to it. Null if all of it fits. */
	public static Supply loose(Map<Integer, Integer> bag, Map<Integer, Integer> pouch, Map<Integer, Integer> all, Set<Integer> worn)
	{
		List<Need> needs = needs(worn).collect(Collectors.toList());
		if (needs.size() < NEEDS.size())
		{
			return null;
		}
		// One that's loose already, or else the only one the pouch doesn't have, or else the earth runes.
		Need loose = needs.stream().filter(n -> n.shortOf(bag) == 0).findFirst().orElse(null);
		if (loose == null)
		{
			List<Need> outside = needs.stream().filter(n -> n.kinds.stream().noneMatch(pouch::containsKey)).collect(Collectors.toList());
			loose = outside.size() == 1 ? outside.get(0) : needs.get(0);
		}
		return loose.topUp(bag, all);
	}

	public static boolean isDivine(int pouch)
	{
		return pouch == ItemID.DIVINE_RUNE_POUCH || pouch == ItemID.DIVINE_RUNE_POUCH_TROUVER;
	}

	/** How often it works, going by the player's Magic level. */
	static double chance(int magic)
	{
		return (Math.floor(64 * (Math.min(magic, 99) - 36) / 21.0 + 0.5) + 1) / 256;
	}

	/** Whether saving the crop is worth more than the runes on average. A cheap sapling isn't. @param crop what died, or for a herb patch what usually goes in, since the game doesn't say which herb it was. Null if that isn't known either */
	public static boolean isWorthIt(Option crop, int magic, Map<Integer, Long> prices)
	{
		if (crop == null)
		{
			return true;
		}
		Integer herb = CropPack.produceOf(crop);
		long value = herb == null ? prices.getOrDefault(crop.getPlant().getItemId(), 0L) : CropPack.HERBS_PER_PATCH * prices.getOrDefault(herb, 0L);
		long cost = EARTH * prices.getOrDefault(ItemID.EARTHRUNE, 0L) + BLOOD * prices.getOrDefault(ItemID.BLOODRUNE, 0L)
			+ NATURE * prices.getOrDefault(ItemID.NATURERUNE, 0L) + SOUL * prices.getOrDefault(ItemID.SOULRUNE, 0L);
		return value * chance(magic) > cost;
	}

	/** Everything whose price it takes to tell. */
	public static List<Integer> priced(Option crop)
	{
		Integer herb = crop == null ? null : CropPack.produceOf(crop);
		return Stream.of(ItemID.EARTHRUNE, ItemID.BLOODRUNE, ItemID.NATURERUNE, ItemID.SOULRUNE, crop == null ? null : crop.getPlant().getItemId(), herb)
			.filter(i -> i != null).collect(Collectors.toList());
	}

	public static Set<Integer> items()
	{
		return Stream.of(POUCHES, RUNES, EARTH_STAVES).flatMap(c -> c.stream()).collect(Collectors.toSet());
	}
}
