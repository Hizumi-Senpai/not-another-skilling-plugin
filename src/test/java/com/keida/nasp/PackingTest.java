package com.keida.nasp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.PatchReader;
import com.keida.nasp.farming.PatchReading;
import com.keida.nasp.farming.Teleport;
import com.keida.nasp.hunter.BirdHouses;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class PackingTest
{
	private static final int SAPLING = ItemID.PLANTPOT_YEW_SAPLING;
	private static final int SPINE = ItemID.CACTUS_SPINE;
	private final FarmingPack pack = new FarmingPack();
	private final Option yew = pack.options().stream().filter(o -> o.getKey().equals("YEW")).findFirst().get();
	/** Two yews: 2 saplings and 20 cactus spines. */
	private final List<Option> planting = List.of(yew, yew);

	private Packing packing(Map<Integer, Integer> carried, Map<Integer, Integer> owned, boolean checked, boolean canBuy)
	{
		return new Packing(planting, List.of(), carried, owned, checked, canBuy, Map.of(SAPLING, 1000L, SPINE, 10L));
	}

	@Test
	public void buysForTheOtherTripsToo()
	{
		Option oak = pack.options().stream().filter(o -> o.getKey().equals("OAK")).findFirst().get();
		Packing first = packing(Map.of(), Map.of(SAPLING, 2, SPINE, 15), true, true);
		Packing all = new Packing(List.of(yew, yew, yew, oak), List.of(), Map.of(), Map.of(SAPLING, 2, SPINE, 15), true, true, Map.of(SAPLING, 1000L, SPINE, 10L));
		first.buyAlso(all);
		assertEquals(Packing.Step.BUY, first.getStep());
		assertEquals(List.of(1, 15, 1, 1), first.getTodo().stream().map(first::amount).collect(Collectors.toList()));
		assertEquals(1000 + 150, first.getCost());
		assertEquals("only this trip's come out of the bank", List.of(2, 15), first.getToTake().stream().map(Packing.Line::getTakeNow).collect(Collectors.toList()));

		Packing ready = packing(Map.of(SAPLING, 2, SPINE, 20), Map.of(SAPLING, 3, SPINE, 30), true, true);
		ready.buyAlso(new Packing(List.of(yew, yew, yew), List.of(), Map.of(), Map.of(SAPLING, 3, SPINE, 30), true, true, Map.of()));
		assertEquals("nothing's missing", Packing.Step.READY, ready.getStep());
	}

	@Test
	public void bankThenBuyThenTakeThenGo()
	{
		Packing first = packing(Map.of(), Map.of(SAPLING, 1), false, true);
		assertEquals(Packing.Step.CHECK, first.getStep());
		assertTrue("so the Exchange's bank is the one to use", first.isShort());

		Packing buy = packing(Map.of(), Map.of(SAPLING, 1), true, true);
		assertEquals(Packing.Step.BUY, buy.getStep());
		assertEquals(1000 + 200, buy.getCost());
		assertEquals(2, buy.getTodo().size());
		assertEquals(1, buy.amount(buy.getTodo().get(0)));
		assertEquals(20, buy.amount(buy.getTodo().get(1)));

		Packing take = packing(Map.of(SAPLING, 1, SPINE, 20), Map.of(SAPLING, 2, SPINE, 20), true, true);
		assertEquals(Packing.Step.TAKE, take.getStep());
		assertEquals(1, take.getTodo().size());
		assertEquals(1, take.amount(take.getTodo().get(0)));

		assertEquals(Packing.Step.READY, packing(Map.of(SAPLING, 2, SPINE, 20), Map.of(SAPLING, 2, SPINE, 20), true, true).getStep());
	}

	@Test
	public void whatGoesBackInTheBankIsNoticed()
	{
		Map<Integer, Integer> owned = Map.of(SAPLING, 2, SPINE, 20);
		Packing ready = packing(owned, owned, true, true);
		Packing banked = packing(Map.of(), owned, true, true);
		assertTrue("all of it", banked.isPutBack(ready));
		assertTrue("one of them", packing(Map.of(SAPLING, 2), owned, true, true).isPutBack(ready));
		assertFalse("nothing went back", ready.isPutBack(ready));
		assertFalse("it was never taken", banked.isPutBack(banked));
		assertFalse("taking more", packing(Map.of(SAPLING, 2), owned, true, true).isPutBack(banked));
		assertFalse("it isn't in the bank either", packing(Map.of(), Map.of(), true, true).isPutBack(ready));
	}

	@Test
	public void notedSaplingsAreSwappedAtABanker()
	{
		Map<Integer, Integer> spines = Map.of(SPINE, 20);
		Packing noted = packing(spines, Map.of(SAPLING, 10, SPINE, 20), true, true).withNotes(Map.of(SAPLING, 10));
		assertEquals("they're not ready to plant", Packing.Step.TAKE, noted.getStep());
		assertEquals("Use the noted saplings on a banker", noted.getTodoText());
		assertTrue(noted.getTodo().get(0).isSwap());

		Packing both = packing(Map.of(), Map.of(SAPLING, 10, SPINE, 20), true, true).withNotes(Map.of(SAPLING, 10));
		assertEquals("the spines still have to come out", "Take these out", both.getTodoText());
		assertTrue(both.getTodo().get(0).isSwap());
		assertFalse("notes are fine for a gardener", both.getTodo().get(1).isSwap());

		assertEquals("Yew sapling</br>Yours are noted. Deposit them, then take 2", BankLabels.hover(noted.getTodo().get(0), false, false));

		Packing banked = packing(spines, Map.of(SAPLING, 13, SPINE, 20), true, true).withNotes(Map.of(SAPLING, 10));
		assertEquals("the bank has three real ones", "Take these out", banked.getTodoText());
		assertFalse(banked.getTodo().get(0).isSwap());
		assertTrue("one isn't enough", packing(spines, Map.of(SAPLING, 11, SPINE, 20), true, true).withNotes(Map.of(SAPLING, 10)).getTodo().get(0).isSwap());

		Packing swapped = packing(Map.of(SAPLING, 2, SPINE, 20), Map.of(SAPLING, 10, SPINE, 20), true, true).withNotes(Map.of(SAPLING, 8));
		assertEquals(Packing.Step.READY, swapped.getStep());
		assertFalse(swapped.getLines().get(0).isSwap());
	}

	@Test
	public void toolsAreTakenAndBoughtLikeAnythingElse()
	{
		List<Supply> tools = List.of(new Supply(ItemID.SPADE, "Spade", 1), new Supply(ItemID.RAKE, "Rake", 1));
		Map<Integer, Integer> plants = Map.of(SAPLING, 2, SPINE, 20);
		Packing noRake = new Packing(planting, tools, plants, Map.of(SAPLING, 2, SPINE, 20, ItemID.SPADE, 2), true, true, Map.of());
		assertEquals(Packing.Step.BUY, noRake.getStep());
		assertEquals("Rake", noRake.getTodo().get(0).need.getName());
		assertEquals(List.of(SAPLING, SPINE, ItemID.SPADE, ItemID.RAKE), noRake.getItems());

		Packing take = new Packing(planting, tools, plants, Map.of(SAPLING, 2, SPINE, 20, ItemID.SPADE, 2, ItemID.RAKE, 1), true, true, Map.of());
		assertEquals(Packing.Step.TAKE, take.getStep());
		assertEquals(2, take.getTodo().size());
	}

	@Test
	public void paymentsAreTakenAsNotesToSaveSlots()
	{
		Option oak = pack.options().get(0);
		int sapling = ItemID.PLANTPOT_OAK_SAPLING;
		int basket = ItemID.BASKET_TOMATO_5;
		List<Supply> tools = List.of(new Supply(ItemID.SPADE, "Spade", 1), new Supply(ItemID.COINS, "Coins", 1000));
		Map<Integer, Integer> bank = Map.of(sapling, 20, basket, 20, ItemID.SPADE, 2, ItemID.COINS, 5000);
		// The player's own bank: six oak patches, 20 of each in stock.
		Packing p = new Packing(List.of(oak, oak, oak, oak, oak, oak), tools, Map.of(), bank, true, true, Map.of());
		assertEquals(Packing.Step.TAKE, p.getStep());
		assertEquals(List.of(6, 6, 1, 1000), p.getToTake().stream().map(Packing.Line::getTakeNow).collect(Collectors.toList()));
		assertFalse(p.getToTake().get(0).noted);
		assertTrue(p.getToTake().get(1).noted);
		assertEquals("6 saplings, notes, spade, coins", 9, p.getSlots());
		assertEquals(0, p.getSlotsToClear(9));
		assertEquals(4, p.getSlotsToClear(5));

		// Coins and notes already carried don't need another slot.
		Packing half = new Packing(List.of(oak, oak), tools, Map.of(ItemID.COINS, 10, basket, 1), bank, true, true, Map.of());
		assertEquals(3, half.getSlotsToClear(0));
	}

	@Test
	public void whatToTakeAsNotesIsApart()
	{
		int[] spots = BankTab.spread(List.of(1, 2, 3, 4, 5), List.of(6, 7));
		assertEquals("a heading, four rows, another heading, then two more", 64, spots.length);
		assertEquals(5, spots[24]);
		assertEquals(6, spots[48]);
		assertEquals(7, spots[50]);

		Packing list = packing(Map.of(), Map.of(SAPLING, 2, SPINE, 20), true, true);
		assertEquals("Note is off", List.of(SAPLING, SPINE), order(list, false));
		assertEquals("Note is on", List.of(SPINE, SAPLING), order(list, true));
		assertEquals("the saplings are out", List.of(SPINE, SAPLING), order(packing(Map.of(SAPLING, 2), Map.of(SAPLING, 2, SPINE, 20), true, true), false));
		assertEquals("all out", List.of(SAPLING, SPINE), order(packing(Map.of(SAPLING, 2, SPINE, 20), Map.of(SAPLING, 2, SPINE, 20), true, true), true));
		Packing.Line sapling = list.getLines().get(0);
		Packing.Line spines = list.getLines().get(1);
		assertTrue("noted saplings can't be planted", sapling.isWrongWay(true, false));
		assertFalse(sapling.isWrongWay(false, false));
		assertTrue("20 spines don't fit", spines.isWrongWay(false, false));
		assertFalse(spines.isWrongWay(true, false));
		assertFalse("seeds stack either way", new Packing.Line(Supply.stacking(ItemID.RANARR_SEED, "Ranarr seed", 9), 0, 9, 0, false, false).isWrongWay(true, true));
		assertFalse("nothing left to take", new Packing.Line(new Supply(SAPLING, "Yew sapling", 2), 2, 9, 0, false, false).isWrongWay(true, false));
		assertTrue(BankLabels.hover(spines, false, true).contains("Turn on Note"));
		assertTrue(BankLabels.hover(sapling, false, true).contains("Turn off Note"));
		assertNull(BankLabels.hover(spines, false, false));
	}

	private static List<Integer> order(Packing list, boolean notes)
	{
		return list.inOrder(l -> l.isWrongWay(notes, false)).stream().map(l -> l.need.getItemId()).collect(java.util.stream.Collectors.toList());
	}

	@Test
	public void whatToClickIsAlwaysFirst()
	{
		List<Supply> tools = List.of(new Supply(1, "a", 1), new Supply(2, "b", 1), new Supply(3, "c", 1), new Supply(4, "d", 1));
		Map<Integer, Integer> owned = Map.of(1, 1, 2, 1, 4, 1);
		assertEquals("c still has to be bought", List.of(1, 2, 4, 3), order(Packing.gear(tools, Map.of(), owned, true), false));
		assertEquals(List.of(2, 4, 3, 1), order(Packing.gear(tools, Map.of(1, 1), owned, true), false));
		assertEquals(List.of(3, 1, 2, 4), order(Packing.gear(tools, owned, owned, true), false));
		Packing.Line a = Packing.gear(tools, Map.of(), owned, true).getLines().get(0);
		assertTrue(BankLabels.heading(a, false, true, 3).startsWith("Keep clicking here"));
		assertTrue(BankLabels.heading(a, false, true, 1).startsWith("Last one"));
		assertEquals("Turn off Note, then take these", BankLabels.heading(a, true, true, 3));
		assertEquals("Then turn off Note and take these", BankLabels.heading(a, true, false, 3));
		assertEquals("Click here. If it asks, type 1,230", BankLabels.heading(new Packing.Line(Supply.stacking(ItemID.COINS, "Coins", 1230), 0, 5000, 0, false, false), false, true, 3));
		assertFalse(BankClicks.isTyped(28));
		assertEquals("All packed", BankLabels.heading(Packing.gear(tools, owned, owned, true).getLines().get(0), false, true, 0));
		assertNull("nothing to take yet", BankLabels.heading(Packing.gear(tools, Map.of(), Map.of(), true).getLines().get(0), false, true, 0));
	}

	@Test
	public void bankTabLeavesARowUnderEachItem()
	{
		int[] spots = BankTab.spread(List.of(1, 2, 3, 4, 5), List.of());
		assertEquals(40, spots.length);
		assertEquals(1, spots[8]);
		assertEquals(4, spots[14]);
		assertEquals(5, spots[24]);
		assertEquals(5, Arrays.stream(spots).filter(i -> i != -1).count());
		assertEquals(0, BankTab.spread(List.of(), List.of()).length);
	}

	@Test
	public void aRunThatDoesNotFitIsSplit()
	{
		List<Slot> all = pack.slots();
		List<List<Slot>> trips = Packing.trips(all, Slot::getKey, t -> t.size() <= 10);
		assertEquals(List.of(10, 10, 4), trips.stream().map(List::size).collect(java.util.stream.Collectors.toList()));
		assertEquals("a patch that never fits still gets a trip", all.size(), Packing.trips(all, Slot::getKey, t -> false).size());
		assertTrue(Packing.trips(List.of(), Slot::getKey, t -> true).isEmpty());
	}

	@Test
	public void theLoadIsSpreadOverTheTrips()
	{
		List<Slot> all = pack.slots().subList(0, 24);
		List<List<Slot>> full = Packing.trips(all, Slot::getKey, t -> t.size() <= Packing.INVENTORY - Packing.SPARE - 6);
		assertEquals(List.of(20, 4), full.stream().map(List::size).collect(java.util.stream.Collectors.toList()));
		List<List<Slot>> even = Packing.even(full, Slot::getKey, (t, spare) -> t.size() + 6 <= Packing.INVENTORY - spare);
		assertEquals(List.of(12, 12), even.stream().map(List::size).collect(java.util.stream.Collectors.toList()));
		assertEquals("in the same order", all, even.stream().flatMap(List::stream).collect(java.util.stream.Collectors.toList()));
		assertEquals("one trip stays one", List.of(all), Packing.even(List.of(all), Slot::getKey, (t, spare) -> false));
		assertTrue(Packing.even(List.of(), Slot::getKey, (t, spare) -> true).isEmpty());
	}

	@Test
	public void onePlaceStaysOnOneTrip()
	{
		List<Slot> five = pack.slots().subList(0, 5);
		List<String> keys = five.stream().map(Slot::getKey).collect(java.util.stream.Collectors.toList());
		List<List<Slot>> trips = Packing.trips(five, s -> keys.indexOf(s.getKey()) < 2 ? "home" : "island", t -> t.size() <= 3);
		assertEquals(List.of(2, 3), trips.stream().map(List::size).collect(java.util.stream.Collectors.toList()));
		assertEquals("too much for one trip", 2, Packing.trips(five, s -> "island", t -> t.size() <= 3).size());
	}

	/** One that takes little, and then a place where two together are too much. */
	@Test
	public void everyTripFits()
	{
		List<Slot> all = pack.slots().subList(0, 12);
		java.util.Random random = new java.util.Random(1);
		for (int i = 0; i < 5000; i++)
		{
			int[] room = random.ints(12, 1, 6).toArray();
			int[] place = random.ints(12, 0, 4).sorted().toArray();
			int most = 5 + random.nextInt(8);
			java.util.function.ToIntFunction<List<Slot>> load = t -> t.stream().mapToInt(s -> room[all.indexOf(s)]).sum();
			List<List<Slot>> trips = Packing.trips(all, s -> place[all.indexOf(s)] + "", t -> load.applyAsInt(t) <= most);
			assertTrue(trips.stream().allMatch(t -> load.applyAsInt(t) <= most));
			assertEquals(all, trips.stream().flatMap(List::stream).collect(java.util.stream.Collectors.toList()));
		}
	}

	@Test
	public void whatIsWornTakesNoRoom()
	{
		Packing p = new Packing(List.of(), List.of(), Map.of(), Map.of(), true, true, Map.of());
		assertTrue(p.isFitting());
		Packing gear = Packing.gear(List.of(new Supply(1, "Sapling", 26), new Supply(2, "Ring", 1)), Map.of(2, 1), Map.of(), true);
		assertFalse(gear.isFitting());
		assertTrue(gear.with(null, null, Set.of(2)).isFitting());
	}

	@Test
	public void carryingEverythingSkipsTheBank()
	{
		assertEquals(Packing.Step.READY, packing(Map.of(SAPLING, 2, SPINE, 25), Map.of(SAPLING, 2, SPINE, 25), false, true).getStep());
	}

	@Test
	public void ironmenTakeWhatThereIs()
	{
		Packing take = packing(Map.of(), Map.of(SAPLING, 1, SPINE, 50), true, false);
		assertEquals(Packing.Step.TAKE, take.getStep());
		assertEquals(1, take.amount(take.getTodo().get(0)));
		assertEquals(Packing.Step.READY, packing(Map.of(SAPLING, 1, SPINE, 20), Map.of(SAPLING, 1, SPINE, 50), true, false).getStep());
		assertEquals(Packing.Step.READY, packing(Map.of(), Map.of(), true, false).getStep());
	}

	@Test
	public void readyTreesAreToldOnce()
	{
		PatchReader reader = new PatchReader(pack.options());
		long now = 1_800_000_000L;
		Slot varrock = pack.slots().get(1);
		Slot lumbridge = pack.slots().get(2);
		Map<Slot, PatchReading> growing = new LinkedHashMap<>();
		Map<Slot, PatchReading> done = new LinkedHashMap<>();
		for (Slot slot : List.of(varrock, lumbridge))
		{
			growing.put(slot, reader.read(FarmingPack.TREE, "48:" + now, now, null, null));
			done.put(slot, reader.read(FarmingPack.TREE, "48:" + now, now + 500 * 60, null, null));
		}
		ReadyWatch watch = new ReadyWatch();
		assertTrue("logging in to ready trees isn't news", watch.update(done).isEmpty());
		assertTrue(watch.update(growing).isEmpty());
		List<Slot> told = watch.update(done);
		assertEquals(2, told.size());
		assertEquals("2 patches are ready. 5 stops to make in all.", ReadyWatch.message(told, 5));
		assertEquals("Varrock is ready.", ReadyWatch.message(List.of(varrock), 1));
		assertTrue(watch.update(done).isEmpty());
	}

	@Test
	public void finishTimesAreReadable()
	{
		LocalDateTime noon = LocalDateTime.of(2026, 12, 26, 12, 0);
		assertEquals("5:20 pm", Format.clock(noon, 320));
		assertEquals("Sun 9:30 am", Format.clock(noon, 21 * 60 + 30));
	}

	@Test
	public void banksHaveTheirOwnTiles()
	{
		assertEquals(Banks.ALL.size(), Banks.ALL.stream().map(WayFinder::tile).distinct().count());
		assertFalse(Banks.ALL.stream().anyMatch(b -> pack.slots().contains(b)));
		assertEquals("the top floor", 2, WayFinder.tile(Banks.ALL.stream().filter(b -> b.getPlace().equals("Lumbridge bank")).findFirst().get()).getPlane());
		assertTrue("every kind of need can be read", Banks.ALL.stream().flatMap(b -> b.getNeeds().stream()).anyMatch(n -> n.getLevel() == 68));
		WorldPoint crab = new WorldPoint(1277, 3168, 0);
		assertEquals("by the Gemstone Crab", "Tal Teklan bank", Banks.ALL.stream().min(Comparator.comparingInt(b -> WayFinder.tile(b).distanceTo2D(crab))).get().getPlace());
	}

	@Test
	public void missingThingsSayWhatTheyAre()
	{
		Supply palm = new Supply(SAPLING, "Palm sapling", 4);
		assertEquals("Palm sapling</br>Buy 4, about 47k each", BankLabels.hover(new Packing.Line(palm, 0, 0, 47_773, false, false), false, false));
		assertEquals("Palm sapling</br>You still need 1", BankLabels.hover(new Packing.Line(palm, 3, 3, 47_773, false, false), true, false));
		assertEquals("Palm sapling</br>Already packed", BankLabels.hover(new Packing.Line(palm, 4, 4, 0, false, false), false, false));
		assertEquals("Palm sapling</br>Already packed</br>Hold shift to take more", BankLabels.hover(new Packing.Line(palm, 4, 9, 0, false, false), false, false));
		assertTrue(new Packing.Line(palm, 4, 9, 0, false, false).isTaken());
		assertFalse("one short", new Packing.Line(palm, 3, 9, 0, false, false).isTaken());
		assertFalse("none left to take, but not done either", new Packing.Line(palm, 3, 3, 0, false, false).isTaken());
		assertNull("the game names what's in the bank", BankLabels.hover(new Packing.Line(palm, 0, 4, 0, false, false), false, false));
	}

	@Test
	public void aLotOfCompostGoesAlongAsNotes()
	{
		for (int buckets : new int[]{2, 8})
		{
			Packing packing = new Packing(planting, List.of(new Supply(ItemID.BUCKET_ULTRACOMPOST, "Ultracompost", buckets)), Map.of(),
				Map.of(SAPLING, 2, SPINE, 20, ItemID.BUCKET_ULTRACOMPOST, 50), true, true, Map.of());
			Packing.Line compost = packing.getLines().stream().filter(l -> l.need.getItemId() == ItemID.BUCKET_ULTRACOMPOST).findFirst().get();
			assertEquals(buckets > 2, compost.noted);
			assertEquals(buckets > 2 ? 1 : 2, compost.getSlots());
		}
	}

	@Test
	public void wearingThingsSavesRoom()
	{
		int secateurs = ItemID.FAIRY_ENCHANTED_SECATEURS;
		java.util.Map<Integer, Integer> slots = java.util.Map.of(secateurs, 3, 10, 2, 11, 2, 12, 12);
		List<Integer> carried = List.of(ItemID.SPADE, secateurs, 10, 11, 12);
		java.util.function.IntUnaryOperator slot = id -> slots.getOrDefault(id, -1);
		assertEquals("teleports are quicker from the inventory", java.util.Set.of(secateurs), Wardrobe.toWear(carried, slot, java.util.Set.of(), false));
		assertEquals("one necklace at a time", java.util.Set.of(secateurs, 10, 12), Wardrobe.toWear(carried, slot, java.util.Set.of(), true));
		assertEquals("a staff for the fairy rings stays on", java.util.Set.of(10, 12), Wardrobe.toWear(carried, slot, java.util.Set.of(3), true));
	}

	@Test
	public void quickClicksAreCountedBeforeTheyArrive()
	{
		BankClicks clicks = new BankClicks();
		for (int i = 0; i < 6; i++)
		{
			assertFalse(clicks.isEnough(SAPLING, 7, 100));
			clicks.click(SAPLING, "Withdraw-1", 1, 100);
		}
		assertTrue("one carried and six on the way", clicks.isEnough(SAPLING, 7, 100));
		assertFalse("another item", clicks.isEnough(SPINE, 7, 100));

		// Some have arrived by now, and those shouldn't be counted twice.
		clicks.click(SAPLING, "Withdraw-1", 4, 102);
		assertFalse(clicks.isEnough(SAPLING, 9, 102));
		assertTrue(clicks.isEnough(SAPLING, 8, 102));
		assertFalse("a click that came to nothing is forgotten", clicks.isEnough(SAPLING, 8, 102 + BankClicks.SETTLED));

		clicks.click(SPINE, "Withdraw-1,000", 0, 200);
		assertTrue(clicks.isEnough(SPINE, 1000, 200));
		clicks.click(SAPLING, "Withdraw-X", 0, 200);
		clicks.click(SAPLING, "Examine", 0, 200);
		assertFalse("asks how many first", clicks.isEnough(SAPLING, 1, 200));
		clicks.click(SAPLING, "Withdraw-All", 0, 200);
		clicks.click(SAPLING, "Withdraw-1", 0, 200);
		assertTrue(clicks.isEnough(SAPLING, 5000, 200));

		// The same with the tool leprechaun, where it's called something else.
		BankClicks store = new BankClicks();
		store.click(ItemID.BUCKET_ULTRACOMPOST, "Remove-5", 0, 300);
		assertFalse(store.isEnough(ItemID.BUCKET_ULTRACOMPOST, 6, 300));
		store.click(ItemID.BUCKET_ULTRACOMPOST, "Remove-1", 0, 300);
		assertTrue("before the first ones have arrived", store.isEnough(ItemID.BUCKET_ULTRACOMPOST, 6, 300));
		store.click(ItemID.BUCKET_ULTRACOMPOST, "Remove-All", 0, 310);
		assertTrue(store.isEnough(ItemID.BUCKET_ULTRACOMPOST, 1000, 310));
	}

	@Test
	public void birdNestsNeedRoomAtTheEnd()
	{
		Option houses = BirdHouses.best(89, 4, Map.of(), Map.of(), true);
		assertEquals(0, BirdHouses.room(houses.getKey(), 0, 89));
		int most = BirdHouses.room(houses.getKey(), 4, 89);
		assertTrue("about twelve nests, some luck and the feathers, got " + most, most >= 14 && most <= 18);
		assertTrue(BirdHouses.room(BirdHouses.best(45, 4, Map.of(), Map.of(), true).getKey(), 4, 45) < most);

		Map<Integer, Integer> all = new HashMap<>(Map.of(houses.getPlant().getItemId(), 4, houses.getPayment().getItemId(), 40, ItemID.NECKLACE_OF_DIGSITE_5, 1));
		List<Supply> pendant = List.of(new Supply(ItemID.NECKLACE_OF_DIGSITE_5, "Digsite pendant", 1));
		IntPredicate stays = id -> id != houses.getPayment().getItemId();
		Packing alone = new Packing(Collections.nCopies(4, houses), pendant, all, all, true, true, Map.of()).withNests(most, stays, 22);
		assertEquals("nothing else on the player", Packing.Step.READY, alone.getStep());
		assertTrue(alone.isFitting());
		Packing full = new Packing(Collections.nCopies(4, houses), pendant, all, all, true, true, Map.of()).withNests(most, stays, 2);
		assertEquals(Packing.Step.ROOM, full.getStep());
		assertEquals("twenty other things, next to four houses' clockwork and a pendant", 20 + 5 + most - 28, full.getSlotsToClear(2));
		assertTrue(full.getTodoText(), full.getTodoText().startsWith("Put away " + full.getSlotsToClear(2) + " things"));
		assertFalse("so it gets a trip of its own", new Packing(Collections.nCopies(4, houses), pendant, all, all, true, true, Map.of()).withNests(24, stays, 22).isFitting());
	}

	@Test
	public void takesOutWhatThereIsBeforeTheRestIsBought()
	{
		Option herb = CropPack.options().stream().filter(o -> o.getKey().equals("RANARR")).findFirst().get();
		Supply spade = new Supply(ItemID.SPADE, "Spade", 1);
		Packing list = new Packing(List.of(herb), List.of(spade), Map.of(), Map.of(ItemID.SPADE, 1), true, true, Map.of());
		assertEquals(Packing.Step.BUY, list.getStep());
		assertTrue("the spade can come out already", list.isTakingOut());

		Map<Integer, Integer> bag = Map.of(ItemID.SPADE, 1);
		Map<Integer, Integer> owned = Map.of(ItemID.SPADE, 1, ItemID.RING_OF_WEALTH_3, 2);
		Packing away = new Packing(List.of(herb), List.of(spade), bag, owned, true, true, Map.of());
		assertFalse(away.isTakingOut());
		Supply ring = Teleport.toExchange(bag, owned);
		away.bring(ring, bag, owned);
		away.bring(ring, bag, owned);
		assertEquals("once", 3, away.getLines().size());
		assertTrue(away.isTakingOut());
		assertEquals(List.of(ItemID.RING_OF_WEALTH_3), away.getToTake().stream().map(l -> l.need.getItemId()).collect(Collectors.toList()));
		assertNull("no ring, no help", Teleport.toExchange(bag, bag));
	}

	@Test
	public void coinsStandInForSeedsTheGuildSells()
	{
		Option cabbage = CropPack.options().stream().filter(o -> o.getKey().equals("CABBAGE")).findFirst().get();
		Option limpwurt = CropPack.options().stream().filter(o -> o.getKey().equals("LIMPWURT")).findFirst().get();
		Map<Integer, Integer> rich = Map.of(ItemID.COINS, 1000);
		assertEquals(ItemID.COINS, CropPack.orCoins(cabbage, rich).getPlant().getItemId());
		assertEquals("nobody sells that one there", limpwurt, CropPack.orCoins(limpwurt, rich));
		assertEquals("already has them", cabbage, CropPack.orCoins(cabbage, Map.of(ItemID.COINS, 1000, ItemID.CABBAGE_SEED, 3)));
		assertEquals("two isn't enough for a patch", ItemID.COINS, CropPack.orCoins(cabbage, Map.of(ItemID.COINS, 1000, ItemID.CABBAGE_SEED, 2)).getPlant().getItemId());
		assertEquals("can't pay for it", cabbage, CropPack.orCoins(cabbage, Map.of(ItemID.COINS, CropPack.SEED_MONEY - 1)));
	}

	@Test
	public void whatsMissingIsFoundInTheExchange()
	{
		Packing buy = packing(Map.of(), Map.of(SAPLING, 2), true, true);
		assertEquals("only what's missing", List.of(SPINE), buy.search("c"));
		assertEquals(List.of(SPINE), buy.search("Cactus sp"));
		assertEquals("without the space", List.of(SPINE), buy.search("cactussp"));
		assertEquals("by its second word", List.of(SPINE), buy.search("spine"));
		assertEquals("already has those", List.of(), buy.search("yew"));
		assertEquals("something else", List.of(), buy.search("rune"));
		assertEquals("not halfway through a word", List.of(), buy.search("actus"));
		assertEquals(List.of(), buy.search(""));
		assertEquals(List.of(), buy.search(null));
	}

	@Test
	public void whatRunsOutOnTheWayIsNoReasonToPackAgain()
	{
		for (int item : new int[]{ItemID.COINS, ItemID.RAKE, ItemID.HALF_GARDEN_PIE, ItemID.DIVINE_RUNE_POUCH, ItemID.EARTHRUNE, ItemID.POH_TABLET_VARROCKTELEPORT})
		{
			assertTrue("less of it after a while: " + item, NaspPlugin.isUsedUp(item));
		}
		assertFalse("without it there's nothing to plant with", NaspPlugin.isUsedUp(ItemID.SPADE));
		assertFalse("only gone when it's in the ground or in the bank", NaspPlugin.isUsedUp(ItemID.PLANTPOT_YEW_SAPLING));
	}

	@Test
	public void withNothingToPlantATeleportIsStillWorthTheBank()
	{
		Supply necklace = new Supply(ItemID.JEWL_NECKLACE_OF_SKILLS_4, "Skills necklace", 1);
		Supply potion = new Supply(ItemID.BUCKET_ULTRACOMPOST, "Ultracompost", 3);
		Map<Integer, Integer> bank = Map.of(ItemID.JEWL_NECKLACE_OF_SKILLS_4, 1, ItemID.BUCKET_ULTRACOMPOST, 1);
		assertEquals("what they're short of can stay where it is", List.of(necklace), Packing.owned(List.of(necklace, potion), bank));
		assertEquals(Packing.Step.TAKE, new Packing(List.of(), List.of(necklace), Map.of(), bank, true, true, Map.of()).getStep());
		assertEquals("on hand already", Packing.Step.READY, new Packing(List.of(), List.of(necklace), bank, bank, false, true, Map.of()).getStep());
	}

	@Test
	public void theFewestClicksForTheRightAmount()
	{
		Set<String> usual = Set.of("Withdraw-1", "Withdraw-5", "Withdraw-10", "Withdraw-X", "Withdraw-All", "Withdraw-All-but-1", "Examine");
		assertEquals("Withdraw-10", BankClicks.best("Withdraw", usual, 50, 900));
		assertEquals("Withdraw-10", BankClicks.best("Withdraw", usual, 13, 900));
		assertEquals("Withdraw-1", BankClicks.best("Withdraw", usual, 3, 900));
		assertEquals("Withdraw-5", BankClicks.best("Withdraw", usual, 7, 900));
		assertEquals("never more than there's a use for", "Withdraw-All", BankClicks.best("Withdraw", usual, 7, 7));
		assertEquals("Withdraw-5", BankClicks.best("Withdraw", usual, 7, 8));
		assertEquals("typed once instead of 100 clicks", "Withdraw-X", BankClicks.best("Withdraw", usual, 1000, 90000));
		Set<String> typed = new HashSet<>(usual);
		typed.add("Withdraw-50");
		assertEquals("Withdraw-50", BankClicks.best("Withdraw", typed, 50, 900));
		assertEquals("Withdraw-50", BankClicks.best("Withdraw", typed, 60, 900));
		assertEquals("Withdraw-10", BankClicks.best("Withdraw", typed, 49, 900));
		typed.add("Withdraw-14");
		typed.remove("Withdraw-50");
		assertEquals("five tens, and not three of these and then some", "Withdraw-10", BankClicks.best("Withdraw", typed, 50, 900));
		assertEquals("Withdraw-14", BankClicks.best("Withdraw", typed, 28, 900));
		assertNull("nothing to take with", BankClicks.best("Withdraw", Set.of("Examine"), 5, 900));
	}

	/** Whatever amount the player has set themselves. */
	@Test
	public void noOtherWayIsFewerClicks()
	{
		for (int own = 2; own <= 50; own++)
		{
			Set<String> options = Set.copyOf(List.of("Withdraw-1", "Withdraw-5", "Withdraw-10", "Withdraw-" + own, "Withdraw-All"));
			int[] fewest = new int[201];
			for (int missing = 1; missing <= 200; missing++)
			{
				fewest[missing] = 1 + Math.min(fewest[missing - 1], Math.min(missing < 5 ? 999 : fewest[missing - 5], Math.min(missing < 10 ? 999 : fewest[missing - 10], missing < own ? 999 : fewest[missing - own])));
				assertEquals(fewest[missing], BankClicks.count(options, missing, 900));
				int left = missing;
				for (int click = 0; click < fewest[missing]; click++)
				{
					left -= Integer.parseInt(BankClicks.best("Withdraw", options, left, 900).substring(9));
				}
				assertEquals("with " + own, 0, left);
			}
		}
	}

	/** Opening the box would replace the amount the player chose. */
	@Test
	public void anAmountOfTheirOwnIsKept()
	{
		Set<String> hundred = Set.of("Withdraw-1", "Withdraw-5", "Withdraw-10", "Withdraw-100", "Withdraw-X", "Withdraw-All");
		for (int missing = 1; missing < 200; missing++)
		{
			assertFalse(missing + "", "Withdraw-X".equals(BankClicks.best("Withdraw", hundred, missing, 9000)));
		}
		assertEquals("Withdraw-100", BankClicks.best("Withdraw", hundred, 1000, 9000));
		assertEquals("Withdraw-1,000", BankClicks.best("Withdraw", Set.of("Withdraw-1", "Withdraw-10", "Withdraw-1,000", "Withdraw-X"), 3000, 90000));
	}

	@Test
	public void quickClicksCountBeforeTheItemsArrive()
	{
		BankClicks clicks = new BankClicks();
		assertEquals(13, clicks.missing(SAPLING, 13, 0, 5));
		clicks.click(SAPLING, "Withdraw-10", 0, 5);
		assertEquals(3, clicks.missing(SAPLING, 13, 0, 5));
		clicks.click(SAPLING, "Withdraw-1", 0, 6);
		assertEquals(2, clicks.missing(SAPLING, 13, 0, 6));
		clicks.click(SAPLING, "Withdraw-All", 0, 6);
		assertEquals(0, clicks.missing(SAPLING, 13, 0, 7));
	}

	@Test
	public void aWordForWhatToClick()
	{
		assertEquals("Break", BankLabels.action(new String[]{"Break", null, null, null, "Drop"}));
		assertEquals("not Wear, which comes first", "Rub", BankLabels.action(new String[]{null, "Wear", null, "Rub", "Drop"}));
		assertEquals("Teleport", BankLabels.action(new String[]{null, "Wear", "Farm Teleport", null, "Drop"}));
		assertEquals("Repair", BankLabels.action(new String[]{"Repair", null, null, null, "Drop"}));
		assertEquals("Use", BankLabels.action(new String[5]));
	}

	@Test
	public void upgradingIsNotRemoving()
	{
		List<String> question = List.of("Select an option", "Upgrade", "Remove", "Cancel");
		assertEquals("a pool goes on top of the last one", "Upgrade", MakeGuide.buildingAnswer(question, true));
		assertEquals("what's for training goes", "Remove", MakeGuide.buildingAnswer(question, false));
		assertEquals("Build", MakeGuide.buildingAnswer(List.of("Select an option", "Rotate clockwise", "Rotate anticlockwise", "Build", "Cancel"), true));
		assertEquals("nothing to do with building", "", MakeGuide.buildingAnswer(List.of("Really remove it?", "Yes", "No"), true));
	}

	@Test
	public void everyTeleportIsFoundByName()
	{
		assertTrue(Teleport.isFor("Basic quetzal whistle", List.of("Quetzal whistle: Kastori")));
		assertTrue(Teleport.isFor("Perfected quetzal whistle(i)", List.of("Perfected quetzal whistle(i): Kastori")));
		assertTrue("a tab", Teleport.isFor("Watchtower teleport", List.of("Watchtower tablet")));
		assertFalse("the spell, and not the tab", Teleport.isFor("Varrock teleport", List.of("Varrock Teleport")));
		assertFalse(Teleport.isFor("Teleport to house", List.of("Teleport to House (Outside)")));
		assertTrue(Teleport.isFor("Ardougne max cape", List.of("Ardougne cloak: Ardougne Farm")));
		assertTrue(Teleport.isFor("Enchanted lyre(i)", List.of("Enchanted lyre (i): Waterbirth Island")));
	}

	@Test
	public void theWordIsWhatItDoes()
	{
		assertEquals("Empty", BankLabels.action(new String[]{"Empty", null, null, null, "Destroy"}));
		assertEquals("not the name of a place", "Teleport", BankLabels.action(new String[]{null, "Wear", "Kandarin Monastery", "Ardougne Farm", "Destroy"}));
		assertEquals("Commune", BankLabels.action(new String[]{"Commune", null, null, null, "Destroy"}));
		assertEquals("Use", BankLabels.action(new String[]{null, "Wield", null, null, "Drop"}));
	}
}
