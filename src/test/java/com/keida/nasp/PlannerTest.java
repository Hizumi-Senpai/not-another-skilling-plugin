package com.keida.nasp;

import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.CropPack;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
import com.keida.nasp.making.Craft;
import com.keida.nasp.making.MakePlan;
import com.keida.nasp.making.Recipe;
import com.keida.nasp.making.Upgrade;
import java.awt.Canvas;
import java.awt.event.KeyEvent;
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
	public void everythingToMakeAddsUp()
	{
		for (com.keida.nasp.making.Craft craft : com.keida.nasp.making.Craft.values())
		{
			List<com.keida.nasp.making.Recipe> recipes = com.keida.nasp.making.Recipe.of(craft);
			// Herblore starts at 3, which is where its quest leaves off.
			int from = craft == com.keida.nasp.making.Craft.HERBLORE ? 3 : 1;
			assertTrue(craft + " has something to start with", recipes.stream().anyMatch(r -> r.getLevel() <= from && r.getMissing(Map.of()) == null));
			for (com.keida.nasp.making.Recipe recipe : recipes)
			{
				int slots = MakePlan.load(recipe, recipe.getLoad(), List.of()).stream().mapToInt(s -> s.isStacking() ? 1 : s.getQuantity()).sum();
				assertTrue(recipe.getName() + " fits in one inventory: " + slots, slots <= 28);
				assertTrue(recipe.getName(), recipe.getXp() > 0 && recipe.getRate() > 0);
			}
			com.keida.nasp.making.MakePlan plan = new com.keida.nasp.making.MakePlan(recipes, net.runelite.api.Experience.getXpForLevel(from), 99, SpendStyle.FASTEST, Map.of(), null);
			assertEquals(craft + " goes all the way", 99, plan.getLegs().get(plan.getLegs().size() - 1).to);
		}
	}

	@Test
	public void furnitureKnowsItsRoom()
	{
		for (com.keida.nasp.making.Recipe recipe : com.keida.nasp.making.Recipe.of(com.keida.nasp.making.Craft.CONSTRUCTION))
		{
			assertTrue(recipe.getName(), recipe.isContract() || recipe.getRoom() != null && recipe.getSpots().size() > 1);
		}
		assertEquals("Build the oak larder in your kitchen, take it out and build it again", com.keida.nasp.making.Recipe.of(com.keida.nasp.making.Craft.CONSTRUCTION).stream()
			.filter(r -> r.getName().equals("Oak larder")).map(r -> r.getCraft().describe(r)).findFirst().orElse(""));
		assertEquals("Taverley", 2893, com.keida.nasp.making.Craft.houseIn(2).x);
		assertEquals("Rimmington when it can't be told", 2953, com.keida.nasp.making.Craft.houseIn(7).x);
	}

	@Test
	public void theHouseBuildsUp()
	{
		com.keida.nasp.making.Upgrade pool = com.keida.nasp.making.Upgrade.best("POOL");
		assertEquals("Ornate pool", pool.getName());
		com.keida.nasp.making.Boost saw = com.keida.nasp.making.Boost.SAW;
		com.keida.nasp.making.Boost tea = com.keida.nasp.making.Boost.TEA;
		com.keida.nasp.making.Boost stew = com.keida.nasp.making.Boost.STEW;
		assertEquals("no boosts", 90, pool.getLevel(Set.of()));
		assertEquals("90 with a saw", 87, pool.getLevel(Set.of(saw)));
		assertEquals("90 with a saw and tea", 84, pool.getLevel(Set.of(saw, tea)));
		assertEquals("90 with a saw and a stew", 82, pool.getLevel(Set.of(saw, stew)));
		assertEquals("a fairy ring takes no saw", 82, com.keida.nasp.making.Upgrade.best("RING").getLevel(Set.of(saw, tea)));
		assertEquals("no trimmed cups at 42", 42, com.keida.nasp.making.Upgrade.best("GLORY").getLevel(Set.of(saw, tea)));
		assertEquals("the saw alone", 44, com.keida.nasp.making.Upgrade.best("GLORY").getLevel(Set.of(saw)));
		assertTrue("tea or stew", tea.isInsteadOf(stew) && stew.isInsteadOf(tea) && !saw.isInsteadOf(tea) && !tea.isInsteadOf(saw));
		com.keida.nasp.making.Upgrade first = com.keida.nasp.making.Upgrade.left("POOL", List.of()).get(0);
		assertEquals("a saw doesn't help with the garden for it", 65, first.getLevel(Set.of(saw)));
		assertEquals("a stew does", 60, first.getLevel(Set.of(saw, stew)));
		assertEquals("80 for the gallery, with trimmed cups", 77, com.keida.nasp.making.Upgrade.left("BOX", List.of()).get(0).getLevel(Set.of(saw, tea)));
		List<String> built = com.keida.nasp.making.Upgrade.builtIn(Set.of("frozen fancy pool of rejuvenation", "portal nexus", "33409", "spirit tree space"));
		assertEquals("only the last pool", 1, com.keida.nasp.making.Upgrade.left("POOL", built).size());
		assertEquals("the nexus by its number", "Crystalline nexus", com.keida.nasp.making.Upgrade.left("NEXUS", built).get(0).getName());
		assertEquals("a space is not a tree", 1, com.keida.nasp.making.Upgrade.left("TREE", built).size());
		com.keida.nasp.making.Recipe glory = com.keida.nasp.making.Upgrade.best("GLORY").getRecipe();
		assertTrue(glory.isForHouse());
		assertEquals("quest hall", glory.getRoom());
		assertEquals(Set.of(15394), glory.getSpots());
		com.keida.nasp.making.MakePlan plan = new com.keida.nasp.making.MakePlan(List.of(), 0, 1, SpendStyle.FASTEST, Map.of(), null);
		plan.buildFirst(glory, 41, 1);
		assertEquals("one of it", 1, plan.getLegs().get(0).count);
		assertEquals("a kitchen by what's in it", com.keida.nasp.making.Room.KITCHEN, com.keida.nasp.making.Room.of("kitchen"));
		assertTrue(com.keida.nasp.making.Room.KITCHEN.isIn(Set.of("larder space", "15403")) && !com.keida.nasp.making.Room.KITCHEN.isIn(Set.of("bookcase space", "4521")));
		assertTrue(Packing.isFound("Gold leaf", "lea"));
		assertFalse(Packing.isFound("Gold leaf", ""));
	}

	@Test
	public void teaIsMadeOneStepAtATime()
	{
		int kettle = net.runelite.api.gameval.ItemID.POH_KETTLE_EMPTY;
		int cup = net.runelite.api.gameval.ItemID.POH_CHINACUP_EMPTY;
		int pot = net.runelite.api.gameval.ItemID.POH_TEAPOT_PORCELAIN_EMPTY;
		int leaves = net.runelite.api.gameval.ItemID.POH_TEAPOT_PORCELAIN_LEAVES;
		assertTrue(Tea.next(Map.of()).startsWith("Take a kettle"));
		assertEquals("Take tea leaves from your larder", Tea.next(Map.of(kettle, 1, cup, 1, pot, 1)));
		assertEquals("Use the kettle on the sink", Tea.next(Map.of(kettle, 1, cup, 1, leaves, 1)));
		assertEquals("only the kettle, and nothing of what's built after", Set.of(kettle), Tea.use("Use the kettle on the sink."));
		assertEquals("the kettle is on the stove", "Take the kettle off the stove once it boils", Tea.next(Map.of(cup, 1, leaves, 1)));
		assertTrue(Tea.next(Map.of(net.runelite.api.gameval.ItemID.POH_CHINACUP_TEA, 1)).startsWith("Drink"));
	}

	@Test
	public void aDemonButlerTakesTheOtherOnesPlace()
	{
		assertEquals("what fits next to the tools", 24, Servant.DEMON.getCarries());
		assertEquals(20, Servant.BUTLER.getCarries());
		assertTrue(Servant.isLetGo("Very well, you no longer<br>have a servant."));
		assertFalse(Servant.isLetGo("You already have a servant."));
		assertFalse(Servant.isLetGo(null));
		assertEquals(Servant.DEMON, Servant.paid(10_000));
	}

	@Test
	public void servantsAskForTheirPay()
	{
		assertTrue(Servant.isAskingForPay("If you do not pay me I will have to give<br>you my notice, sir. My fee is 5,000 coins.", List.of()));
		assertTrue(Servant.isAskingForPay("Thou must render unto me the 10,000 coins<br>that are due me!", List.of()));
		assertTrue(Servant.isAskingForPay(null, List.of("Select an option", "I'll pay you later.", "You're fired!")));
		assertFalse(Servant.isAskingForPay("Your goods, sir.", List.of("Select an option", "Go to the bank...")));
		assertFalse(Servant.isAskingForPay(null, List.of()));
	}

	@Test
	public void servantsAreAskedForTheRightPlanks()
	{
		int oak = net.runelite.api.gameval.ItemID.PLANK_OAK;
		assertEquals(Set.of(1), Servant.answer(List.of("Select an option", "Go to the bank...", "Go to the sawmill...", "You're fired!"), oak, 20));
		assertEquals(Set.of(2), Servant.answer(List.of("Select an option", "Wooden planks", "Oak planks", "Teak planks"), oak, 20));
		assertEquals("their pay", Set.of(1), Servant.answer(List.of("Select an option", "Okay, here's 10,000 coins.", "I'll pay you later.", "You're fired!"), oak, 20));
		assertEquals(Set.of(), Servant.answer(List.of("Select an option", "Serve drinks please."), oak, 20));
		assertEquals("the same again", Set.of(1), Servant.answer(List.of("Repeat last task?", "Fetch from bank: 20 x Oak plank", "Something else..."), oak, 20));
		assertEquals("a better servant brings more", Set.of(2), Servant.answer(List.of("Repeat last task?", "Fetch from bank: 20 x Oak plank", "Something else..."), oak, 24));
		assertEquals("too many is fine", Set.of(1), Servant.answer(List.of("Repeat last task?", "Fetch from bank: 24 x Oak plank", "Something else..."), oak, 23));
		assertEquals("the wrong planks", Set.of(2), Servant.answer(List.of("Repeat last task?", "Fetch from bank: 24 x Teak plank", "Something else..."), oak, 24));
		assertEquals("two larders while he's out", 2, Servant.DEMON.getSpare(6));
		assertEquals("one for someone who takes their time", 1, Servant.DEMON.getSpare(10));
		assertEquals("the butler is slower", 3, Servant.BUTLER.getSpare(6));
	}

	@Test
	public void whatIsNotSoldSaysWhereItComesFrom()
	{
		Upgrade ring = Upgrade.best("RING");
		assertTrue(Upgrade.howToGet(ring.getUnsold(Map.of())).contains("Zanaris"));
		assertEquals("they have it", null, ring.getUnsold(Map.of(ItemID.POH_FAIRY_ENCHANTMENT, 1)));
		assertEquals("all of it is sold", null, Upgrade.best("POOL").getUnsold(Map.of()));
		assertTrue("one space for both", ring.isPlanted() && Upgrade.best("TREE").isPlanted() && !Upgrade.best("POOL").isPlanted());
		assertEquals("a watering can and no saw", List.of(ItemID.WATERING_CAN_0), ring.getRecipe().getTools().stream().map(com.keida.nasp.core.Supply::getItemId).collect(Collectors.toList()));
		assertEquals("an achievement gallery", com.keida.nasp.making.Room.ACHIEVEMENT_GALLERY.getWithArticle());
	}

	@Test
	public void aPartCanStopEarly()
	{
		assertEquals(List.of("Restoration pool", "Revitalisation pool"), Upgrade.left("POOL:2", Set.of()).stream().map(Upgrade::getName).collect(Collectors.toList()));
		assertEquals("already further than that", 0, Upgrade.left("POOL:2", Set.of("Fancy pool")).size());
		assertEquals("Gilded nexus", Upgrade.best("NEXUS:2").getName());
		assertEquals("all of it goes by its own name", "NEXUS", Upgrade.stopAt("NEXUS", 3));
		assertEquals("NEXUS:1", Upgrade.stopAt("NEXUS", 1));
		assertTrue(Upgrade.stopAt("NEXUS", 0) == null && Upgrade.stopAt("NEXUS", 4) == null && Upgrade.isFor("NEXUS:2", "NEXUS"));
	}

	@Test
	public void nexusTeleportsCostAThousandCasts()
	{
		List<Upgrade> teleports = Upgrade.teleports();
		assertEquals("by Magic level", teleports.stream().map(Upgrade::getMagic).sorted().collect(Collectors.toList()), teleports.stream().map(Upgrade::getMagic).collect(Collectors.toList()));
		assertTrue("not something to build", Upgrade.parts().stream().noneMatch(p -> p.startsWith("TELE")));
		assertTrue("only whole thousands of things that stack", teleports.stream().flatMap(t -> t.getMaterials().stream()).allMatch(m -> m.getQuantity() % 1000 == 0));
		Upgrade ardougne = teleports.stream().filter(t -> t.getPortal().equals("ARDOUGNE")).findFirst().get();
		assertEquals(Quest.PLAGUE_CITY, ardougne.getQuest());
		assertTrue(ardougne.isForFarming() && ardougne.getRecipe().isTeleport() && !Upgrade.best("NEXUS").getRecipe().isTeleport());
		teleports.forEach(Upgrade::getQuest);
		assertEquals(4, Upgrade.fits(Set.of("Marble nexus")));
		assertEquals(0, Upgrade.fits(Set.of("Varrock teleport")));
	}

	@Test
	public void farmRunsUseWhatWasBuilt()
	{
		assertEquals("nothing to add", Map.of(), House.settings(k -> null, Set.of("Ornate pool", "Mounted glory")));
		Map<String, Object> fresh = House.settings(k -> null, Set.of("Fancy jewellery box", "Spirit tree"));
		assertEquals(Map.of("usePoh", true, "useTeleportationPortalsPoh", false, "usePohMountedItems", false, "usePohSpiritTree", true, "pohJewelleryBoxTier", "Fancy"), fresh);
		assertTrue(House.read(k -> fresh.containsKey(k) ? fresh.get(k).toString() : null).isUsed());
		assertFalse("no portals that aren't there", House.read(k -> fresh.containsKey(k) ? fresh.get(k).toString() : null).hasPortal("VARROCK"));
		Map<String, String> ticked = Map.of("usePoh", "true", "pohNexusPortals", "[\"VARROCK\"]", "pohJewelleryBoxTier", "ORNATE");
		assertEquals("what the player ticked stays", Map.of("usePohSpiritTree", true, "pohJewelleryBoxTier", "Ornate"), House.settings(ticked::get, Set.of("Spirit tree")));
		assertTrue(House.read(ticked::get).hasPortal("VARROCK"));
	}

	@Test
	public void magicRootsGoUpEveryEightLevels()
	{
		assertEquals(List.of(1, 1, 2, 3, 4), IntStream.of(75, 82, 83, 91, 99).mapToObj(FarmingPack::magicRoots).collect(Collectors.toList()));
	}

	@Test
	public void aButlerNeedsTwoBedroomsWithABed()
	{
		List<Upgrade> beds = Upgrade.left(Upgrade.BED, Set.of());
		assertEquals(List.of("bedroom", "second bedroom"), beds.stream().map(u -> u.getRoom().getLabel()).collect(Collectors.toList()));
		assertFalse("not something to pick", Upgrade.parts().stream().anyMatch(Upgrade::isForServant));
		assertEquals("dining room", Upgrade.left(Upgrade.BELL, Set.of()).get(0).getRoom().getLabel());
		assertEquals("a better one is fine too", 0, Upgrade.left(Upgrade.BELL, Upgrade.builtIn(Set.of("13308"))).size());
		assertEquals("one bed is there", 1, Upgrade.left(Upgrade.BED, Upgrade.builtIn(Set.of("bed 1"))).size());
		assertEquals("both", 0, Upgrade.left(Upgrade.BED, Upgrade.builtIn(Set.of("bed 1", "bed 2"))).size());
		assertTrue(com.keida.nasp.making.Room.BEDROOM.isIn(Set.of("bedroom")) && !com.keida.nasp.making.Room.SECOND_BEDROOM.isIn(Set.of("bedroom")));
		Recipe hire = Recipe.hire("Butler", 40, 5_000);
		assertTrue(hire.isHiring() && hire.isForHouse());
		assertEquals(5_000, MakePlan.load(hire, 1, List.of()).stream().filter(s -> s.getItemId() == ItemID.COINS).findFirst().get().getQuantity());
	}

	@Test
	public void theRightRowInTheFurnitureMenuIsFound()
	{
		assertEquals(0, DestinationOverlay.rowOf(List.of("Wooden larder", "Oak larder", "Teak larder"), "Wooden larder"));
		assertEquals(1, DestinationOverlay.rowOf(List.of("Wooden larder", "Oak larder", "Teak larder"), "Oak larder"));
		assertEquals("the first of several", 0, DestinationOverlay.rowOf(List.of("Crafting table 1", "Crafting table 2"), "Crafting table"));
		assertEquals("in other words", 1, DestinationOverlay.rowOf(List.of("Pool of Revitalisation", "Pool of Restoration"), "Restoration pool"));
		assertEquals("the menu for something else", -1, DestinationOverlay.rowOf(List.of("Wooden shelves 1", "Wooden shelves 2"), "Wooden larder"));
		assertEquals(2, DestinationOverlay.rowOf(List.of("Parlour 1,000 coins", "Garden", "Kitchen 5,000 coins"), "kitchen"));
	}

	@Test
	public void anInventoryLeavesRoomForTheTeleports()
	{
		Recipe table = Recipe.of(Craft.CONSTRUCTION).stream().filter(r -> r.getName().equals("Crafting table")).findFirst().get();
		List<Supply> along = List.of(Supply.stacking(ItemID.POH_TABLET_TELEPORTTOHOUSE, "Teleport to house", 5), new Supply(ItemID.RING_OF_WEALTH_5, "Ring of wealth", 1), Supply.stacking(ItemID.COINS, "Coins", 10_000));
		assertEquals(24, MakePlan.load(table, 25, List.of()).get(2).getQuantity());
		assertEquals(20, MakePlan.load(table, 25, along).get(5).getQuantity());
	}

	@Test
	public void onePicksWhatIsOutlinedAndNothingElse()
	{
		BuildKey key = new BuildKey();
		assertEquals("no menu", "1 1 1", press(key, '1'));
		key.want(2);
		assertEquals("oak larder", "2 2 2", press(key, '1'));
		assertEquals("any other key is left alone", "3 3 3", press(key, '3'));
		KeyEvent pad = new KeyEvent(new Canvas(), KeyEvent.KEY_PRESSED, 1, 0, KeyEvent.VK_NUMPAD1, '1');
		key.keyPressed(pad);
		assertEquals("on the number pad", '2', pad.getKeyCode());
		key.want(12);
		assertEquals("those don't have a number", "1 1 1", press(key, '1'));
		key.want(5);
		KeyEvent held = event(KeyEvent.KEY_PRESSED, '1');
		key.keyPressed(held);
		key.want(0);
		KeyEvent again = event(KeyEvent.KEY_PRESSED, '1');
		key.keyPressed(again);
		assertEquals("held until the menu is gone", "5 1", (char) held.getKeyCode() + " " + (char) again.getKeyCode());
	}

	private static KeyEvent event(int kind, char key)
	{
		return new KeyEvent(new Canvas(), kind, 1, 0, kind == KeyEvent.KEY_TYPED ? KeyEvent.VK_UNDEFINED : key, key);
	}

	private static String press(BuildKey key, char pressed)
	{
		KeyEvent down = event(KeyEvent.KEY_PRESSED, pressed);
		KeyEvent typed = event(KeyEvent.KEY_TYPED, pressed);
		KeyEvent up = event(KeyEvent.KEY_RELEASED, pressed);
		key.keyPressed(down);
		key.keyTyped(typed);
		key.keyReleased(up);
		return (char) down.getKeyCode() + " " + typed.getKeyChar() + " " + (char) up.getKeyCode();
	}
}
