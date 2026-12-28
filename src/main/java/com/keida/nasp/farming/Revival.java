package com.keida.nasp.farming;

import com.keida.nasp.core.Option;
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
	private static final List<Integer> EARTH_RUNES = List.of(ItemID.EARTHRUNE, ItemID.DUSTRUNE, ItemID.MUDRUNE, ItemID.LAVARUNE);
	private static final List<Integer> SOUL_RUNES = List.of(ItemID.SOULRUNE, ItemID.AETHERRUNE);
	/** Worn, these give as many earth runes as it takes. */
	private static final Set<Integer> EARTH_STAVES = Set.of(ItemID.STAFF_OF_EARTH, ItemID.EARTH_BATTLESTAFF, ItemID.MYSTIC_EARTH_STAFF, ItemID.LAVA_BATTLESTAFF,
		ItemID.MYSTIC_LAVA_STAFF, ItemID.MUD_BATTLESTAFF, ItemID.MYSTIC_MUD_STAFF, ItemID.DUST_BATTLESTAFF, ItemID.MYSTIC_DUST_BATTLESTAFF, ItemID.TOME_OF_EARTH);

	private Revival()
	{
	}

	/** @param runes what's carried, in a pouch too @param worn what's worn */
	public static boolean hasRunes(Map<Integer, Integer> runes, Set<Integer> worn)
	{
		return (worn.stream().anyMatch(EARTH_STAVES::contains) || count(runes, EARTH_RUNES) >= EARTH) && count(runes, SOUL_RUNES) >= SOUL
			&& runes.getOrDefault(ItemID.BLOODRUNE, 0) >= BLOOD && runes.getOrDefault(ItemID.NATURERUNE, 0) >= NATURE;
	}

	private static int count(Map<Integer, Integer> runes, List<Integer> kinds)
	{
		return kinds.stream().mapToInt(k -> runes.getOrDefault(k, 0)).sum();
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
		return Stream.of(POUCHES, EARTH_RUNES, SOUL_RUNES, EARTH_STAVES, List.of(ItemID.BLOODRUNE, ItemID.NATURERUNE)).flatMap(c -> c.stream()).collect(Collectors.toSet());
	}
}
