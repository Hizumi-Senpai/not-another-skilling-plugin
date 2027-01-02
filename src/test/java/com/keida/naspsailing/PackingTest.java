package com.keida.naspsailing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.keida.naspsailing.core.Supply;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class PackingTest
{
	private static final Supply COINS = new Supply(ItemID.COINS, "coins", 1000);
	private static final Supply SCOPE = new Supply(ItemID.SAILING_CHARTING_SPYGLASS, "spyglass", 1);

	@Test
	public void onlyWhatsMissingComesOut()
	{
		Packing packing = new Packing(List.of(COINS, SCOPE), Map.of(ItemID.COINS, 400), Map.of(ItemID.COINS, 900));
		Packing.Line coins = packing.getLines().get(0);
		assertEquals("as many as there are", 500, coins.getTakeNow());
		assertEquals(100, coins.toBuy);
		assertTrue(coins.isStacking());
		Packing.Line scope = packing.getLines().get(1);
		assertEquals("none in the bank", 0, scope.getTakeNow());
		assertFalse(scope.isTaken());
		assertEquals(List.of(coins), packing.getToTake());
		assertTrue(new Packing(List.of(SCOPE), Map.of(SCOPE.getItemId(), 1), Map.of(SCOPE.getItemId(), 1)).getToTake().isEmpty());
	}

	@Test
	public void theBankTabLeavesRoomToWrite()
	{
		assertEquals("[1, -1, 2, -1, 3, -1, 4, -1, -1, -1, -1, -1, -1, -1, -1, -1, 5, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1]",
			Arrays.toString(BankTab.spread(List.of(1, 2, 3, 4, 5))));
	}

	@Test
	public void aClickTakesTheRightAmount()
	{
		BankClicks clicks = new BankClicks();
		List<String> options = List.of("Withdraw-1", "Withdraw-5", "Withdraw-10", "Withdraw-All", "Withdraw-X");
		assertEquals("Withdraw-5", BankClicks.best("Withdraw", options, 6, 100));
		assertEquals("Withdraw-All", BankClicks.best("Withdraw", options, 6, 6));
		clicks.click(SCOPE.getItemId(), "Withdraw-1", 0, 10);
		assertTrue("on its way", clicks.isEnough(SCOPE.getItemId(), 1, 11));
		assertFalse("it never came", clicks.isEnough(SCOPE.getItemId(), 1, 20));
	}
}
