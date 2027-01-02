package com.keida.nasp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.keida.nasp.core.Account;
import com.keida.nasp.core.Need;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.House;
import com.keida.nasp.farming.Spells;
import com.keida.nasp.farming.Teleport;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.events.PluginMessage;
import org.junit.Test;

public class TeleportTest
{
	private static final IntPredicate ANYTHING = id -> true;
	private final FarmingPack pack = new FarmingPack();
	private final Account newcomer = new Account(Map.of(), Map.of(), false);

	private List<Slot> places(String... names)
	{
		return pack.slots().stream().filter(s -> List.of(names).contains(s.getPlace())).collect(Collectors.toList());
	}

	private static List<String> names(List<Supply> supplies)
	{
		return supplies.stream().map(s -> s.getQuantity() + " " + s.getName()).collect(Collectors.toList());
	}

	@Test
	public void ownedJewelleryBeatsBuyingATab()
	{
		Map<Integer, Integer> worn = Map.of(ItemID.RING_OF_WEALTH_1, 1);
		List<Supply> packed = Teleport.pack(places("Varrock", "Falador"), newcomer, worn, worn, ANYTHING);
		assertEquals(List.of("1 Varrock teleport", "1 Ring of wealth"), names(packed));
		assertEquals("the ring that's there, not a fresh one", ItemID.RING_OF_WEALTH_1, packed.get(1).getItemId());
	}

	@Test
	public void ownedTabsBeatBuyingSomethingCloser()
	{
		Map<Integer, Integer> bank = Map.of(ItemID.POH_TABLET_FALADORTELEPORT, 5);
		// Taverley is a short run from there, so it doesn't take a second one.
		assertEquals(List.of("1 Falador teleport"), names(Teleport.pack(places("Falador", "Taverley"), newcomer, Map.of(), bank, ANYTHING)));
	}

	@Test
	public void withNothingOwnedTheClosestIsBought()
	{
		assertEquals(List.of("1 Ring of wealth"), names(Teleport.pack(places("Falador", "Taverley"), newcomer, Map.of(), Map.of(), ANYTHING)));
		assertEquals(List.of("1 Taverley teleport"), names(Teleport.pack(places("Taverley"), newcomer, Map.of(), Map.of(), ANYTHING)));
		Map<Integer, Integer> tab = Map.of(ItemID.NZONE_TELETAB_TAVERLEY, 1);
		assertEquals("it's a short run from the park", List.of("1 Ring of wealth"),
			names(Teleport.pack(places("Falador", "Taverley"), newcomer, Map.of(), tab, ANYTHING)));
		assertEquals("unless that's all there is", List.of("1 Taverley teleport"), names(Teleport.pack(places("Falador", "Taverley"), newcomer, Map.of(), tab, id -> false)));
		assertTrue("ironmen can't buy", Teleport.pack(places("Falador", "Taverley"), newcomer, Map.of(), Map.of(), id -> false).isEmpty());
	}

	@Test
	public void thingsThatMustBeEarnedAreNeverOnTheShoppingList()
	{
		assertEquals(List.of("1 Necklace of passage"),
			names(Teleport.pack(places("Gnome Stronghold"), newcomer, Map.of(), Map.of(), ANYTHING)));
		assertEquals(List.of("1 Slayer ring"),
			names(Teleport.pack(places("Gnome Stronghold"), newcomer, Map.of(), Map.of(ItemID.SLAYER_RING_3, 1), ANYTHING)));
		assertTrue(Teleport.pack(places("Lletya", "Nemus Retreat"), newcomer, Map.of(), Map.of(), ANYTHING).isEmpty());
	}

	@Test
	public void questsChangeWhatIsWorthBringing()
	{
		Account trees = newcomer.with(Need.quest(Quest.TREE_GNOME_VILLAGE)).with(Need.quest(Quest.THE_GRAND_TREE));
		assertTrue("spirit trees go there for free", Teleport.pack(places("Gnome Stronghold"), trees, Map.of(), Map.of(), ANYTHING).isEmpty());
		Account varlamore = newcomer.with(Need.quest(Quest.TWILIGHTS_PROMISE));
		assertEquals(List.of("1 Civitas illa Fortis teleport"),
			names(Teleport.pack(places("Nemus Retreat"), varlamore, Map.of(), Map.of(), ANYTHING)));
	}

	@Test
	public void onePlaceNeedsOneTeleportHoweverManyPatches()
	{
		assertEquals(4, places("Farming Guild").size());
		assertEquals(List.of("1 Skills necklace"), names(Teleport.pack(places("Farming Guild"), newcomer, Map.of(), Map.of(), ANYTHING)));
	}

	@Test
	public void whatIsComingAnywaySavesRoom()
	{
		Account account = newcomer.with(Need.quest(Quest.TREE_GNOME_VILLAGE)).with(Need.quest(Quest.THE_GRAND_TREE)).with(Need.quest(Quest.PLAGUE_CITY)).with(Need.quest(Quest.CLIENT_OF_KOUREND));
		List<Slot> run = new ArrayList<>(places("Farming Guild", "Falador", "Gnome Stronghold"));
		CropPack.herbPatches().stream().filter(s -> List.of("Ardougne", "Hosidius").contains(Teleport.areaOf(s))).forEach(run::add);
		assertEquals(2, run.stream().filter(s -> s.getKind().equals(CropPack.HERB)).count());
		Map<Integer, Integer> bank = Map.of(ItemID.JEWL_NECKLACE_OF_SKILLS_4, 1, ItemID.RING_OF_WEALTH_I3, 1, ItemID.NECKLACE_OF_PASSAGE_5, 1, ItemID.POH_TABLET_ARDOUGNETELEPORT, 9, ItemID.POH_TABLET_KOURENDTELEPORT, 9);
		assertEquals("the necklace goes near three of these, and the ring near two", Set.of("1 Skills necklace", "1 Ring of wealth"), Set.copyOf(names(Teleport.pack(run, account, Map.of(), bank, ANYTHING))));
		Map<Integer, Integer> low = Map.of(ItemID.JEWL_NECKLACE_OF_SKILLS_2, 1, ItemID.RING_OF_WEALTH_1, 1, ItemID.NECKLACE_OF_PASSAGE_5, 1, ItemID.POH_TABLET_ARDOUGNETELEPORT, 9, ItemID.POH_TABLET_KOURENDTELEPORT, 9);
		List<String> packed = names(Teleport.pack(run, account, Map.of(), low, ANYTHING));
		assertEquals("only as many as there are charges for: " + packed, 4, packed.size());
		assertTrue(packed.contains("1 Necklace of passage"));
		run.removeIf(s -> Teleport.areaOf(s).equals("Farming Guild"));
		assertEquals("partway, with the necklace still on them", Set.of("1 Skills necklace", "1 Ring of wealth"), Set.copyOf(names(Teleport.pack(run, account, Map.of(ItemID.JEWL_NECKLACE_OF_SKILLS_3, 1), bank, ANYTHING))));
		assertTrue("no spirit trees to go on with", names(Teleport.pack(run, newcomer, Map.of(), bank, ANYTHING)).contains("1 Necklace of passage"));
		List<Slot> hosidius = CropPack.herbPatches().stream().filter(h -> Teleport.areaOf(h).equals("Hosidius")).collect(java.util.stream.Collectors.toList());
		assertEquals("closer than the castle", List.of("1 Skills necklace"), names(Teleport.pack(hosidius, account, Map.of(), bank, ANYTHING)));
		assertEquals("not worth buying for that", List.of("1 Kourend castle teleport"), names(Teleport.pack(hosidius, account, Map.of(), Map.of(), ANYTHING)));
		Map<Integer, Integer> necklace = Map.of(ItemID.JEWL_NECKLACE_OF_SKILLS_4, 1);
		Map<Integer, Integer> owned = Map.of(ItemID.JEWL_NECKLACE_OF_SKILLS_4, 1, ItemID.ARDY_CAPE_ELITE, 1);
		assertTrue("it never runs out", names(Teleport.pack(run, account, necklace, owned, ANYTHING)).contains("1 Ardougne cloak"));
	}

	@Test
	public void theRouteSaysWhichItemToUse()
	{
		assertEquals(Set.of(ItemID.POH_TABLET_VARROCKTELEPORT), Teleport.itemsFor(List.of("Varrock tablet")));
		assertTrue(Teleport.itemsFor(List.of("Ring of wealth: Falador Park")).contains(ItemID.RING_OF_WEALTH_1));
		assertTrue(Teleport.itemsFor(List.of("Varrock Teleport", "Barbarian Assault Minigame Teleport")).isEmpty());
		List<String> glory = List.of("Amulet of glory: Draynor Village");
		for (String name : List.of("Amulet of glory(4)", "Amulet of glory (t4)", "Amulet of eternal glory"))
		{
			assertTrue(name, Teleport.isFor(name, glory));
		}
		assertTrue(Teleport.isFor("Explorer's ring 3", List.of("Varrock Teleport", "Explorer's ring: Teleport")));
		for (String name : List.of("Amulet of strength", "Ring of wealth (3)", "Spade", "null", ""))
		{
			assertFalse(name, Teleport.isFor(name, glory));
		}
		assertFalse(Teleport.isFor(null, glory));
	}

	@Test
	public void shortestPathIsAdjustedAndPutBack()
	{
		List<PluginMessage> sent = new ArrayList<>();
		WayFinder finder = new WayFinder("farming", m -> sent.add((PluginMessage) m), w ->
		{
		});
		finder.adjust(WayFinder.itemSettings(false, false));
		Map<?, ?> settings = (Map<?, ?>) sent.get(0).getData().get("config");
		assertEquals("no trip to the bank halfway through a run", false, settings.get("includeBankPath"));
		int charge = (Integer) settings.get("costConsumableTeleportationItems");
		assertTrue("a ring back to where you are saves 9 tiles, a tab 25", charge > 25);
		assertTrue("a Taverley tab saves 67", charge < 67);
		assertTrue("tabs before spells", (Integer) settings.get("costTeleportationSpells") > charge);
		assertTrue("tabs before going home too", (Integer) settings.get("costTeleportationSpellsHome") > charge);
		assertEquals("Inventory", settings.get("useTeleportationItems"));
		assertEquals(false, settings.get("useTeleportationMinigames"));
		assertEquals("only settings, so no line is drawn", 1, sent.get(0).getData().size());
		finder.clear();
		assertEquals("clear", sent.get(1).getName());
		finder.adjust(WayFinder.itemSettings(true, false));
		assertTrue(!((Map<?, ?>) sent.get(2).getData().get("config")).containsKey("useTeleportationMinigames"));
	}

	@Test
	public void aHouseReplacesTabs()
	{
		Map<String, String> settings = new java.util.HashMap<>(Map.of("usePoh", "true", "usePohSpiritTree", "true",
			"pohNexusPortals", "[\"VARROCK\", \"LUMBRIDGE\", \"FALADOR\",\"CAMELOT\"]", "pohJewelleryBoxTier", "FANCY"));
		String[] run = {"Farming Guild", "Varrock", "Lumbridge", "Falador", "Taverley", "Gnome Stronghold", "Catherby", "Fossil Island east", "Brimhaven"};
		assertEquals("mounted items count unless they're turned off", List.of("7 Teleport to house", "1 Brimhaven teleport"),
			names(Teleport.pack(places(run), newcomer, Map.of(), Map.of(), ANYTHING, House.read(settings::get), Spells.none())));
		Map<String, String> ardougne = Map.of("usePoh", "true", "pohNexusPortals", "[\"ARDOUGNE\"]");
		assertEquals("by portal and then the boat", List.of("1 Teleport to house"),
			names(Teleport.pack(places("Brimhaven"), new Account(Map.of(), Map.of(Quest.PLAGUE_CITY, QuestState.FINISHED), false), Map.of(), Map.of(ItemID.POH_TABLET_ARDOUGNETELEPORT, 5), ANYTHING, House.read(ardougne::get), Spells.none())));
		assertEquals(List.of("1 Construction cape", "1 Brimhaven teleport"), names(Teleport.pack(places(run), newcomer, Map.of(),
			Map.of(ItemID.SKILLCAPE_CONSTRUCTION, 1), ANYTHING, House.read(settings::get), Spells.none())));
		assertEquals("only as often as there are tabs for", List.of("1 Teleport to house"), names(Teleport.pack(places("Varrock", "Lumbridge"), newcomer, Map.of(),
			Map.of(ItemID.POH_TABLET_TELEPORTTOHOUSE, 1), id -> false, House.read(settings::get), Spells.none())));

		settings.put("pohJewelleryBoxTier", "NONE");
		settings.put("pohMountedItems", "[]");
		assertEquals("by way of Varrock", List.of("1 Teleport to house", "1 Skills necklace"), names(Teleport.pack(places("Farming Guild", "Fossil Island east"), newcomer, Map.of(), Map.of(), ANYTHING,
			House.read(settings::get), Spells.none())));
		settings.put("usePoh", "false");
		assertFalse(House.read(settings::get).isUsed());
		assertEquals(List.of("1 Varrock teleport"), names(Teleport.pack(places("Fossil Island east"), newcomer, Map.of(), Map.of(), ANYTHING, House.NONE, Spells.none())));
		assertEquals(List.of("1 Digsite pendant"), names(Teleport.pack(places("Fossil Island east"), newcomer, Map.of(), Map.of(ItemID.NECKLACE_OF_DIGSITE_3, 1), ANYTHING, House.NONE, Spells.none())));
		assertEquals(List.of("1 Varrock teleport"), names(Teleport.pack(places("Varrock"), newcomer, Map.of(), Map.of(), ANYTHING, House.read(settings::get), Spells.none())));
	}

	/** What's in a divine rune pouch with fire, water, law and dust runes. */
	private static final Map<Integer, Integer> POUCH = Map.of(ItemID.FIRERUNE, 5000, ItemID.WATERRUNE, 5000, ItemID.LAWRUNE, 3000, ItemID.DUSTRUNE, 7000);

	private List<String> packed(Map<Integer, Integer> carried, Map<Integer, Integer> owned, House house, Spells spells, String... places)
	{
		Account done = new Account(Map.of(), Map.of(Quest.PLAGUE_CITY, QuestState.FINISHED, Quest.TWILIGHTS_PROMISE, QuestState.FINISHED), false);
		return names(Teleport.pack(places(places), done, carried, owned, ANYTHING, house, spells));
	}

	@Test
	public void spellsReplaceTabs()
	{
		Map<Integer, Integer> tabs = Map.of(ItemID.POH_TABLET_VARROCKTELEPORT, 50, ItemID.POH_TABLET_TELEPORTTOHOUSE, 50);
		Spells spells = new Spells(99, POUCH, true);
		assertEquals("also over tabs in the bank", List.of("1 Skills necklace"),
			packed(Map.of(), tabs, House.NONE, spells, "Farming Guild", "Varrock", "Lumbridge", "Falador", "Taverley", "Catherby", "Brimhaven", "Nemus Retreat"));
		assertTrue("the rune pouch has to come along", spells.isUsed());

		Spells untouched = new Spells(99, POUCH, true);
		assertEquals("a ring that's already there goes closer to the park", List.of("1 Ring of wealth"),
			packed(Map.of(), Map.of(ItemID.RING_OF_WEALTH_5, 1), House.NONE, untouched, "Falador"));
		assertFalse(untouched.isUsed());
	}

	@Test
	public void theHouseIsASpellTooUnlessTheresACape()
	{
		House house = House.read(Map.of("usePoh", "true", "pohNexusPortals", "[\"VARROCK\", \"LUMBRIDGE\"]")::get);
		assertEquals(List.of(), packed(Map.of(), Map.of(ItemID.POH_TABLET_TELEPORTTOHOUSE, 50), house, new Spells(40, POUCH, true), "Varrock", "Lumbridge"));
		Map<Integer, Integer> cape = Map.of(ItemID.SKILLCAPE_CONSTRUCTION, 1);
		Spells spells = new Spells(40, POUCH, true);
		assertEquals(List.of("1 Construction cape"), packed(cape, cape, house, spells, "Varrock", "Lumbridge"));
		assertFalse(spells.isUsed());
		assertEquals("one in the bank would take up a slot", List.of(), packed(Map.of(), cape, house, new Spells(40, POUCH, true), "Varrock", "Lumbridge"));
	}

	@Test
	public void withoutTheRunesOrTheLevelItsATab()
	{
		assertEquals("24 Magic", List.of("1 Varrock teleport"), packed(Map.of(), Map.of(), House.NONE, new Spells(24, POUCH, true), "Varrock"));
		assertEquals("no law runes", List.of("1 Varrock teleport"),
			packed(Map.of(), Map.of(), House.NONE, new Spells(99, Map.of(ItemID.FIRERUNE, 9, ItemID.AIRRUNE, 9), true), "Varrock"));
		assertEquals("never learned that one", List.of("1 Ardougne teleport"),
			packed(Map.of(), Map.of(ItemID.POH_TABLET_ARDOUGNETELEPORT, 1), House.NONE, new Spells(99, POUCH, false), "Brimhaven"));
		Spells one = new Spells(99, Map.of(ItemID.LAWRUNE, 1, ItemID.DUSTRUNE, 90, ItemID.FIRERUNE, 90), true);
		assertEquals("runes for one", List.of("1 Lumbridge teleport"), packed(Map.of(), Map.of(), House.NONE, one, "Varrock", "Lumbridge"));
		assertTrue(one.isUsed());
	}

	@Test
	public void spellsAreSaidToBeCast()
	{
		for (String spell : List.of("Varrock Teleport", "Teleport to House", "Teleport to House (Outside)", "Camelot Teleport: Seers'", "Civitas illa Fortis Teleport"))
		{
			assertEquals("Cast " + spell, new Hop(spell, spell, -1, null, null).getText());
		}
		for (String item : List.of("Varrock tablet", "Teleport to House tablet", "Tai bwo wannai teleport", "Explorer's ring: Teleport", "Ring of wealth: Falador Park", "Castle Wars Minigame Teleport"))
		{
			assertFalse(item, new Hop(item, item, -1, null, null).isSpell());
		}
		assertTrue("as quick to take as a tab", (Integer) WayFinder.itemSettings(false, true).get("costTeleportationSpells")
			< (Integer) WayFinder.itemSettings(false, true).get("costTeleportationSpellsHome"));
	}

	@Test
	public void patchesThatShareATeleportGoTogether()
	{
		List<String> order = Teleport.inOrder(places("Catherby", "Tree Gnome Village", "Taverley", "Fossil Island east", "Gnome Stronghold", "Falador", "Farming Guild")).stream()
			.map(Slot::getPlace).distinct().collect(Collectors.toList());
		assertEquals(List.of("Farming Guild", "Falador", "Taverley", "Gnome Stronghold", "Tree Gnome Village", "Catherby", "Fossil Island east"), order);
	}

	private List<String> next(String area, String... left)
	{
		return Teleport.nearby(places(left), area, Map.of()).stream().map(Slot::getPlace).collect(Collectors.toList());
	}

	@Test
	public void brimhavenGoesByWayOfArdougne()
	{
		Account done = new Account(Map.of(), Map.of(Quest.PLAGUE_CITY, QuestState.FINISHED), false);
		IntPredicate traded = id -> id != ItemID.NZONE_TELETAB_BRIMHAVEN && id != ItemID.TELEPORTSCROLL_TAIBWO;
		assertEquals("a Brimhaven tab can't be bought", List.of("1 Ardougne teleport"), names(Teleport.pack(places("Brimhaven"), done, Map.of(), Map.of(), traded)));
		assertEquals("one for both", List.of("1 Ardougne teleport"), names(Teleport.pack(places("Brimhaven", "Tai Bwo Wannai"), done, Map.of(), Map.of(), traded)));
		assertEquals("without the quest there's none", List.of(), names(Teleport.pack(places("Brimhaven"), newcomer, Map.of(), Map.of(), traded)));
	}

	@Test
	public void theLineCanBeHiddenWithoutLosingTheSettings()
	{
		List<PluginMessage> sent = new ArrayList<>();
		WayFinder finder = new WayFinder("farming", m -> sent.add((PluginMessage) m), w ->
		{
		});
		finder.adjust(WayFinder.itemSettings(false, false));
		finder.hide();
		assertEquals("nothing drawn yet", 1, sent.size());
		finder.draw(places("Brimhaven").get(0));
		finder.hide();
		assertEquals("clear", sent.get(2).getName());
		assertEquals(sent.get(0).getData(), sent.get(3).getData());
	}

	@Test
	public void whatsCloseByIsFinishedFirst()
	{
		assertEquals(List.of("Taverley"), next("Falador", "Varrock", "Taverley", "Lumbridge"));
		assertEquals(List.of("Falador"), next("Taverley", "Varrock", "Falador"));
		assertEquals(List.of("Tai Bwo Wannai"), next("Brimhaven", "Varrock", "Tai Bwo Wannai"));
		assertEquals("same area before next door", List.of("Falador"), next("Falador", "Taverley", "Falador"));
		assertEquals("a mountain in between", List.of(), next("Catherby", "Taverley", "Varrock"));
		assertEquals(List.of(), next("", "Taverley", "Varrock"));
		assertEquals("Farming Guild", Teleport.areaOf(CropPack.JANE));
	}

	@Test
	public void theFarmComesBeforeTheParkWithATeleportOfItsOwn()
	{
		List<Slot> left = CropPack.herbPatches().stream().filter(s -> s.getPlace().equals("Falador farm")).collect(Collectors.toList());
		left.addAll(places("Falador"));
		left.addAll(places("Taverley"));
		left.addAll(places("Varrock"));
		Map<Integer, Integer> glory = Map.of(ItemID.AMULET_OF_GLORY_4, 1);
		List<String> kit = names(Teleport.pack(left.subList(0, 3), newcomer, Map.of(), glory, ANYTHING));
		assertEquals("one to the farm, one to the park, and Taverley on foot", List.of("1 Amulet of glory", "1 Ring of wealth"), kit);
		assertEquals("nobody has to buy one", List.of("1 Ring of wealth"), names(Teleport.pack(left.subList(0, 3), newcomer, Map.of(), Map.of(), ANYTHING)));
		assertEquals("empty", List.of("1 Ring of wealth"), names(Teleport.pack(left.subList(0, 3), newcomer, Map.of(), Map.of(ItemID.AMULET_OF_GLORY, 1), ANYTHING)));

		assertEquals("the way to Taverley is through the park, so that waits too", List.of("Falador farm", "Varrock"), farmFirst(left, "Varrock", glory));
		assertEquals("same with this one", List.of("Falador farm", "Varrock"), farmFirst(left, "", Map.of(ItemID.LUMBRIDGE_RING_ELITE, 1)));
		assertEquals("already there", List.of("Falador", "Taverley", "Varrock"), farmFirst(left, "Falador", glory));
		assertEquals("the park's done", List.of("Taverley", "Varrock"), farmFirst(List.of(left.get(0), left.get(2), left.get(3)), "Falador", glory));
		assertEquals("only the farm left", List.of("Falador farm", "Varrock"), farmFirst(List.of(left.get(0), left.get(3)), "Taverley", glory));
		assertEquals("at the farm", List.of("Falador farm"), places(Teleport.nearby(Teleport.farmFirst(left, "Falador farm", glory), "Falador farm", glory)));
		assertEquals("then the park", List.of("Falador"), places(Teleport.nearby(left.subList(1, 4), "Falador farm", glory)));
		assertEquals("nothing to get there with", 4, farmFirst(left, "Varrock", Map.of()).size());
		assertEquals("farm's done", List.of("Falador", "Taverley", "Varrock"), farmFirst(left.subList(1, 4), "Varrock", glory));
		assertTrue(Teleport.itemsFor(List.of("Amulet of glory: Draynor Village")).contains(ItemID.AMULET_OF_GLORY_4));
		assertTrue("another way", Teleport.itemsFor(List.of("Amulet of glory: Edgeville")).isEmpty());
	}

	@Test
	public void theStrongholdComesFirstFromTheExchange()
	{
		List<Slot> left = places("Varrock");
		left.addAll(places("Gnome Stronghold"));
		Map<Quest, QuestState> done = Map.of(Quest.TREE_GNOME_VILLAGE, QuestState.FINISHED, Quest.THE_GRAND_TREE, QuestState.FINISHED);
		List<Slot> first = Teleport.bySpiritTree(left, "Grand Exchange", new Account(Map.of(), done, false));
		assertEquals(places("Gnome Stronghold"), first);
		assertEquals("can't use them yet", List.of(), Teleport.bySpiritTree(left, "Grand Exchange", newcomer));
		left.addAll(places("Tree Gnome Village"));
		assertEquals(places("Tree Gnome Village"), Teleport.bySpiritTree(left, "Gnome Stronghold", new Account(Map.of(), done, false)));
		assertEquals(first, Teleport.bySpiritTree(left, "Tree Gnome Village", new Account(Map.of(), done, false)));
		assertEquals("nothing goes there from here", List.of(), Teleport.bySpiritTree(left, "Varrock", new Account(Map.of(), done, false)));
	}

	private static List<String> farmFirst(List<Slot> left, String area, Map<Integer, Integer> carried)
	{
		return places(Teleport.farmFirst(left, area, carried));
	}

	private static List<String> places(List<Slot> slots)
	{
		return slots.stream().map(Slot::getPlace).collect(Collectors.toList());
	}

	@Test
	public void rewardsTheyAlreadyHaveAreUsed()
	{
		List<Slot> troll = CropPack.herbPatches().stream().filter(s -> s.getPlace().equals("Troll Stronghold")).collect(Collectors.toList());
		Map<Integer, Integer> hilt = Map.of(ItemID.CA_OFFHAND_HARD, 1);
		assertEquals(List.of("1 Ghommal's hilt"), names(Teleport.pack(troll, newcomer, Map.of(), hilt, ANYTHING)));
		assertEquals(List.of("1 Trollheim teleport"), names(Teleport.pack(troll, newcomer, Map.of(), Map.of(), ANYTHING)));
		assertTrue(Teleport.itemsFor(List.of("Ghommal's hilt: Trollheim")).contains(ItemID.CA_OFFHAND_HARD));
		List<Slot> farm = CropPack.herbPatches().stream().filter(s -> s.getPlace().equals("Falador farm")).collect(Collectors.toList());
		Map<Integer, Integer> ring = Map.of(ItemID.LUMBRIDGE_RING_ELITE, 1);
		assertEquals("right by the cabbages", List.of("1 Explorer's ring"), names(Teleport.pack(farm, newcomer, Map.of(), ring, ANYTHING)));
		assertEquals("without one, as before", List.of("1 Ring of wealth"), names(Teleport.pack(farm, newcomer, Map.of(), Map.of(), ANYTHING)));
		farm.addAll(places("Falador"));
		assertEquals("the tree is in the park", List.of("1 Explorer's ring", "1 Ring of wealth"), names(Teleport.pack(farm, newcomer, Map.of(), ring, ANYTHING)));
	}

	@Test
	public void aLineCanGoToTheClosestOfSeveralBanks()
	{
		List<PluginMessage> sent = new ArrayList<>();
		WayFinder finder = new WayFinder("farming", m -> sent.add((PluginMessage) m), w ->
		{
		});
		finder.draw(Banks.ALL);
		assertEquals(Banks.ALL.size(), ((java.util.Collection<?>) sent.get(0).getData().get("target")).size());
		finder.draw(Banks.GUILD);
		assertEquals(WayFinder.tile(Banks.GUILD), sent.get(1).getData().get("target"));
		finder.adjust(WayFinder.itemSettings(false, false));
		finder.draw(Banks.GUILD);
		assertEquals("our settings go along, in case they were wiped", sent.get(2).getData().get("config"), sent.get(3).getData().get("config"));
	}
}
