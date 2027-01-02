package com.keida.nasp;

import com.keida.nasp.farming.CropPack;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.keida.nasp.core.Account;
import com.keida.nasp.core.BuyList;
import com.keida.nasp.core.Growing;
import com.keida.nasp.core.Need;
import com.keida.nasp.core.Option;
import com.keida.nasp.core.Picks;
import com.keida.nasp.core.Plan;
import com.keida.nasp.core.Planner;
import com.keida.nasp.core.RankedUnlock;
import com.keida.nasp.core.SpendStyle;
import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.core.SkillPack;
import com.keida.nasp.farming.GardenPie;
import com.keida.nasp.farming.House;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.runelite.api.Experience;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class PlannerTest
{
	private final FarmingPack pack = new FarmingPack();

	private static Account account(int farming, Quest... done)
	{
		Account account = new Account(Map.of(Skill.FARMING, farming), Map.of(), false);
		for (Quest quest : done)
		{
			account = account.with(Need.quest(quest));
		}
		return account;
	}

	private Planner planner(SpendStyle style, int runs, int goal, Map<Integer, Long> prices)
	{
		return new Planner(pack, prices, style, runs, goal);
	}

	private static int xp(int level)
	{
		return Experience.getXpForLevel(level);
	}

	@Test
	public void eliteFaladorDiaryNeedsNoGardenerInThePark()
	{
		Map<Integer, Long> prices = Map.of(ItemID.PLANTPOT_OAK_SAPLING, 300L, ItemID.BASKET_TOMATO_5, 200L);
		Plan plan = new Planner(new Picks(null).narrow(FarmingPack.safeInPark(GardenPie.on(pack)), 15), prices, SpendStyle.FASTEST, 1, 20).plan(account(15), xp(15), Map.of(), Set.of());
		List<Plan.Step> first = plan.getSteps().stream().filter(s -> s.getDay() == 0).collect(Collectors.toList());
		assertEquals(List.of("Falador"), first.stream().filter(s -> s.getOption().getPayment() == null).map(s -> s.getSlot().getPlace()).collect(Collectors.toList()));
		assertEquals("same trees", 1, first.stream().map(s -> s.getOption().getKey()).distinct().count());
		assertTrue(plan.getCost() == (5 + 4) * 500 - 200 || plan.getCost() == (5 + 4) * 500 - 400);
	}

	@Test
	public void lowLevelRunIsWorkedOutByHand()
	{
		// Level 15, five open oak patches, nothing planted: 5 x 481.3 = 2,406.5 XP on day 1.
		// 2,411 + 2,406.5 = 4,817.5, which is past level 20 (4,470).
		Plan plan = planner(SpendStyle.FASTEST, 1, 20, Map.of(ItemID.PLANTPOT_OAK_SAPLING, 300L, ItemID.BASKET_TOMATO_5, 200L))
			.plan(account(15), xp(15), Map.of(), Set.of());
		assertTrue(plan.isReached());
		assertEquals(1, plan.getDays(), 0);
		// Day 1 stops at the fifth check, after the other four were replanted.
		assertEquals((5 + 4) * 500, plan.getCost());
		assertEquals(5, plan.getSteps().stream().filter(s -> s.getDay() == 0).count());
	}

	@Test
	public void theFirstRunOnlyTakesWhatCanBePlantedNow()
	{
		// Just short of level 57 for papayas, and checking any of the trees gets there.
		Plan plan = planner(SpendStyle.FASTEST, 1, 70, Map.of()).plan(account(56), xp(57) - 1, Map.of(), Set.of());
		assertTrue(plan.getSteps().stream().filter(s -> s.getDay() == 0).allMatch(s -> s.getOption().getLevel() <= 56));
		assertTrue("the one after that does", plan.getSteps().stream().anyMatch(s -> s.getDay() == 1 && s.getOption().getLevel() == 57));
	}

	@Test
	public void lockedPatchesAreLeftOut()
	{
		Plan plan = planner(SpendStyle.FASTEST, 1, 99, Map.of()).plan(account(50), xp(50), Map.of(), Set.of());
		assertTrue(plan.isReached());
		assertFalse(plan.getSteps().stream().anyMatch(s -> s.getSlot().getPlace().startsWith("Fossil")
			|| s.getSlot().getPlace().equals("Lletya") || s.getSlot().getPlace().equals("Nemus Retreat")));
	}

	@Test
	public void guildPatchWaitsForItsLevel()
	{
		Plan plan = planner(SpendStyle.FASTEST, 1, 99, Map.of()).plan(account(60), xp(60), Map.of(), Set.of());
		double first = plan.getSteps().stream().filter(s -> s.getSlot().getPlace().equals("Farming Guild")).findFirst().get().getDay();
		assertTrue("planted at level 60", first > 0);
	}

	@Test
	public void treesAlreadyInTheGroundCount()
	{
		Option magic = pack.options().stream().filter(o -> o.getKey().equals("MAGIC")).findFirst().get();
		String varrock = pack.slots().get(1).getKey();
		Planner planner = planner(SpendStyle.FASTEST, 1, 99, Map.of());
		double without = planner.plan(account(98), xp(99) - 13000, Map.of(), Set.of()).getDays();
		double with = planner.plan(account(98), xp(99) - 13000, Map.of(varrock, new Growing(magic, 0)), Set.of()).getDays();
		assertEquals(0, with, 0);
		assertTrue(without >= 1);
	}

	@Test
	public void slowTreesAreNotCollectedEarly()
	{
		Plan plan = planner(SpendStyle.FASTEST, 1, 99, Map.of()).plan(account(55, Quest.BONE_VOYAGE), xp(55), Map.of(), Set.of());
		double[] days = plan.getSteps().stream().filter(s -> s.getSlot().getPlace().equals("Fossil Island east"))
			.mapToDouble(Plan.Step::getDay).limit(2).toArray();
		// Mahogany takes 85h 20m, so a once-a-day player comes back on day 4.
		assertEquals(4, days[1] - days[0], 0);
	}

	@Test
	public void spendingStyleChangesTheTree()
	{
		Map<Integer, Long> prices = Map.of(ItemID.PLANTPOT_MAGIC_TREE_SAPLING, 67000L, ItemID.PLANTPOT_YEW_SAPLING, 11800L,
			ItemID.PLANTPOT_DRAGONFRUIT_SAPLING, 152000L, ItemID.PLANTPOT_PALM_SAPLING, 15500L, ItemID.PLANTPOT_PAPAYA_SAPLING, 1800L);
		assertEquals("DRAGONFRUIT", planner(SpendStyle.FASTEST, 1, 99, prices).best(FarmingPack.FRUIT, 81).getKey());
		assertEquals("PALM", planner(SpendStyle.BALANCED, 1, 99, prices).best(FarmingPack.FRUIT, 81).getKey());
		assertEquals("PAPAYA", planner(SpendStyle.THRIFTY, 1, 99, prices).best(FarmingPack.FRUIT, 81).getKey());
		assertEquals("MAGIC", planner(SpendStyle.BALANCED, 1, 99, prices).best(FarmingPack.TREE, 75).getKey());
	}

	@Test
	public void buyListTakesOffWhatYouOwn()
	{
		Map<Integer, Long> prices = Map.of(ItemID.PLANTPOT_YEW_SAPLING, 1000L, ItemID.CACTUS_SPINE, 10L);
		Plan plan = planner(SpendStyle.FASTEST, 1, 99, prices).plan(account(60), xp(60), Map.of(), Set.of());
		// 5 tree patches; own 2 saplings, 1 seed and 25 spines.
		BuyList list = new BuyList(plan, 0, Map.of(ItemID.PLANTPOT_YEW_SAPLING, 2, ItemID.YEW_SEED, 1, ItemID.CACTUS_SPINE, 25), prices, true, List.of());
		BuyList.Line yew = list.getLines().stream().filter(l -> l.getNeed().getItemId() == ItemID.PLANTPOT_YEW_SAPLING).findFirst().get();
		BuyList.Line spine = list.getLines().stream().filter(l -> l.getNeed().getItemId() == ItemID.CACTUS_SPINE).findFirst().get();
		assertEquals(2, yew.getMissing());
		assertEquals(25, spine.getMissing());
		assertEquals(2000 + 250, yew.getCost() + spine.getCost());
	}

	@Test
	public void owningTooManyNeverCostsLessThanNothing()
	{
		Plan plan = planner(SpendStyle.FASTEST, 1, 99, Map.of()).plan(account(60), xp(60), Map.of(), Set.of());
		BuyList list = new BuyList(plan, 0, Map.of(ItemID.PLANTPOT_YEW_SAPLING, 500), Map.of(ItemID.PLANTPOT_YEW_SAPLING, 1000L), true, List.of());
		assertTrue(list.getLines().stream().allMatch(l -> l.getMissing() >= 0 && l.getCost() >= 0));
	}

	@Test
	public void unlocksAreRankedByDaysSaved()
	{
		Account account = account(50);
		Planner planner = planner(SpendStyle.FASTEST, 1, 99, Map.of());
		Plan base = planner.plan(account, xp(50), Map.of(), Set.of());
		List<RankedUnlock> ranked = RankedUnlock.rank(pack, planner, base, account, xp(50), Map.of(), Set.of());
		assertEquals(pack.unlocks().size(), ranked.size());
		for (int i = 1; i < ranked.size(); i++)
		{
			assertTrue(ranked.get(i - 1).getDaysSaved() >= ranked.get(i).getDaysSaved());
		}
		assertEquals(Quest.CHILDREN_OF_THE_SUN, ranked.get(0).getUnlock().getNeed().getQuest());
		assertFalse(ranked.stream().filter(r -> r.getUnlock().getNeed().getQuest() == Quest.SONG_OF_THE_ELVES).findFirst().get().canDoNow());
	}

	@Test
	public void questXpWaitsForItsLevel()
	{
		// While Guthix Sleeps needs 65, where its 75,000 XP is worth a day or two of runs.
		// Handing it over at level 15 would look like more than a week.
		Account account = account(15);
		Planner planner = planner(SpendStyle.FASTEST, 1, 99, Map.of());
		Plan base = planner.plan(account, xp(15), Map.of(), Set.of());
		double saved = RankedUnlock.rank(pack, planner, base, account, xp(15), Map.of(), Set.of()).stream()
			.filter(r -> r.getUnlock().getNeed().getQuest() == Quest.WHILE_GUTHIX_SLEEPS).findFirst().get().getDaysSaved();
		assertTrue("saved " + saved, saved <= 2);
	}

	@Test
	public void finishedQuestsAreNotSuggested()
	{
		Account account = account(50, Quest.BONE_VOYAGE);
		Planner planner = planner(SpendStyle.FASTEST, 1, 99, Map.of());
		Plan base = planner.plan(account, xp(50), Map.of(), Set.of());
		assertFalse(RankedUnlock.rank(pack, planner, base, account, xp(50), Map.of(), Set.of()).stream()
			.anyMatch(r -> r.getUnlock().getNeed().getQuest() == Quest.BONE_VOYAGE));
	}

	@Test
	public void startedIsEnoughOnlyWhereItSaysSo()
	{
		Account started = new Account(Map.of(), Map.of(Quest.MOURNINGS_END_PART_I, QuestState.IN_PROGRESS,
			Quest.BONE_VOYAGE, QuestState.IN_PROGRESS), false);
		assertTrue(Need.started(Quest.MOURNINGS_END_PART_I).isMet(started));
		assertFalse(Need.quest(Quest.BONE_VOYAGE).isMet(started));
	}

	@Test
	public void skippingEverythingDoesNotHang()
	{
		Set<String> all = new HashSet<>();
		pack.slots().forEach(s -> all.add(s.getKey()));
		assertFalse(planner(SpendStyle.FASTEST, 3, 99, Map.of()).plan(account(50), xp(50), Map.of(), all).isReached());
	}

	@Test
	public void aCheaperTreeCanBePicked()
	{
		Planner free = planner(SpendStyle.FASTEST, 1, 99, Map.of());
		Picks picks = new Picks(null);
		Picks.Choice choice = picks.choice(pack, free, FarmingPack.FRUIT, 85);
		assertEquals("DRAGONFRUIT", choice.getNow().getKey());
		assertFalse(choice.isPicked());
		assertEquals(null, choice.getBetter());

		picks.set(FarmingPack.FRUIT, choice.asPick(choice.getCheaper()));
		picks = new Picks(picks.save());
		choice = picks.choice(pack, free, FarmingPack.FRUIT, 85);
		assertEquals("PALM", choice.getNow().getKey());
		assertTrue(choice.isPicked());
		assertEquals("PAPAYA", choice.getCheaper().getKey());
		Planner planner = new Planner(picks.narrow(pack, 85), Map.of(), SpendStyle.FASTEST, 1, 99);
		assertEquals("PALM", planner.best(FarmingPack.FRUIT, 85).getKey());
		assertEquals("other trees are left alone", "MAGIC", planner.best(FarmingPack.TREE, 85).getKey());
		assertTrue(planner.plan(account(85), xp(85), Map.of(), Set.of()).getSteps().stream().noneMatch(s -> s.getOption().getKey().equals("DRAGONFRUIT")));

		picks.set(FarmingPack.FRUIT, choice.asPick(choice.getBetter()));
		assertEquals("back to what the plan says", "", picks.save());
	}

	@Test
	public void aPickThatCantBePlantedYetIsIgnored()
	{
		Picks picks = new Picks("FRUIT_TREE:PALM,nonsense");
		Planner planner = new Planner(picks.narrow(pack, 50), Map.of(), SpendStyle.FASTEST, 1, 99);
		assertEquals("CURRY", planner.best(FarmingPack.FRUIT, 50).getKey());
		assertEquals(null, new Picks(null).choice(pack, planner, FarmingPack.TREE, 20));
	}

	@Test
	public void packDataIsSound()
	{
		Set<String> keys = new HashSet<>();
		pack.slots().forEach(s -> assertTrue("two patches share " + s.getKey(), keys.add(s.getKey())));
		assertEquals(24, pack.slots().size());
		assertEquals(7, pack.slots().stream().filter(s -> s.getKind().equals(FarmingPack.TREE)).count());
		assertEquals(7, pack.slots().stream().filter(s -> s.getKind().equals(FarmingPack.FRUIT)).count());
		assertEquals(5, pack.slots().stream().filter(s -> s.getKind().equals(FarmingPack.HARDWOOD)).count());
		Map<String, Option> last = new java.util.HashMap<>();
		for (Option o : pack.options())
		{
			Option before = last.put(o.getKind(), o);
			assertTrue(o.getName(), before == null || before.getXp() < o.getXp() && before.getLevel() < o.getLevel());
		}
	}

	private static long at(SkillPack pack, int level)
	{
		return pack.slots().stream().filter(s -> pack.levelAt(s, level) >= s.getLevel()).count();
	}

	@Test
	public void aGardenPieOpensTheGuildThreeLevelsEarly()
	{
		SkillPack pies = GardenPie.on(pack);
		assertEquals("too early", at(pack, 81), at(pies, 81));
		assertEquals("the fruit tree and the celastrus", at(pack, 82) + 2, at(pies, 82));
		assertEquals("the same at 85", at(pack, 85), at(pies, 85));
		assertEquals("the tree patch at 65", at(pack, 62) + 1, at(pies, 62));
		assertEquals(null, new Planner(pies, Map.of(), SpendStyle.FASTEST, 1, 99).best(FarmingPack.CELASTRUS, 81));
		assertEquals("CELASTRUS", new Planner(pies, Map.of(), SpendStyle.FASTEST, 1, 99).best(FarmingPack.CELASTRUS, 82).getKey());
		assertEquals("only that one is planted early", "PALM", new Planner(pies, Map.of(), SpendStyle.FASTEST, 1, 99).best(FarmingPack.FRUIT, 80).getKey());
		assertEquals("picks keep it", "CELASTRUS", new Planner(new Picks(null).narrow(pies, 82), Map.of(), SpendStyle.FASTEST, 1, 99).best(FarmingPack.CELASTRUS, 82).getKey());
		List<Integer> useful = IntStream.rangeClosed(1, 99).filter(GardenPie::isUseful).boxed().collect(Collectors.toList());
		assertEquals(List.of(62, 63, 64, 82, 83, 84), useful);
		Slot fruit = pack.slots().stream().filter(s -> s.getLevel() == 85).findFirst().get();
		assertEquals("no level to spare", 2, GardenPie.count(fruit, 82));
		assertEquals(1, GardenPie.count(fruit, 84));
	}

	@Test
	public void aGardenPieAlsoGetsAHarderContract()
	{
		assertTrue(GardenPie.isNeeded(CropPack.JANE, 84));
		assertTrue(GardenPie.isNeeded(CropPack.JANE, 62));
		assertEquals(85, GardenPie.opens(CropPack.JANE, 84));
		assertEquals("no level to spare", 2, GardenPie.count(CropPack.JANE, 82));
		for (int level : new int[]{45, 61, 65, 81, 85, 99})
		{
			assertEquals("level " + level, false, GardenPie.isNeeded(CropPack.JANE, level));
		}
	}

	@Test
	public void farmRunsUseWhatWasBuilt()
	{
		assertEquals("nothing to add", Map.of(), House.settings(k -> null, Set.of("Ornate pool", "Mounted glory")));
		Map<String, Object> fresh = House.settings(k -> null, Set.of("Fancy jewellery box", "Spirit tree"));
		assertEquals(Map.of("usePoh", true, "useTeleportationPortalsPoh", false, "usePohMountedItems", false, "usePohSpiritTree", true, "pohJewelleryBoxTier", "Fancy"), fresh);
		assertTrue(House.read(k -> fresh.containsKey(k) ? fresh.get(k).toString() : null).isUsed());
		Map<String, String> ticked = Map.of("usePoh", "true", "pohNexusPortals", "[\"VARROCK\"]", "pohJewelleryBoxTier", "ORNATE");
		assertEquals("what the player ticked stays", Map.of("usePohSpiritTree", true, "pohJewelleryBoxTier", "Ornate"), House.settings(ticked::get, Set.of("Spirit tree")));
	}

	@Test
	public void magicRootsGoUpEveryEightLevels()
	{
		assertEquals(List.of(1, 1, 2, 3, 4), IntStream.of(75, 82, 83, 91, 99).mapToObj(FarmingPack::magicRoots).collect(Collectors.toList()));
	}

	@Test
	public void whatIsNoticedAtHome()
	{
		assertEquals("Ornate jewellery box", House.travelBy("ornate jewellery box"));
		assertEquals("Spirit tree", House.travelBy("spirit tree"));
		assertEquals("Spirit tree", House.travelBy("spiritual fairy tree"));
		for (String other : List.of("", "portal", "jewellery box space", "spirit tree space", "varrock portal"))
		{
			assertNull(other, House.travelBy(other));
		}
	}
}
