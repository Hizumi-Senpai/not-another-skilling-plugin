package com.keida.naspconstruction;

import com.keida.naspconstruction.core.Supply;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.ItemID;

/**
 * Tabs, scrolls and jewellery Shortest Path may pick for the way. Here they're for finding the right one in the inventory, and for what to
 * pack: one to the house, and one back to a bank. Names were checked against its data (BSD 2-Clause).
 */
enum Teleport
{
	CONSTRUCTION_CAPE("Construction cape", "Construction cape", ItemID.SKILLCAPE_CONSTRUCTION, ItemID.SKILLCAPE_CONSTRUCTION_TRIMMED),
	HOUSE_TAB("Teleport to house", "Teleport to House tablet", ItemID.POH_TABLET_TELEPORTTOHOUSE),
	VARROCK_TAB("Varrock teleport", "Varrock tablet", ItemID.POH_TABLET_VARROCKTELEPORT),
	LUMBRIDGE_TAB("Lumbridge teleport", "Lumbridge tablet", ItemID.POH_TABLET_LUMBRIDGETELEPORT),
	FALADOR_TAB("Falador teleport", "Falador tablet", ItemID.POH_TABLET_FALADORTELEPORT),
	TAVERLEY_TAB("Taverley teleport", "Taverley tablet", ItemID.NZONE_TELETAB_TAVERLEY),
	BRIMHAVEN_TAB("Brimhaven teleport", "Brimhaven tablet", ItemID.NZONE_TELETAB_BRIMHAVEN),
	CATHERBY_TAB("Catherby teleport", "Catherby tablet", ItemID.LUNAR_TABLET_CATHERBY_TELEPORT),
	CAMELOT_TAB("Camelot teleport", "Camelot tablet", ItemID.POH_TABLET_CAMELOTTELEPORT),
	ARDOUGNE_TAB("Ardougne teleport", "Ardougne tablet", ItemID.POH_TABLET_ARDOUGNETELEPORT),
	KOUREND_TAB("Kourend castle teleport", "Kourend Castle tablet", ItemID.POH_TABLET_KOURENDTELEPORT),
	CIVITAS_TAB("Civitas illa Fortis teleport", "Civitas illa Fortis tablet",
		ItemID.POH_TABLET_FORTISTELEPORT),
	TROLLHEIM_TAB("Trollheim teleport", "Trollheim tablet", ItemID.NZONE_TELETAB_TROLLHEIM),
	TAI_BWO_SCROLL("Tai bwo wannai teleport", "Tai bwo wannai teleport", ItemID.TELEPORTSCROLL_TAIBWO),
	RING_OF_WEALTH("Ring of wealth", "Ring of wealth", ItemID.RING_OF_WEALTH_5, ItemID.RING_OF_WEALTH_4,
		ItemID.RING_OF_WEALTH_3, ItemID.RING_OF_WEALTH_2, ItemID.RING_OF_WEALTH_1, ItemID.RING_OF_WEALTH_I5, ItemID.RING_OF_WEALTH_I4,
		ItemID.RING_OF_WEALTH_I3, ItemID.RING_OF_WEALTH_I2, ItemID.RING_OF_WEALTH_I1),
	SKILLS_NECKLACE("Skills necklace", "Skills necklace", ItemID.JEWL_NECKLACE_OF_SKILLS_6, ItemID.JEWL_NECKLACE_OF_SKILLS_5,
		ItemID.JEWL_NECKLACE_OF_SKILLS_4, ItemID.JEWL_NECKLACE_OF_SKILLS_3, ItemID.JEWL_NECKLACE_OF_SKILLS_2, ItemID.JEWL_NECKLACE_OF_SKILLS_1),
	NECKLACE_OF_PASSAGE("Necklace of passage", "Necklace of passage", ItemID.NECKLACE_OF_PASSAGE_5, ItemID.NECKLACE_OF_PASSAGE_4,
		ItemID.NECKLACE_OF_PASSAGE_3, ItemID.NECKLACE_OF_PASSAGE_2, ItemID.NECKLACE_OF_PASSAGE_1),
	FARMING_CAPE("Farming cape", "Farming cape", ItemID.SKILLCAPE_FARMING, ItemID.SKILLCAPE_FARMING_TRIMMED),
	SLAYER_RING("Slayer ring", "Slayer ring", ItemID.SLAYER_RING_ETERNAL, ItemID.SLAYER_RING_8, ItemID.SLAYER_RING_7,
		ItemID.SLAYER_RING_6, ItemID.SLAYER_RING_5, ItemID.SLAYER_RING_4, ItemID.SLAYER_RING_3, ItemID.SLAYER_RING_2, ItemID.SLAYER_RING_1),
	ROYAL_SEED_POD("Royal seed pod", "Royal seed pod", ItemID.MM2_ROYAL_SEED_POD),
	PENDANT_OF_ATES("Pendant of ates", "Pendant of ates", ItemID.PENDANT_OF_ATES),
	DIGSITE_PENDANT("Digsite pendant", "Digsite pendant", ItemID.NECKLACE_OF_DIGSITE_5, ItemID.NECKLACE_OF_DIGSITE_4,
		ItemID.NECKLACE_OF_DIGSITE_3, ItemID.NECKLACE_OF_DIGSITE_2, ItemID.NECKLACE_OF_DIGSITE_1),
	TELEPORT_CRYSTAL("Teleport crystal", "Teleport crystal", ItemID.MOURNING_TELEPORT_CRYSTAL_5, ItemID.MOURNING_TELEPORT_CRYSTAL_4,
		ItemID.MOURNING_TELEPORT_CRYSTAL_3, ItemID.MOURNING_TELEPORT_CRYSTAL_2, ItemID.MOURNING_TELEPORT_CRYSTAL_1),
	ETERNAL_CRYSTAL("Eternal teleport crystal", "Eternal teleport crystal", ItemID.PRIF_TELEPORT_CRYSTAL),
	ARDOUGNE_CLOAK("Ardougne cloak", "Ardougne cloak", ItemID.ARDY_CAPE_ELITE, ItemID.ARDY_CAPE_HARD, ItemID.ARDY_CAPE_MEDIUM),
	ECTOPHIAL("Ectophial", "Ectophial", ItemID.ECTOPHIAL),
	XERICS_TALISMAN("Xeric's talisman", "Xeric's talisman", ItemID.XERIC_TALISMAN),
	STONY_BASALT("Stony basalt", "Stony basalt", ItemID.STRONGHOLD_TELEPORT_BASALT),
	GHOMMALS_HILT("Ghommal's hilt", "Ghommal's hilt", ItemID.INFERNAL_DEFENDER_GHOMMAL_6, ItemID.INFERNAL_DEFENDER_GHOMMAL_6_TROUVER,
		ItemID.INFERNAL_DEFENDER_GHOMMAL_5, ItemID.INFERNAL_DEFENDER_GHOMMAL_5_TROUVER, ItemID.CA_OFFHAND_GRANDMASTER, ItemID.CA_OFFHAND_MASTER, ItemID.CA_OFFHAND_ELITE,
		ItemID.CA_OFFHAND_HARD, ItemID.CA_OFFHAND_MEDIUM, ItemID.CA_OFFHAND_EASY),
	EXPLORERS_RING("Explorer's ring", "Explorer's ring", ItemID.LUMBRIDGE_RING_ELITE, ItemID.LUMBRIDGE_RING_HARD, ItemID.LUMBRIDGE_RING_MEDIUM),
	AMULET_OF_GLORY("Amulet of glory", "Amulet of glory: Draynor", ItemID.AMULET_OF_GLORY_INF, ItemID.AMULET_OF_GLORY_6, ItemID.AMULET_OF_GLORY_5,
		ItemID.AMULET_OF_GLORY_4, ItemID.AMULET_OF_GLORY_3, ItemID.AMULET_OF_GLORY_2, ItemID.AMULET_OF_GLORY_1, ItemID.TRAIL_AMULET_OF_GLORY_6, ItemID.TRAIL_AMULET_OF_GLORY_5,
		ItemID.TRAIL_AMULET_OF_GLORY_4, ItemID.TRAIL_AMULET_OF_GLORY_3, ItemID.TRAIL_AMULET_OF_GLORY_2, ItemID.TRAIL_AMULET_OF_GLORY_1),
	/** To a bank, for training at home. */
	RING_OF_DUELING("Ring of dueling", "Ring of dueling", ItemID.RING_OF_DUELING_8, ItemID.RING_OF_DUELING_7, ItemID.RING_OF_DUELING_6, ItemID.RING_OF_DUELING_5,
		ItemID.RING_OF_DUELING_4, ItemID.RING_OF_DUELING_3, ItemID.RING_OF_DUELING_2, ItemID.RING_OF_DUELING_1),
	ICY_BASALT("Icy basalt", "Icy basalt", ItemID.WEISS_TELEPORT_BASALT),
	HARMONY_TAB("Harmony Island teleport", "Harmony Island tablet", ItemID.TELETAB_HARMONY),
	COLOSSAL_WYRM_SCROLL("Colossal wyrm teleport scroll", "Colossal wyrm teleport scroll", ItemID.TELEPORTSCROLL_COLOSSAL_WYRM);

	private final String label;
	private final String pathName;
	private final int[] items;

	/**
	 * @param pathName how Shortest Path's name for it starts
	 * @param items every version of the item, best first
	 */
	Teleport(String label, String pathName, int... items)
	{
		this.label = label;
		this.pathName = pathName;
		this.items = items;
	}

	/** Whether it's the tab to the player's house, which is gone after one use. */
	static boolean isTab(int item)
	{
		return item == HOUSE_TAB.items[0];
	}

	/** What the player has that goes to their house, or null if there's nothing or a spell does it. */
	static Supply home(Map<Integer, Integer> carried, Map<Integer, Integer> owned, Spells spells)
	{
		if (CONSTRUCTION_CAPE.ownedVersion(carried, Map.of()) == -1 && spells.canCast(HOUSE_TAB))
		{
			return null;
		}
		return owned(carried, owned, CONSTRUCTION_CAPE, HOUSE_TAB);
	}

	/** What the player has that goes to Ardougne, or null without anything. */
	static Supply toArdougne(Map<Integer, Integer> carried, Map<Integer, Integer> owned)
	{
		return owned(carried, owned, ARDOUGNE_CLOAK, ARDOUGNE_TAB);
	}

	/** One of the first of these that the player has, or null. */
	private static Supply owned(Map<Integer, Integer> carried, Map<Integer, Integer> owned, Teleport... teleports)
	{
		return Arrays.stream(teleports).filter(t -> t.ownedVersion(carried, owned) != -1).findFirst().map(t -> new Supply(t.ownedVersion(carried, owned), t.label, 1)).orElse(null);
	}

	/** A ring that goes next to a bank: the one that's on the player already, or else one of dueling since that's cheap. Null without any. */
	static Supply toBank(Map<Integer, Integer> carried, Map<Integer, Integer> owned)
	{
		return RING_OF_WEALTH.ownedVersion(carried, Map.of()) != -1 ? owned(carried, owned, RING_OF_WEALTH) : owned(carried, owned, RING_OF_DUELING, RING_OF_WEALTH);
	}

	/** The items for a route, from the names Shortest Path gives its steps. */
	static Set<Integer> itemsFor(Collection<String> travel)
	{
		Set<Integer> ids = new HashSet<>();
		for (Teleport teleport : values())
		{
			if (travel.stream().anyMatch(t -> t.startsWith(teleport.pathName)))
			{
				teleport.addItems(ids);
			}
		}
		return ids;
	}

	/**
	 * Whether an item is what a step of the route uses, going by its name. For teleports that are never packed but are
	 * used when the player has one, such as an amulet of glory: "Amulet of glory(4)" is for "Amulet of glory: Draynor Village".
	 */
	static boolean isFor(String item, Collection<String> travel)
	{
		String name = item == null ? "" : plain(item).replace(" eternal ", " ").replace("ardougne max cape", "ardougne cloak").replace(" max cape", " cape");
		// A spell has the same name as its tab, but with a capital: "Varrock Teleport". The tab is "Varrock tablet".
		return name.length() > 2 && travel.stream().map(t -> t.split(": ")[0]).filter(t -> !t.endsWith(" Teleport") && !t.matches("Teleport to House( \\(\\w+\\))?"))
			.map(t -> plain(t).replace(" tablet", " teleport")).anyMatch(t -> name.equals(t) || name.startsWith(t + " ") || name.endsWith(" " + t));
	}

	/** Without charges or the like behind it. */
	private static String plain(String name)
	{
		return name.replaceFirst(" ?\\([^)]*\\)$", "").toLowerCase(Locale.ENGLISH);
	}

	static Set<Integer> allItems()
	{
		Set<Integer> ids = new HashSet<>();
		for (Teleport teleport : values())
		{
			teleport.addItems(ids);
		}
		return ids;
	}

	private int ownedVersion(Map<Integer, Integer> carried, Map<Integer, Integer> owned)
	{
		for (Map<Integer, Integer> where : List.of(carried, owned))
		{
			for (int item : items)
			{
				if (where.getOrDefault(item, 0) > 0)
				{
					return item;
				}
			}
		}
		return -1;
	}

	private void addItems(Set<Integer> ids)
	{
		for (int item : items)
		{
			ids.add(item);
		}
	}
}
