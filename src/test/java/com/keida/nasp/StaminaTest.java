package com.keida.nasp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.Spells;
import com.keida.nasp.farming.Stamina;
import com.keida.nasp.farming.Teleport;
import java.util.Collections;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class StaminaTest
{
	private final FarmingPack pack = new FarmingPack();

	@Test
	public void dosesFollowTheWikiNumbers()
	{
		// Agility 1 and no weight loses 59 a tick, so full energy lasts 169 ticks: 338 tiles.
		// It drops under 30% after 119 ticks, or 238 tiles.
		assertEquals(0, Stamina.EXTENDED.dosesFor(List.of(230), 1, 0));
		assertEquals(1, Stamina.EXTENDED.dosesFor(List.of(338), 1, 0));
		// One extended dose adds 4,000 and 400 ticks at 17 a tick (6,800), so 800 more tiles are nearly free.
		assertEquals(1, Stamina.EXTENDED.dosesFor(List.of(238 + 700), 1, 0));
		assertEquals("regular ones run out sooner", 2, Stamina.REGULAR.dosesFor(List.of(238 + 700), 1, 0));
		assertEquals(0, Stamina.NONE.dosesFor(List.of(5000), 1, 64));
	}

	@Test
	public void weightCostsAndAgilityHelps()
	{
		List<Integer> run = Collections.nCopies(10, 200);
		assertTrue(Stamina.EXTENDED.dosesFor(run, 50, 64) >= Stamina.EXTENDED.dosesFor(run, 50, 0));
		assertTrue(Stamina.EXTENDED.dosesFor(run, 99, 30) <= Stamina.EXTENDED.dosesFor(run, 1, 30));
		assertEquals("negative weight counts as none", Stamina.EXTENDED.dosesFor(run, 50, 0), Stamina.EXTENDED.dosesFor(run, 50, -20));
	}

	@Test
	public void patchesNextToEachOtherAreShortHops()
	{
		List<Slot> stronghold = pack.slots().stream().filter(s -> s.getPlace().equals("Gnome Stronghold")).collect(Collectors.toList());
		assertEquals(List.of(100, 40), Stamina.legs(stronghold, s -> 0));
		assertEquals("a measured run beats a guess", List.of(77, 77), Stamina.legs(stronghold, s -> 77));
	}

	@Test
	public void theSmallestPotionThatIsEnoughIsPacked()
	{
		Map<Integer, Integer> bank = Map.of(ItemID._2DOSE2STAMINA, 1, ItemID._4DOSE2STAMINA, 10);
		assertPotion(ItemID._2DOSE2STAMINA, 1, Stamina.EXTENDED.pack(2, Map.of(), bank));
		assertPotion(ItemID._4DOSE2STAMINA, 1, Stamina.EXTENDED.pack(3, Map.of(), bank));
		assertPotion(ItemID._4DOSE2STAMINA, 2, Stamina.EXTENDED.pack(6, Map.of(), bank));
		assertPotion(ItemID._3DOSE2STAMINA, 1, Stamina.EXTENDED.pack(2, Map.of(ItemID._3DOSE2STAMINA, 1), bank));
		assertPotion(ItemID._4DOSE2STAMINA, 1, Stamina.EXTENDED.pack(1, Map.of(), Map.of()));
		assertNull(Stamina.EXTENDED.pack(0, Map.of(), bank));
		assertNull(Stamina.NONE.pack(3, Map.of(), bank));
	}

	@Test
	public void teleportsAreNotCountedAsRunning()
	{
		assertEquals(3, WayFinder.tilesOnFoot(List.of(new WorldPoint(10, 10, 0), new WorldPoint(11, 11, 0), new WorldPoint(12, 11, 0),
			new WorldPoint(500, 500, 0), new WorldPoint(501, 500, 0))));
		assertEquals(0, WayFinder.tilesOnFoot(null));
	}

	private static void assertPotion(int item, int count, Supply supply)
	{
		assertEquals(item, supply.getItemId());
		assertEquals(count, supply.getQuantity());
	}

	@Test
	public void goingHomeIsOnlyForWhenItsQuicker()
	{
		assertFalse("plenty", Stamina.isTooFar(100, 10_000, 60, 0));
		assertFalse("runs out near the end, and walking the last bit is quicker", Stamina.isTooFar(100, 2000, 60, 0));
		assertTrue("runs out early on", Stamina.isTooFar(100, 1500, 60, 0));
		assertFalse("so close that it doesn't matter", Stamina.isTooFar(24, 0, 60, 0));
		assertEquals(0, Stamina.POOL.dosesFor(List.of(900), 60, 0));
		assertNull(Stamina.POOL.pack(3, Map.of(), Map.of()));
	}

	@Test
	public void tabsForThePoolAreCountedLikeTheRunWillGo()
	{
		assertEquals(0, Stamina.drinksFor(List.of(50, 50, 50), 60, 0));
		List<Integer> run = Collections.nCopies(14, 70);
		int drinks = Stamina.drinksFor(run, 60, 0);
		assertTrue("one or a few on a long run, got " + drinks, drinks >= 1 && drinks <= 4);
		assertTrue(Stamina.drinksFor(run, 99, 0) <= drinks);
		assertEquals("nothing's better than full", 0, Stamina.drinksFor(List.of(900), 60, 0));
	}

	@Test
	public void oneCapeOrATabForEveryDrink()
	{
		assertNull(Teleport.home(0, Map.of(), Map.of(), id -> true, Spells.none()));
		assertEquals(2, Teleport.home(2, Map.of(), Map.of(), id -> true, Spells.none()).getQuantity());
		assertEquals("an ironman has what he has", 1, Teleport.home(2, Map.of(), Map.of(ItemID.POH_TABLET_TELEPORTTOHOUSE, 1), id -> false, Spells.none()).getQuantity());
		assertNull(Teleport.home(2, Map.of(), Map.of(), id -> false, Spells.none()));
		assertEquals(ItemID.SKILLCAPE_CONSTRUCTION, Teleport.home(3, Map.of(ItemID.SKILLCAPE_CONSTRUCTION, 1), Map.of(), id -> true, Spells.none()).getItemId());
		assertTrue("the step for it points these out", Teleport.itemsFor(PoolGuide.HOME.getWays()).containsAll(List.of(ItemID.SKILLCAPE_CONSTRUCTION, ItemID.POH_TABLET_TELEPORTTOHOUSE)));
	}
}
