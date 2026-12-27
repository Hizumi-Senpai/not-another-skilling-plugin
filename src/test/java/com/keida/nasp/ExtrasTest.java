package com.keida.nasp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.keida.nasp.core.Account;
import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.SpendStyle;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.PatchReader;
import com.keida.nasp.farming.Hespori;
import com.keida.nasp.farming.PatchReading;
import com.keida.nasp.hunter.BirdHouses;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.Experience;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class ExtrasTest
{
	private static final long NOW = 1_800_000_000L;
	private static final int DAY = 24 * 60 * 60;

	private final FarmingPack trees = new FarmingPack();
	private final List<Option> crops = new ArrayList<>(trees.options());
	private final PatchReader reader;
	private final Map<Integer, Long> prices = new HashMap<>();
	/** What Time Tracking saved, by slot key. */
	private final Map<String, String> saved = new HashMap<>();
	private int farming = 70;
	private int hunter = 60;

	public ExtrasTest()
	{
		crops.addAll(CropPack.options());
		crops.add(Hespori.SEED);
		reader = new PatchReader(crops);
		prices.put(ItemID.RANARR_WEED, 7000L);
		prices.put(ItemID.RANARR_SEED, 20000L);
		prices.put(ItemID.SNAPDRAGON, 6000L);
		prices.put(ItemID.SNAPDRAGON_SEED, 30000L);
		prices.put(ItemID.CADANTINE, 1500L);
	}

	private boolean withTrees = true;

	private PatchReading read(Slot slot, long now)
	{
		return slot.getKind().equals(BirdHouses.KIND) ? BirdHouses.read(saved.get(slot.getKey()), now) : reader.read(slot.getKind(), saved.get(slot.getKey()), now, null, null);
	}

	private View view(String contract, Extra... on)
	{
		Map<Quest, QuestState> quests = new EnumMap<>(Quest.class);
		quests.put(Quest.BONE_VOYAGE, QuestState.FINISHED);
		quests.put(Quest.PRIEST_IN_PERIL, QuestState.FINISHED);
		Map<Slot, PatchReading> readings = new LinkedHashMap<>();
		trees.slots().forEach(s -> readings.put(s, read(s, NOW)));
		Map<Slot, PatchReading> others = new HashMap<>();
		CropPack.slots().forEach(s -> others.put(s, read(s, NOW)));
		BirdHouses.slots().forEach(s -> others.put(s, read(s, NOW)));
		others.put(Hespori.SLOT, read(Hespori.SLOT, NOW));
		Set<Extra> switches = EnumSet.noneOf(Extra.class);
		switches.addAll(List.of(on));
		if (withTrees)
		{
			switches.add(Extra.TREES);
		}
		else
		{
			others.putAll(readings);
		}
		return NaspPlugin.build(trees, new Account(Map.of(Skill.FARMING, farming, Skill.HUNTER, hunter), quests, false), Experience.getXpForLevel(farming),
			prices, readings, Map.of(), Map.of(), true, Set.of(), SpendStyle.FASTEST, 1, 99, 3, new Extras(switches, others, contract, crops));
	}

	private static Set<String> kinds(View view)
	{
		return view.extras.stream().map(Slot::getKind).collect(Collectors.toSet());
	}

	private Slot guild(String kind)
	{
		return CropPack.contractPatches().stream().filter(s -> s.getKind().equals(kind)).findFirst().get();
	}

	@Test
	public void nothingJoinsUntilItsSwitchedOn()
	{
		View view = view("POTATO");
		assertTrue(view.extras.isEmpty());
		assertTrue(view.locked.isEmpty());
		assertEquals(view.patches.size(), view().due);
	}

	@Test
	public void withoutTreesOnlyTheRestIsLeft()
	{
		int trees = view().due;
		assertTrue(trees > 0);
		withTrees = false;
		View view = view(null, Extra.HERBS);
		assertEquals(view.extras, view.patches.keySet());
		assertEquals(Set.of(CropPack.HERB), kinds(view));
		assertEquals(7, view.due);
		assertTrue(view.headline, view.headline.contains("herb run") || view.headline.contains("rounds"));
		assertTrue(view.unlocks.isEmpty());
		assertTrue("no saplings to buy", view.buy.getLines().stream().noneMatch(l -> l.getNeed().getName().toLowerCase(Locale.ENGLISH).contains("sapling")));
	}

	@Test
	public void theHesporiIsWatchedButNeverOnARun()
	{
		farming = 70;
		assertEquals("off", null, view(null).hespori);
		String[] saves = {null, "0:" + NOW, "4:" + NOW, "4:" + (NOW - 33 * 3600), "7:" + NOW, "8:" + NOW};
		String[] notes = {"Go in the cave once so I can see it", "Empty, and you need a seed", null, "Ready to fight", "Ready to fight", "Go clear the patch for your loot"};
		for (int i = 0; i < saves.length; i++)
		{
			saved.put(Hespori.SLOT.getKey(), saves[i]);
			View view = view(null, Extra.HESPORI);
			assertFalse("needs combat gear", view.patches.containsKey(Hespori.SLOT));
			assertEquals(view(null).due, view.due);
			if (notes[i] != null)
			{
				assertEquals(notes[i], view.notes.get(Extra.HESPORI));
			}
		}
		saved.put(Hespori.SLOT.getKey(), "4:" + NOW);
		assertTrue("up to 32 hours", view(null, Extra.HESPORI).hespori.getMinutesLeft() > 21 * 60 && view(null, Extra.HESPORI).hespori.getMinutesLeft() <= 32 * 60);
	}

	@Test
	public void withoutAnythingItSaysSo()
	{
		withTrees = false;
		assertEquals("Nothing on your runs", view().headline);
	}

	@Test
	public void aTreeContractStillWorksWithoutTrees()
	{
		withTrees = false;
		farming = 85;
		View view = view("OAK", Extra.CONTRACTS);
		assertEquals(view.notes.toString(), 1, view.patches.size());
		assertEquals("OAK", view.planting.get(view.patches.keySet().iterator().next().getKey()).getKey());
	}

	@Test
	public void theHerbSackOnHandComesFirst()
	{
		assertEquals(-1, CropPack.herbSack(Map.of(), Map.of(ItemID.SPADE, 1)));
		assertEquals(ItemID.SLAYER_HERB_SACK, CropPack.herbSack(Map.of(), Map.of(ItemID.SLAYER_HERB_SACK, 1)));
		assertEquals(ItemID.SLAYER_HERB_SACK_OPEN, CropPack.herbSack(Map.of(ItemID.SLAYER_HERB_SACK_OPEN, 1),
			Map.of(ItemID.SLAYER_HERB_SACK_OPEN, 1, ItemID.SLAYER_HERB_SACK_SILK, 1)));
		assertTrue(CropPack.isOpenSack(ItemID.SLAYER_HERB_SACK_SILK_OPEN));
		assertFalse(CropPack.isOpenSack(ItemID.SLAYER_HERB_SACK_SILK));
	}

	private View view()
	{
		return view(null);
	}

	@Test
	public void whatTheAccountCantDoIsLockedWithTheReason()
	{
		farming = 5;
		hunter = 1;
		View view = view(null, Extra.HERBS, Extra.BIRD_HOUSES, Extra.CONTRACTS);
		assertEquals(EnumSet.of(Extra.HERBS, Extra.BIRD_HOUSES, Extra.CONTRACTS, Extra.HESPORI), view.locked);
		assertEquals("Needs 45 Farming", view.notes.get(Extra.CONTRACTS));
		assertTrue(view.extras.isEmpty());
	}

	@Test
	public void herbsGoByProfitAndNotByLevel()
	{
		View view = view(null, Extra.HERBS);
		assertEquals(Set.of(CropPack.HERB), kinds(view));
		// The guild, Ardougne, Catherby, Falador, Hosidius, Morytania and Harmony. The other three need quests.
		assertEquals(7, view.extras.size());
		view.extras.forEach(s -> assertEquals("RANARR", view.planting.get(s.getKey()).getKey()));
		assertTrue(view.notes.get(Extra.HERBS), view.notes.get(Extra.HERBS).endsWith("plant ranarr"));
	}

	@Test
	public void theRoadToTheGoalStaysTrees()
	{
		assertEquals(view().plan.getDays(), view("POTATO", Extra.HERBS, Extra.BIRD_HOUSES, Extra.CONTRACTS).plan.getDays(), 0);
	}

	@Test
	public void herbTimersAndPicking()
	{
		Slot herbs = CropPack.herbPatches().get(1);
		saved.put(herbs.getKey(), "32:" + NOW);
		assertEquals("ranarr just planted", PatchReading.State.GROWING, read(herbs, NOW).getState());
		assertEquals(80, read(herbs, NOW).getMinutesLeft());
		assertEquals(PatchReading.State.READY, read(herbs, NOW + 80 * 60).getState());
		saved.put(herbs.getKey(), "36:" + NOW);
		assertEquals(PatchReading.State.READY, read(herbs, NOW).getState());

		RunGuide guide = new RunGuide();
		guide.start(List.of(herbs));
		guide.goTo(herbs);
		guide.update(read(herbs, NOW), false, true);
		assertEquals(RunGuide.Step.PICK, guide.getStep());
		saved.put(herbs.getKey(), "3:" + NOW);
		guide.update(read(herbs, NOW), false, true);
		assertEquals(RunGuide.Step.PLANT, guide.getStep());
		saved.put(herbs.getKey(), "32:" + NOW);
		guide.update(read(herbs, NOW), false, true);
		assertEquals(RunGuide.Step.COMPOST, guide.getStep());
		assertFalse(guide.sawPayment(3, 1));
		assertTrue("a bucket got used", guide.sawPayment(2, 1));
		guide.update(read(herbs, NOW), true, true);
		assertEquals(RunGuide.Step.DONE, guide.getStep());
	}

	@Test
	public void birdHousesGoFromFullToSeeded()
	{
		Slot spot = BirdHouses.slots().get(0);
		// A yew house: 19 built, 21 with seeds.
		saved.put(spot.getKey(), "21:" + (NOW - 20 * 60));
		assertEquals(30, read(spot, NOW).getMinutesLeft());
		RunGuide guide = new RunGuide();
		guide.start(List.of(spot));
		guide.goTo(spot);
		guide.update(read(spot, NOW + DAY), false, true);
		assertEquals(RunGuide.Step.RESET, guide.getStep());
		saved.put(spot.getKey(), "19:" + NOW);
		guide.update(read(spot, NOW), false, true);
		assertEquals(RunGuide.Step.FEED, guide.getStep());
		saved.put(spot.getKey(), "21:" + NOW);
		guide.update(read(spot, NOW), false, true);
		assertEquals("no gardener here", RunGuide.Step.DONE, guide.getStep());

		saved.put(spot.getKey(), "0:" + NOW);
		assertEquals(PatchReading.State.EMPTY, read(spot, NOW).getState());
		saved.put(spot.getKey(), "nonsense");
		assertEquals(PatchReading.State.UNSEEN, read(spot, NOW).getState());
	}

	@Test
	public void birdHousesComeWithCheapSeeds()
	{
		prices.put(ItemID.BARLEY_SEED, 30L);
		prices.put(ItemID.JUTE_SEED, 4L);
		View view = view(null, Extra.BIRD_HOUSES);
		assertEquals(4, view.extras.size());
		Option house = view.planting.get(BirdHouses.slots().get(0).getKey());
		assertEquals("Yew bird house", house.getPlant().getName());
		assertEquals("Jute seed", house.getPayment().getName());
		Packing packing = new Packing(List.of(house, house, house, house), List.of(), Map.of(), Map.of(), true, true, prices);
		assertEquals("four houses and a pile of seeds", 5, packing.getSlots());
		assertTrue("seeds aren't noted", packing.getLines().stream().noneMatch(l -> l.noted));
		assertEquals(40, packing.getLines().get(1).need.getQuantity());
		Option owned = BirdHouses.best(60, 4, Map.of(ItemID.BIRDHOUSE_OAK, 4, ItemID.POTATO_SEED, 40), prices, false);
		assertEquals("ironmen use what they have", "Oak bird house", owned.getPlant().getName());
		assertEquals("Potato seed", owned.getPayment().getName());
	}

	@Test
	public void withoutAContractTheGuildmasterIsAStop()
	{
		View view = view(null, Extra.CONTRACTS);
		assertEquals(Set.of(CropPack.JANE), view.extras);
		assertNull(view.contract);
	}

	@Test
	public void aContractGetsAPatchAndItsSeeds()
	{
		View view = view("POTATO", Extra.CONTRACTS);
		assertEquals(Set.of(CropPack.ALLOTMENT), kinds(view));
		assertEquals("only one of the two allotments", 1, view.extras.size());
		Supply seeds = view.planting.get(view.contract.getKey()).getPlant();
		assertEquals("Potato seed", seeds.getName());
		assertEquals(3, seeds.getQuantity());
	}

	@Test
	public void aGrowingContractWaitsAndAFinishedOneIsHandedIn()
	{
		Slot second = CropPack.contractPatches().stream().filter(s -> s.getKind().equals(CropPack.ALLOTMENT)).collect(Collectors.toList()).get(1);
		int growing = 6;
		saved.put(second.getKey(), growing + ":" + NOW);
		View view = view("POTATO", Extra.CONTRACTS);
		assertEquals("it stays with the patch it's in", second, view.contract);
		assertFalse(view.patches.get(second).isDue());
		assertFalse(view.extras.contains(CropPack.JANE));

		saved.put(second.getKey(), growing + ":" + (NOW - DAY));
		view = view("POTATO", Extra.CONTRACTS);
		assertEquals(PatchReading.State.READY, view.patches.get(second).getState());
		assertTrue(view.extras.contains(CropPack.JANE));
		assertNull("nothing to plant after", view.planting.get(second.getKey()));
	}

	@Test
	public void aTreeContractTakesOverTheGuildTreePatch()
	{
		Slot guildTree = trees.slots().stream().filter(s -> s.getPlace().equals("Farming Guild") && s.getKind().equals(FarmingPack.TREE)).findFirst().get();
		saved.put(guildTree.getKey(), "3:" + NOW);
		View view = view("OAK", Extra.CONTRACTS);
		assertEquals(guildTree, view.contract);
		assertEquals("OAK", view.planting.get(guildTree.getKey()).getKey());
		assertTrue("the patch would be there anyway", view.extras.isEmpty());

		// Grown but not checked yet: checking it finishes the contract, and then the best tree goes in.
		saved.put(guildTree.getKey(), "12:" + NOW);
		view = view("OAK", Extra.CONTRACTS);
		assertEquals("YEW", view.planting.get(guildTree.getKey()).getKey());
		assertTrue(view.extras.contains(CropPack.JANE));
	}

	@Test
	public void aHerbContractGoesBeforeTheProfitableHerb()
	{
		View view = view("GUAM", Extra.HERBS, Extra.CONTRACTS);
		assertEquals("GUAM", view.planting.get(guild(CropPack.HERB).getKey()).getKey());
		assertEquals(6, view.extras.stream().filter(s -> view.planting.get(s.getKey()).getKey().equals("RANARR")).count());
	}

	@Test
	public void aContractForAPatchThatsNotOpenIsExplained()
	{
		farming = 50;
		View view = view("OAK", Extra.CONTRACTS);
		assertNull(view.contract);
		assertTrue(view.notes.get(Extra.CONTRACTS), view.notes.get(Extra.CONTRACTS).contains("isn't open"));
	}

	@Test
	public void theGuildmasterIsDoneOnceThereIsAContract()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(CropPack.JANE));
		guide.goTo(CropPack.JANE);
		guide.update(PatchReading.of(PatchReading.State.EMPTY, 0), false, true);
		assertEquals(RunGuide.Step.TALK, guide.getStep());
		guide.update(PatchReading.of(PatchReading.State.GROWING, 0), false, true);
		assertEquals(RunGuide.Step.DONE, guide.getStep());
	}

	@Test
	public void timeTrackingsContractsAreUnderstood()
	{
		assertEquals("RANARR", CropPack.contractKey(Integer.toString(ItemID.RANARR_WEED)));
		assertEquals("OAK", CropPack.contractKey(Integer.toString(ItemID.OAK_LOGS)));
		assertNull(CropPack.contractKey(null));
		assertNull(CropPack.contractKey("soup"));
	}

	@Test
	public void everyCropCanBeReadWhileItGrows()
	{
		Set<String> seen = new HashSet<>();
		for (String kind : List.of(CropPack.HERB, CropPack.ALLOTMENT, CropPack.FLOWER, CropPack.BUSH, CropPack.CACTUS))
		{
			for (int value = 0; value < 256; value++)
			{
				PatchReading reading = reader.read(kind, value + ":" + NOW, NOW, null, null);
				if (reading.getState() == PatchReading.State.GROWING && reading.getCrop() != null)
				{
					seen.add(reading.getCrop().getKey());
					assertTrue(kind + " " + value, reading.getMinutesLeft() > 0 && reading.getMinutesLeft() <= reading.getCrop().getMinutes());
				}
			}
		}
		assertEquals(CropPack.options().stream().map(Option::getKey).collect(Collectors.toSet()), seen);
	}
}
