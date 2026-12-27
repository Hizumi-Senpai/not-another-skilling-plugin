package com.keida.nasp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.PatchReader;
import com.keida.nasp.farming.PatchReading;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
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
	public void bankTabLeavesARowUnderEachItem()
	{
		int[] spots = BankTab.spread(List.of(1, 2, 3, 4, 5));
		assertEquals(32, spots.length);
		assertEquals(1, spots[0]);
		assertEquals(4, spots[6]);
		assertEquals(5, spots[16]);
		assertEquals(5, Arrays.stream(spots).filter(i -> i != -1).count());
		assertEquals(0, BankTab.spread(List.of()).length);
	}

	@Test
	public void aRunThatDoesNotFitIsSplit()
	{
		List<Slot> trees = pack.slots();
		List<List<Slot>> trips = Packing.trips(trees, s -> pack.options().stream()
			.filter(o -> o.getKind().equals(s.getKind())).reduce((a, b) -> b).get(), 3, false);
		assertEquals(2, trips.size());
		assertEquals(trees.size(), trips.stream().mapToInt(List::size).sum());
		assertEquals(1, Packing.trips(trees.subList(0, 7), s -> yew, 3, false).size());
		assertTrue(Packing.trips(List.of(), s -> yew, 3, false).isEmpty());
		assertEquals("patches with nothing to plant take no room", 1, Packing.trips(trees, s -> null, 3, false).size());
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
	public void nothingToPlantNeedsNoPacking()
	{
		assertEquals(Packing.Step.READY, new Packing(List.of(), List.of(new Supply(ItemID.SPADE, "Spade", 1)), Map.of(), Map.of(), false, true, Map.of()).getStep());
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
	}

	@Test
	public void missingThingsSayWhatTheyAre()
	{
		Supply palm = new Supply(SAPLING, "Palm sapling", 4);
		assertEquals("Palm sapling</br>Buy 4, about 47k each", BankLabels.hover(new Packing.Line(palm, 0, 0, 47_773, false, false), false));
		assertEquals("Palm sapling</br>You still need 1", BankLabels.hover(new Packing.Line(palm, 3, 3, 47_773, false, false), true));
		assertEquals("Palm sapling</br>Already packed", BankLabels.hover(new Packing.Line(palm, 4, 4, 0, false, false), false));
		assertNull("the game names what's in the bank", BankLabels.hover(new Packing.Line(palm, 0, 4, 0, false, false), false));
	}
}
