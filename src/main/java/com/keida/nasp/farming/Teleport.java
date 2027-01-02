package com.keida.nasp.farming;

import com.keida.nasp.core.Account;
import com.keida.nasp.core.Need;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.runelite.api.Quest;
import net.runelite.api.gameval.ItemID;

/**
 * Tabs, scrolls and jewellery that land near the patches, closest first. They only decide what to pack:
 * Shortest Path still picks the way from whatever is carried. Names and landing spots were checked against
 * its data (BSD 2-Clause).
 */
public enum Teleport
{
	CONSTRUCTION_CAPE("Construction cape", "Construction cape", false, null, ItemID.SKILLCAPE_CONSTRUCTION, ItemID.SKILLCAPE_CONSTRUCTION_TRIMMED),
	HOUSE_TAB("Teleport to house", "Teleport to House tablet", true, null, ItemID.POH_TABLET_TELEPORTTOHOUSE),
	VARROCK_TAB("Varrock teleport", "Varrock tablet", true, null, ItemID.POH_TABLET_VARROCKTELEPORT),
	LUMBRIDGE_TAB("Lumbridge teleport", "Lumbridge tablet", true, null, ItemID.POH_TABLET_LUMBRIDGETELEPORT),
	FALADOR_TAB("Falador teleport", "Falador tablet", true, null, ItemID.POH_TABLET_FALADORTELEPORT),
	TAVERLEY_TAB("Taverley teleport", "Taverley tablet", true, null, ItemID.NZONE_TELETAB_TAVERLEY),
	BRIMHAVEN_TAB("Brimhaven teleport", "Brimhaven tablet", true, null, ItemID.NZONE_TELETAB_BRIMHAVEN),
	CATHERBY_TAB("Catherby teleport", "Catherby tablet", true, null, ItemID.LUNAR_TABLET_CATHERBY_TELEPORT),
	CAMELOT_TAB("Camelot teleport", "Camelot tablet", true, null, ItemID.POH_TABLET_CAMELOTTELEPORT),
	ARDOUGNE_TAB("Ardougne teleport", "Ardougne tablet", true, Quest.PLAGUE_CITY, ItemID.POH_TABLET_ARDOUGNETELEPORT),
	KOUREND_TAB("Kourend castle teleport", "Kourend Castle tablet", true, Quest.CLIENT_OF_KOUREND, ItemID.POH_TABLET_KOURENDTELEPORT),
	CIVITAS_TAB("Civitas illa Fortis teleport", "Civitas illa Fortis tablet", true, Quest.TWILIGHTS_PROMISE,
		ItemID.POH_TABLET_FORTISTELEPORT),
	TROLLHEIM_TAB("Trollheim teleport", "Trollheim tablet", true, null, ItemID.NZONE_TELETAB_TROLLHEIM),
	TAI_BWO_SCROLL("Tai bwo wannai teleport", "Tai bwo wannai teleport", true, Quest.TAI_BWO_WANNAI_TRIO, ItemID.TELEPORTSCROLL_TAIBWO),

	RING_OF_WEALTH("Ring of wealth", "Ring of wealth", true, null, ItemID.RING_OF_WEALTH_5, ItemID.RING_OF_WEALTH_4,
		ItemID.RING_OF_WEALTH_3, ItemID.RING_OF_WEALTH_2, ItemID.RING_OF_WEALTH_1, ItemID.RING_OF_WEALTH_I5, ItemID.RING_OF_WEALTH_I4,
		ItemID.RING_OF_WEALTH_I3, ItemID.RING_OF_WEALTH_I2, ItemID.RING_OF_WEALTH_I1),
	SKILLS_NECKLACE("Skills necklace", "Skills necklace", true, null, ItemID.JEWL_NECKLACE_OF_SKILLS_6, ItemID.JEWL_NECKLACE_OF_SKILLS_5,
		ItemID.JEWL_NECKLACE_OF_SKILLS_4, ItemID.JEWL_NECKLACE_OF_SKILLS_3, ItemID.JEWL_NECKLACE_OF_SKILLS_2, ItemID.JEWL_NECKLACE_OF_SKILLS_1),
	NECKLACE_OF_PASSAGE("Necklace of passage", "Necklace of passage", true, null, ItemID.NECKLACE_OF_PASSAGE_5, ItemID.NECKLACE_OF_PASSAGE_4,
		ItemID.NECKLACE_OF_PASSAGE_3, ItemID.NECKLACE_OF_PASSAGE_2, ItemID.NECKLACE_OF_PASSAGE_1),

	// Only worth packing if already owned: these have to be earned, or a location on them has to be unlocked first.
	FARMING_CAPE("Farming cape", "Farming cape", false, null, ItemID.SKILLCAPE_FARMING, ItemID.SKILLCAPE_FARMING_TRIMMED),
	SLAYER_RING("Slayer ring", "Slayer ring", false, null, ItemID.SLAYER_RING_ETERNAL, ItemID.SLAYER_RING_8, ItemID.SLAYER_RING_7,
		ItemID.SLAYER_RING_6, ItemID.SLAYER_RING_5, ItemID.SLAYER_RING_4, ItemID.SLAYER_RING_3, ItemID.SLAYER_RING_2, ItemID.SLAYER_RING_1),
	ROYAL_SEED_POD("Royal seed pod", "Royal seed pod", false, null, ItemID.MM2_ROYAL_SEED_POD),
	PENDANT_OF_ATES("Pendant of ates", "Pendant of ates", false, null, ItemID.PENDANT_OF_ATES),
	DIGSITE_PENDANT("Digsite pendant", "Digsite pendant", false, null, ItemID.NECKLACE_OF_DIGSITE_5, ItemID.NECKLACE_OF_DIGSITE_4,
		ItemID.NECKLACE_OF_DIGSITE_3, ItemID.NECKLACE_OF_DIGSITE_2, ItemID.NECKLACE_OF_DIGSITE_1),
	TELEPORT_CRYSTAL("Teleport crystal", "Teleport crystal", false, null, ItemID.MOURNING_TELEPORT_CRYSTAL_5, ItemID.MOURNING_TELEPORT_CRYSTAL_4,
		ItemID.MOURNING_TELEPORT_CRYSTAL_3, ItemID.MOURNING_TELEPORT_CRYSTAL_2, ItemID.MOURNING_TELEPORT_CRYSTAL_1),
	ETERNAL_CRYSTAL("Eternal teleport crystal", "Eternal teleport crystal", false, null, ItemID.PRIF_TELEPORT_CRYSTAL),
	ARDOUGNE_CLOAK("Ardougne cloak", "Ardougne cloak", false, null, ItemID.ARDY_CAPE_ELITE, ItemID.ARDY_CAPE_HARD, ItemID.ARDY_CAPE_MEDIUM),
	ECTOPHIAL("Ectophial", "Ectophial", false, null, ItemID.ECTOPHIAL),
	XERICS_TALISMAN("Xeric's talisman", "Xeric's talisman", false, null, ItemID.XERIC_TALISMAN),
	STONY_BASALT("Stony basalt", "Stony basalt", false, null, ItemID.STRONGHOLD_TELEPORT_BASALT),
	GHOMMALS_HILT("Ghommal's hilt", "Ghommal's hilt", false, null, ItemID.INFERNAL_DEFENDER_GHOMMAL_6, ItemID.INFERNAL_DEFENDER_GHOMMAL_6_TROUVER,
		ItemID.INFERNAL_DEFENDER_GHOMMAL_5, ItemID.INFERNAL_DEFENDER_GHOMMAL_5_TROUVER, ItemID.CA_OFFHAND_GRANDMASTER, ItemID.CA_OFFHAND_MASTER, ItemID.CA_OFFHAND_ELITE,
		ItemID.CA_OFFHAND_HARD, ItemID.CA_OFFHAND_MEDIUM, ItemID.CA_OFFHAND_EASY),
	/** The first one doesn't go anywhere useful. */
	EXPLORERS_RING("Explorer's ring", "Explorer's ring", false, null, ItemID.LUMBRIDGE_RING_ELITE, ItemID.LUMBRIDGE_RING_HARD, ItemID.LUMBRIDGE_RING_MEDIUM),
	/** To Draynor, which is closer to the farm south of Falador than the park is. */
	AMULET_OF_GLORY("Amulet of glory", "Amulet of glory: Draynor", false, null, ItemID.AMULET_OF_GLORY_INF, ItemID.AMULET_OF_GLORY_6, ItemID.AMULET_OF_GLORY_5,
		ItemID.AMULET_OF_GLORY_4, ItemID.AMULET_OF_GLORY_3, ItemID.AMULET_OF_GLORY_2, ItemID.AMULET_OF_GLORY_1, ItemID.TRAIL_AMULET_OF_GLORY_6, ItemID.TRAIL_AMULET_OF_GLORY_5,
		ItemID.TRAIL_AMULET_OF_GLORY_4, ItemID.TRAIL_AMULET_OF_GLORY_3, ItemID.TRAIL_AMULET_OF_GLORY_2, ItemID.TRAIL_AMULET_OF_GLORY_1),
	/** To a bank, for training at home. */
	RING_OF_DUELING("Ring of dueling", "Ring of dueling", false, null, ItemID.RING_OF_DUELING_8, ItemID.RING_OF_DUELING_7, ItemID.RING_OF_DUELING_6, ItemID.RING_OF_DUELING_5,
		ItemID.RING_OF_DUELING_4, ItemID.RING_OF_DUELING_3, ItemID.RING_OF_DUELING_2, ItemID.RING_OF_DUELING_1),
	ICY_BASALT("Icy basalt", "Icy basalt", false, null, ItemID.WEISS_TELEPORT_BASALT),
	HARMONY_TAB("Harmony Island teleport", "Harmony Island tablet", false, null, ItemID.TELETAB_HARMONY),
	COLOSSAL_WYRM_SCROLL("Colossal wyrm teleport scroll", "Colossal wyrm teleport scroll", false, null, ItemID.TELEPORTSCROLL_COLOSSAL_WYRM);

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

	private static final Map<String, Teleport[]> NEAR = new LinkedHashMap<>();

	static
	{
		NEAR.put("Farming Guild", new Teleport[]{FARMING_CAPE, SKILLS_NECKLACE});
		NEAR.put("Varrock", new Teleport[]{VARROCK_TAB});
		NEAR.put("Lumbridge", new Teleport[]{LUMBRIDGE_TAB});
		NEAR.put("Falador", new Teleport[]{RING_OF_WEALTH, FALADOR_TAB});
		NEAR.put("Taverley", new Teleport[]{TAVERLEY_TAB, FALADOR_TAB});
		NEAR.put("Gnome Stronghold", new Teleport[]{SLAYER_RING, ROYAL_SEED_POD, NECKLACE_OF_PASSAGE});
		NEAR.put("Nemus Retreat", new Teleport[]{PENDANT_OF_ATES, CIVITAS_TAB});
		NEAR.put("Kastori", new Teleport[]{PENDANT_OF_ATES, CIVITAS_TAB});
		NEAR.put("Locus Oasis", new Teleport[]{COLOSSAL_WYRM_SCROLL, CIVITAS_TAB});
		NEAR.put("Catherby", new Teleport[]{CATHERBY_TAB, CAMELOT_TAB});
		// There's a boat from Ardougne. A Brimhaven tab can't be bought.
		NEAR.put("Brimhaven", new Teleport[]{BRIMHAVEN_TAB, ARDOUGNE_TAB});
		NEAR.put("Lletya", new Teleport[]{ETERNAL_CRYSTAL, TELEPORT_CRYSTAL});
		// The barge to it is a run east of Varrock.
		NEAR.put("Fossil Island", new Teleport[]{DIGSITE_PENDANT, VARROCK_TAB});
		NEAR.put("Ardougne", new Teleport[]{ARDOUGNE_CLOAK, ARDOUGNE_TAB});
		NEAR.put("Morytania", new Teleport[]{ECTOPHIAL});
		NEAR.put("Hosidius", new Teleport[]{XERICS_TALISMAN, KOUREND_TAB});
		NEAR.put("Civitas illa Fortis", new Teleport[]{CIVITAS_TAB});
		NEAR.put("Troll Stronghold", new Teleport[]{STONY_BASALT, GHOMMALS_HILT, TROLLHEIM_TAB});
		NEAR.put("Weiss", new Teleport[]{ICY_BASALT});
		NEAR.put("Harmony Island", new Teleport[]{HARMONY_TAB});
		NEAR.put("Tai Bwo Wannai", new Teleport[]{TAI_BWO_SCROLL, BRIMHAVEN_TAB, ARDOUGNE_TAB});
	}

	/** In the same area as the park, but these only go to this one. */
	private static final String CABBAGES = "Falador farm";
	private static final List<Teleport> TO_CABBAGES = List.of(EXPLORERS_RING, AMULET_OF_GLORY);
	/** What the way from the ring's spot in the park goes by. */
	private static final Set<String> TOWN = Set.of("Falador", "Taverley");
	/** Places a short run apart, so going from one to the other doesn't take a teleport. */
	private static final Map<String, String> NEXT_DOOR = Map.of("Falador", "Taverley", "Taverley", "Falador", CABBAGES, "Falador",
		"Brimhaven", "Tai Bwo Wannai", "Tai Bwo Wannai", "Brimhaven");
	/** The one of each pair that has the teleports, so the other is run to from there. */
	private static final Set<String> RUN_TO = Set.of("Taverley", "Tai Bwo Wannai");

	/** Where to take a spirit tree to, by where the player is. */
	private static final Map<String, String> SPIRIT_TREES = Map.of("Grand Exchange", "Gnome Stronghold", "Gnome Stronghold", "Tree Gnome Village",
		"Tree Gnome Village", "Gnome Stronghold");

	/** What also goes near a place, so if it's coming along anyway it saves bringing something else. The ring goes to a spirit tree. */
	private static final Map<String, Teleport> ALSO = Map.of("Ardougne", SKILLS_NECKLACE, "Hosidius", SKILLS_NECKLACE, "Gnome Stronghold", RING_OF_WEALTH);

	private final String label;
	private final String pathName;
	private final boolean buy;
	private final Quest quest;
	private final int[] items;

	/**
	 * @param pathName how Shortest Path's name for it starts
	 * @param buy whether to suggest buying it
	 * @param quest needed to use it, or null
	 * @param items every version of the item, best first
	 */
	Teleport(String label, String pathName, boolean buy, Quest quest, int... items)
	{
		this.label = label;
		this.pathName = pathName;
		this.buy = buy;
		this.quest = quest;
		this.items = items;
	}

	/** Without a house to go through or spells to cast. */
	public static List<Supply> pack(Collection<Slot> patches, Account account, Map<Integer, Integer> carried, Map<Integer, Integer> owned,
		IntPredicate canBuy)
	{
		return pack(patches, account, carried, owned, canBuy, House.NONE, Spells.none());
	}

	/** The place a patch is at by the name used here, or null if there's no teleport to it. */
	private static String placeOf(Slot patch)
	{
		// The guildmaster goes by her own name.
		return patch.getKind().equals(CropPack.CONTRACT) ? "Farming Guild" : NEAR.keySet().stream().filter(patch.getPlace()::startsWith).findFirst().orElse(null);
	}

	/** The name of the area a patch is in, the same for all of the ones on Fossil Island. */
	public static String areaOf(Slot patch)
	{
		return placeOf(patch) == null ? patch.getPlace() : placeOf(patch);
	}

	/** The same, but the farm south of Falador is an area of its own for who has something that goes there. */
	public static String areaOf(Slot patch, Map<Integer, Integer> carried)
	{
		return patch.getPlace().equals(CABBAGES) && toCabbages(carried, Map.of()) != null ? CABBAGES : areaOf(patch);
	}

	/**
	 * The stops to finish before teleporting away: the ones in this area, or else the ones in the area next door.
	 * What's quickest to reach from here is often a teleport away, and coming back for these would take another.
	 */
	public static List<Slot> nearby(Collection<Slot> left, String area, Map<Integer, Integer> carried)
	{
		List<Slot> here = left.stream().filter(s -> areaOf(s, carried).equals(area)).collect(Collectors.toList());
		return here.isEmpty() ? left.stream().filter(s -> areaOf(s).equals(NEXT_DOOR.get(area))).collect(Collectors.toList()) : here;
	}

	/**
	 * With a teleport of its own, the farm south of Falador goes before the park. From there a ring or tab goes to the park, and
	 * Taverley is on the other side of that, so there's no running back and forth. Taverley waits too, since the way there is
	 * through the park.
	 *
	 * @param area where the player is, since the park and Taverley come first for who's already at one of them
	 */
	public static List<Slot> farmFirst(List<Slot> left, String area, Map<Integer, Integer> carried)
	{
		if (left.stream().noneMatch(s -> areaOf(s, carried).equals(CABBAGES)))
		{
			return left;
		}
		boolean there = TOWN.contains(area) && left.stream().anyMatch(s -> TOWN.contains(areaOf(s, carried)));
		return left.stream().filter(s -> !(there ? Set.of(CABBAGES) : TOWN).contains(areaOf(s, carried))).collect(Collectors.toList());
	}

	/** What the player has that goes near the farm, or null. */
	private static Supply toCabbages(Map<Integer, Integer> carried, Map<Integer, Integer> owned)
	{
		return TO_CABBAGES.stream().filter(t -> t.ownedVersion(carried, owned) != -1).findFirst().map(t -> new Supply(t.ownedVersion(carried, owned), t.label, 1)).orElse(null);
	}

	/**
	 * The patches to do next by spirit tree: the Gnome Stronghold's from the Grand Exchange, since coming back for that tree takes
	 * another teleport, and from there the one at the Tree Gnome Village, which no teleport goes near. Or the other way around.
	 */
	public static List<Slot> bySpiritTree(Collection<Slot> left, String from, Account account)
	{
		String to = SPIRIT_TREES.get(from);
		return left.stream().filter(s -> areaOf(s).equals(to) && hasSpiritTrees(account)).collect(Collectors.toList());
	}

	/** Puts patches that are close to each other, or that share a teleport, side by side. */
	public static List<Slot> inOrder(Collection<Slot> patches)
	{
		List<String> places = new ArrayList<>(NEAR.keySet());
		List<Slot> ordered = new ArrayList<>(patches);
		// Nothing goes near the village except the spirit tree from the stronghold.
		ordered.sort(Comparator.<Slot>comparingInt(p -> p.getPlace().equals("Tree Gnome Village") ? places.indexOf("Gnome Stronghold")
			: placeOf(p) == null ? places.size() : places.indexOf(placeOf(p))).thenComparing(p -> placeOf(p) == null));
		return ordered;
	}

	/**
	 * What to bring to get to these patches: for each place the closest teleport already owned, or failing that
	 * the closest one that can be bought. Places the player's house goes to only take a teleport to the house, and a place
	 * that's a short run from another one on the list only gets a teleport of its own if there's one lying around.
	 *
	 * @param carried inventory and worn items, so what's on hand is used before what's in the bank
	 * @param canBuy whether an item can be bought by this player
	 * @param spells what can be cast in place of a tab
	 */
	public static List<Supply> pack(Collection<Slot> patches, Account account, Map<Integer, Integer> carried, Map<Integer, Integer> owned,
		IntPredicate canBuy, House house, Spells spells)
	{
		Set<String> places = new LinkedHashSet<>();
		Map<Integer, Supply> packed = new LinkedHashMap<>();
		Map<String, Supply> chosen = new LinkedHashMap<>();
		Supply toFarm = toCabbages(carried, owned);
		for (Slot patch : patches)
		{
			if (toFarm != null && patch.getPlace().equals(CABBAGES))
			{
				packed.put(toFarm.getItemId(), toFarm);
			}
			else if (placeOf(patch) != null)
			{
				places.add(placeOf(patch));
			}
		}

		int cape = CONSTRUCTION_CAPE.ownedVersion(carried, owned);
		int tab = HOUSE_TAB.items[0];
		boolean cheap = canBuy.test(tab);
		int homeward = cape != -1 || cheap ? Integer.MAX_VALUE : owned.getOrDefault(tab, 0);
		// A cape that's there already is as good as a spell.
		boolean homeSpell = CONSTRUCTION_CAPE.ownedVersion(carried, Map.of()) == -1;
		int visits = 0;
		for (String place : places)
		{
			String neighbour = RUN_TO.contains(place) && places.contains(NEXT_DOOR.get(place)) ? NEXT_DOOR.get(place) : null;
			boolean housed = neighbour == null && house.goesTo(place);
			if (housed && homeSpell && spells.cast(HOUSE_TAB))
			{
				continue;
			}
			if (housed && visits < homeward)
			{
				visits++;
				continue;
			}
			Supply found = null;
			boolean cast = false;
			housed = false;
			for (Teleport teleport : NEAR.get(place))
			{
				if (neighbour != null && Arrays.asList(NEAR.get(neighbour)).contains(teleport))
				{
					continue;
				}
				if (teleport.isUsable(account) && spells.cast(teleport))
				{
					cast = true;
					break;
				}
				if (visits < homeward && (teleport == CIVITAS_TAB && house.goesToCivitas() || teleport == VARROCK_TAB && house.goesTo("Varrock")
					|| teleport == ARDOUGNE_TAB && house.goesTo("Ardougne")))
				{
					housed = true;
					break;
				}
				int item = teleport.isUsable(account) ? teleport.ownedVersion(carried, owned) : -1;
				if (item != -1)
				{
					found = new Supply(item, teleport.label, 1);
					break;
				}
				if (found == null && neighbour == null && teleport.buy && teleport.isUsable(account) && canBuy.test(teleport.items[0]))
				{
					found = new Supply(teleport.items[0], teleport.label, 1);
				}
			}
			if (housed)
			{
				visits++;
				continue;
			}
			if (cast || found == null || (place.equals("Gnome Stronghold") && hasSpiritTrees(account) && !owned.containsKey(found.getItemId())))
			{
				continue;
			}
			chosen.put(place, found);
		}
		if (places.contains("Falador") && (chosen.containsKey("Falador") || house.goesTo("Falador") || spells.canCast(FALADOR_TAB)))
		{
			// Hardly quicker than running there from the park, and it takes up a slot.
			chosen.remove("Taverley");
		}
		share(chosen, account, carried, owned);
		for (Supply found : chosen.values())
		{
			// One tab per place, but a single piece of jewellery or cape covers every place it goes to.
			boolean single = teleportFor(found.getItemId()).items.length > 1 || !teleportFor(found.getItemId()).buy;
			packed.merge(found.getItemId(), found,
				(a, b) -> single ? a : new Supply(a.getItemId(), a.getName(), a.getQuantity() + b.getQuantity()));
		}
		List<Supply> all = new ArrayList<>(packed.values());
		if (visits > 0)
		{
			all.add(0, cape != -1 ? new Supply(cape, CONSTRUCTION_CAPE.label, 1) : new Supply(tab, HOUSE_TAB.label, visits));
		}
		return all;
	}

	/** Whether it's gone after one use. */
	public static boolean isTab(int item)
	{
		return Arrays.stream(values()).anyMatch(t -> t.buy && t.items.length == 1 && t.items[0] == item);
	}

	/** What goes to the player's house, or null if a spell does or if they have nothing for it and can't buy it. @param times how often */
	public static Supply home(int times, Map<Integer, Integer> carried, Map<Integer, Integer> owned, IntPredicate canBuy, Spells spells)
	{
		while (times > 0 && CONSTRUCTION_CAPE.ownedVersion(carried, Map.of()) == -1 && spells.cast(HOUSE_TAB))
		{
			times--;
		}
		int cape = CONSTRUCTION_CAPE.ownedVersion(carried, owned);
		int tab = HOUSE_TAB.items[0];
		int count = canBuy.test(tab) ? times : Math.min(times, owned.getOrDefault(tab, 0));
		return times <= 0 || (cape == -1 && count <= 0) ? null : cape != -1 ? new Supply(cape, CONSTRUCTION_CAPE.label, 1) : new Supply(tab, HOUSE_TAB.label, count);
	}

	/** The player's ring of wealth, which goes to the Grand Exchange, or null without one. */
	public static Supply toExchange(Map<Integer, Integer> carried, Map<Integer, Integer> owned)
	{
		int ring = RING_OF_WEALTH.ownedVersion(carried, owned);
		return ring == -1 ? null : new Supply(ring, RING_OF_WEALTH.label, 1);
	}

	/** A ring that goes next to a bank: the one that's on the player already, or else one of dueling since that's cheap. Null without any. */
	public static Supply toBank(Map<Integer, Integer> carried, Map<Integer, Integer> owned)
	{
		Supply exchange = toExchange(carried, owned);
		int ring = RING_OF_DUELING.ownedVersion(carried, owned);
		return ring == -1 || exchange != null && carried.containsKey(exchange.getItemId()) ? exchange : new Supply(ring, RING_OF_DUELING.label, 1);
	}

	/** Uses the charges of what's coming along anyway for other places it goes near, in place of something that would only take up a slot. */
	private static void share(Map<String, Supply> chosen, Account account, Map<Integer, Integer> carried, Map<Integer, Integer> owned)
	{
		for (Map.Entry<String, Supply> stop : chosen.entrySet())
		{
			Teleport also = ALSO.get(stop.getKey());
			if (also == null || !teleportFor(stop.getValue().getItemId()).buy || (also == RING_OF_WEALTH && !hasSpiritTrees(account)))
			{
				continue;
			}
			List<Supply> coming = chosen.values().stream().filter(s -> teleportFor(s.getItemId()) == also).collect(Collectors.toList());
			// The Woodcutting Guild is so much closer to Hosidius than the castle is that the necklace is worth a slot of its own.
			int item = coming.isEmpty() ? also.ownedVersion(carried, stop.getKey().equals("Hosidius") ? owned : Map.of()) : coming.get(0).getItemId();
			if (item != -1 && coming.size() < also.charges(item))
			{
				stop.setValue(new Supply(item, also.label, 1));
			}
		}
	}

	/** How many times a necklace or ring still works. */
	private int charges(int item)
	{
		int version = IntStream.range(0, items.length).filter(i -> items[i] == item).findFirst().orElse(0);
		// There are two kinds of each ring.
		return this == RING_OF_WEALTH ? 5 - version % 5 : items.length - version;
	}

	/** The items for a route, from the names Shortest Path gives its steps. */
	public static Set<Integer> itemsFor(Collection<String> travel)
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
	public static boolean isFor(String item, Collection<String> travel)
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
	public static int toDock(String dock, Set<Integer> carried, Set<Integer> banked, boolean buying)
	{
		List<Teleport> near = DOCKS.getOrDefault(dock, List.of());
		if (near.stream().flatMapToInt(t -> Arrays.stream(t.items)).anyMatch(carried::contains))
		{
			return -1;
		}
		return near.stream().flatMapToInt(t -> Arrays.stream(t.items)).filter(banked::contains).findFirst()
			.orElse(buying ? near.stream().filter(WORTH_BUYING::contains).mapToInt(t -> t.items[0]).findFirst().orElse(-1) : -1);
	}

	public static Set<Integer> allItems()
	{
		Set<Integer> ids = new HashSet<>();
		for (Teleport teleport : values())
		{
			teleport.addItems(ids);
		}
		return ids;
	}

	/** Quests that decide which teleports are any use. */
	public static Set<Quest> quests()
	{
		Set<Quest> quests = new HashSet<>();
		quests.add(Quest.TREE_GNOME_VILLAGE);
		quests.add(Quest.THE_GRAND_TREE);
		for (Teleport teleport : values())
		{
			if (teleport.quest != null)
			{
				quests.add(teleport.quest);
			}
		}
		return quests;
	}

	private static boolean hasSpiritTrees(Account account)
	{
		return Need.quest(Quest.TREE_GNOME_VILLAGE).isMet(account) && Need.quest(Quest.THE_GRAND_TREE).isMet(account);
	}

	public static String nameOf(int item)
	{
		return teleportFor(item).label;
	}

	private static Teleport teleportFor(int item)
	{
		for (Teleport teleport : values())
		{
			for (int id : teleport.items)
			{
				if (id == item)
				{
					return teleport;
				}
			}
		}
		throw new IllegalArgumentException("Not a teleport: " + item);
	}

	private boolean isUsable(Account account)
	{
		return quest == null || Need.quest(quest).isMet(account);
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
