package com.keida.naspsailing;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.ItemID;

/** Tabs, jewellery and other things that teleport, by what Shortest Path calls them. */
enum Teleport
{
	CONSTRUCTION_CAPE("Construction cape", ItemID.SKILLCAPE_CONSTRUCTION, ItemID.SKILLCAPE_CONSTRUCTION_TRIMMED),
	HOUSE_TAB("Teleport to House tablet", ItemID.POH_TABLET_TELEPORTTOHOUSE),
	VARROCK_TAB("Varrock tablet", ItemID.POH_TABLET_VARROCKTELEPORT),
	LUMBRIDGE_TAB("Lumbridge tablet", ItemID.POH_TABLET_LUMBRIDGETELEPORT),
	FALADOR_TAB("Falador tablet", ItemID.POH_TABLET_FALADORTELEPORT),
	TAVERLEY_TAB("Taverley tablet", ItemID.NZONE_TELETAB_TAVERLEY),
	BRIMHAVEN_TAB("Brimhaven tablet", ItemID.NZONE_TELETAB_BRIMHAVEN),
	CATHERBY_TAB("Catherby tablet", ItemID.LUNAR_TABLET_CATHERBY_TELEPORT),
	CAMELOT_TAB("Camelot tablet", ItemID.POH_TABLET_CAMELOTTELEPORT),
	ARDOUGNE_TAB("Ardougne tablet", ItemID.POH_TABLET_ARDOUGNETELEPORT),
	KOUREND_TAB("Kourend Castle tablet", ItemID.POH_TABLET_KOURENDTELEPORT),
	CIVITAS_TAB("Civitas illa Fortis tablet", ItemID.POH_TABLET_FORTISTELEPORT),
	TROLLHEIM_TAB("Trollheim tablet", ItemID.NZONE_TELETAB_TROLLHEIM),
	TAI_BWO_SCROLL("Tai bwo wannai teleport", ItemID.TELEPORTSCROLL_TAIBWO),

	RING_OF_WEALTH("Ring of wealth", ItemID.RING_OF_WEALTH_5, ItemID.RING_OF_WEALTH_4,
		ItemID.RING_OF_WEALTH_3, ItemID.RING_OF_WEALTH_2, ItemID.RING_OF_WEALTH_1, ItemID.RING_OF_WEALTH_I5, ItemID.RING_OF_WEALTH_I4,
		ItemID.RING_OF_WEALTH_I3, ItemID.RING_OF_WEALTH_I2, ItemID.RING_OF_WEALTH_I1),
	SKILLS_NECKLACE("Skills necklace", ItemID.JEWL_NECKLACE_OF_SKILLS_6, ItemID.JEWL_NECKLACE_OF_SKILLS_5,
		ItemID.JEWL_NECKLACE_OF_SKILLS_4, ItemID.JEWL_NECKLACE_OF_SKILLS_3, ItemID.JEWL_NECKLACE_OF_SKILLS_2, ItemID.JEWL_NECKLACE_OF_SKILLS_1),
	NECKLACE_OF_PASSAGE("Necklace of passage", ItemID.NECKLACE_OF_PASSAGE_5, ItemID.NECKLACE_OF_PASSAGE_4,
		ItemID.NECKLACE_OF_PASSAGE_3, ItemID.NECKLACE_OF_PASSAGE_2, ItemID.NECKLACE_OF_PASSAGE_1),

	// Only worth packing if already owned: these have to be earned, or a location on them has to be unlocked first.
	FARMING_CAPE("Farming cape", ItemID.SKILLCAPE_FARMING, ItemID.SKILLCAPE_FARMING_TRIMMED),
	SLAYER_RING("Slayer ring", ItemID.SLAYER_RING_ETERNAL, ItemID.SLAYER_RING_8, ItemID.SLAYER_RING_7,
		ItemID.SLAYER_RING_6, ItemID.SLAYER_RING_5, ItemID.SLAYER_RING_4, ItemID.SLAYER_RING_3, ItemID.SLAYER_RING_2, ItemID.SLAYER_RING_1),
	ROYAL_SEED_POD("Royal seed pod", ItemID.MM2_ROYAL_SEED_POD),
	PENDANT_OF_ATES("Pendant of ates", ItemID.PENDANT_OF_ATES),
	DIGSITE_PENDANT("Digsite pendant", ItemID.NECKLACE_OF_DIGSITE_5, ItemID.NECKLACE_OF_DIGSITE_4,
		ItemID.NECKLACE_OF_DIGSITE_3, ItemID.NECKLACE_OF_DIGSITE_2, ItemID.NECKLACE_OF_DIGSITE_1),
	TELEPORT_CRYSTAL("Teleport crystal", ItemID.MOURNING_TELEPORT_CRYSTAL_5, ItemID.MOURNING_TELEPORT_CRYSTAL_4,
		ItemID.MOURNING_TELEPORT_CRYSTAL_3, ItemID.MOURNING_TELEPORT_CRYSTAL_2, ItemID.MOURNING_TELEPORT_CRYSTAL_1),
	ETERNAL_CRYSTAL("Eternal teleport crystal", ItemID.PRIF_TELEPORT_CRYSTAL),
	ARDOUGNE_CLOAK("Ardougne cloak", ItemID.ARDY_CAPE_ELITE, ItemID.ARDY_CAPE_HARD, ItemID.ARDY_CAPE_MEDIUM),
	ECTOPHIAL("Ectophial", ItemID.ECTOPHIAL),
	XERICS_TALISMAN("Xeric's talisman", ItemID.XERIC_TALISMAN),
	STONY_BASALT("Stony basalt", ItemID.STRONGHOLD_TELEPORT_BASALT),
	GHOMMALS_HILT("Ghommal's hilt", ItemID.INFERNAL_DEFENDER_GHOMMAL_6, ItemID.INFERNAL_DEFENDER_GHOMMAL_6_TROUVER,
		ItemID.INFERNAL_DEFENDER_GHOMMAL_5, ItemID.INFERNAL_DEFENDER_GHOMMAL_5_TROUVER, ItemID.CA_OFFHAND_GRANDMASTER, ItemID.CA_OFFHAND_MASTER, ItemID.CA_OFFHAND_ELITE,
		ItemID.CA_OFFHAND_HARD, ItemID.CA_OFFHAND_MEDIUM, ItemID.CA_OFFHAND_EASY),
	/** The first one doesn't go anywhere useful. */
	EXPLORERS_RING("Explorer's ring", ItemID.LUMBRIDGE_RING_ELITE, ItemID.LUMBRIDGE_RING_HARD, ItemID.LUMBRIDGE_RING_MEDIUM),
	/** To Draynor, which is closer to the farm south of Falador than the park is. */
	AMULET_OF_GLORY("Amulet of glory: Draynor", ItemID.AMULET_OF_GLORY_INF, ItemID.AMULET_OF_GLORY_6, ItemID.AMULET_OF_GLORY_5,
		ItemID.AMULET_OF_GLORY_4, ItemID.AMULET_OF_GLORY_3, ItemID.AMULET_OF_GLORY_2, ItemID.AMULET_OF_GLORY_1, ItemID.TRAIL_AMULET_OF_GLORY_6, ItemID.TRAIL_AMULET_OF_GLORY_5,
		ItemID.TRAIL_AMULET_OF_GLORY_4, ItemID.TRAIL_AMULET_OF_GLORY_3, ItemID.TRAIL_AMULET_OF_GLORY_2, ItemID.TRAIL_AMULET_OF_GLORY_1),
	/** To a bank, for training at home. */
	RING_OF_DUELING("Ring of dueling", ItemID.RING_OF_DUELING_8, ItemID.RING_OF_DUELING_7, ItemID.RING_OF_DUELING_6, ItemID.RING_OF_DUELING_5,
		ItemID.RING_OF_DUELING_4, ItemID.RING_OF_DUELING_3, ItemID.RING_OF_DUELING_2, ItemID.RING_OF_DUELING_1),
	ICY_BASALT("Icy basalt", ItemID.WEISS_TELEPORT_BASALT),
	HARMONY_TAB("Harmony Island tablet", ItemID.TELETAB_HARMONY),
	COLOSSAL_WYRM_SCROLL("Colossal wyrm teleport scroll", ItemID.TELEPORTSCROLL_COLOSSAL_WYRM);

	/** What goes near a dock, closest first, by how far it is on foot from there. */
	private static final Map<String, List<Teleport>> DOCKS = Map.ofEntries(
		Map.entry("Port Sarim", List.of(EXPLORERS_RING, SKILLS_NECKLACE, AMULET_OF_GLORY, FALADOR_TAB)),
		Map.entry("Rimmington", List.of(SKILLS_NECKLACE, EXPLORERS_RING, FALADOR_TAB)),
		Map.entry("Musa Point", List.of(AMULET_OF_GLORY)),
		// There's a boat from Ardougne.
		Map.entry("Brimhaven", List.of(BRIMHAVEN_TAB, ARDOUGNE_TAB, AMULET_OF_GLORY)),
		Map.entry("Catherby", List.of(CATHERBY_TAB, CAMELOT_TAB)),
		Map.entry("Rellekka", List.of(CAMELOT_TAB)),
		Map.entry("Ardougne", List.of(ARDOUGNE_TAB, ARDOUGNE_CLOAK)),
		Map.entry("Witchaven", List.of(ARDOUGNE_TAB, ARDOUGNE_CLOAK)),
		Map.entry("Port Khazard", List.of(ARDOUGNE_CLOAK, ARDOUGNE_TAB)),
		Map.entry("Hosidius", List.of(SKILLS_NECKLACE, XERICS_TALISMAN)),
		Map.entry("Land's End", List.of(XERICS_TALISMAN, SKILLS_NECKLACE)),
		Map.entry("Port Piscarilius", List.of(XERICS_TALISMAN, KOUREND_TAB)),
		Map.entry("Civitas illa Fortis", List.of(CIVITAS_TAB)),
		Map.entry("Sunset Coast", List.of(CIVITAS_TAB)),
		Map.entry("Aldarin", List.of(CIVITAS_TAB)),
		Map.entry("Prifddinas", List.of(ETERNAL_CRYSTAL, TELEPORT_CRYSTAL)));
	/** Cheap, and anyone can use these. */
	private static final Set<Teleport> WORTH_BUYING = Set.of(CAMELOT_TAB, FALADOR_TAB);

	private final String pathName;
	private final int[] items;

	/** @param pathName how Shortest Path's name for it starts @param items every version of the item */
	Teleport(String pathName, int... items)
	{
		this.pathName = pathName;
		this.items = items;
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

	/**
	 * What to bring to get near a dock: something the player owns, or else a tab to buy. -1 if there's nothing, or if they have something with them.
	 *
	 * @param buying whether they're buying things anyway
	 */
	static int toDock(String dock, Set<Integer> carried, Set<Integer> banked, boolean buying)
	{
		List<Teleport> near = DOCKS.getOrDefault(dock, List.of());
		if (near.stream().flatMapToInt(t -> Arrays.stream(t.items)).anyMatch(carried::contains))
		{
			return -1;
		}
		return near.stream().flatMapToInt(t -> Arrays.stream(t.items)).filter(banked::contains).findFirst()
			.orElse(buying ? near.stream().filter(WORTH_BUYING::contains).mapToInt(t -> t.items[0]).findFirst().orElse(-1) : -1);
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

	private void addItems(Set<Integer> ids)
	{
		for (int item : items)
		{
			ids.add(item);
		}
	}
}
