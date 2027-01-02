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
	public void notesHaveToGoInTheBankFirst()
	{
		List<Supply> planks = List.of(new Supply(ItemID.PLANK_OAK, "Oak plank", 6));
		Map<Integer, Integer> noted = Map.of(ItemID.PLANK_OAK, 6);
		Packing.Line line = new Packing(planks, Map.of(), Map.of(ItemID.PLANK_OAK, 6)).withNotes(noted).getLines().get(0);
		assertTrue(line.isSwap());
		assertEquals(0, line.toBuy);
		assertFalse("the bank has plenty", new Packing(planks, Map.of(), Map.of(ItemID.PLANK_OAK, 50)).withNotes(noted).getLines().get(0).isSwap());
		assertFalse("none as notes", new Packing(planks, Map.of(), Map.of(ItemID.PLANK_OAK, 6)).withNotes(Map.of()).getLines().get(0).isSwap());
	}

	@Test
	public void theBankTabLeavesRoomToWrite()
	{
		assertEquals("[-1, -1, -1, -1, -1, -1, -1, -1, 1, -1, 2, -1, 3, -1, 4, -1, -1, -1, -1, -1, -1, -1, -1, -1, 5, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1]",
			Arrays.toString(BankTab.spread(List.of(1, 2, 3, 4, 5))));
	}

	@Test
	public void whatToClickIsAlwaysFirst()
	{
		List<Supply> tools = List.of(new Supply(1, "a", 1), new Supply(2, "b", 1), new Supply(3, "c", 1), new Supply(4, "d", 1));
		Map<Integer, Integer> owned = Map.of(1, 1, 2, 1, 4, 1);
		assertEquals("c isn't in the bank", List.of(1, 2, 4, 3), order(new Packing(tools, Map.of(), owned)));
		assertEquals(List.of(2, 4, 3, 1), order(new Packing(tools, Map.of(1, 1), owned)));
		Packing.Line a = new Packing(tools, Map.of(), owned).getLines().get(0);
		assertTrue(BankLabels.heading(a, false, 3).startsWith("Keep clicking here"));
		assertTrue(BankLabels.heading(a, false, 1).startsWith("Last one"));
		assertEquals("Turn off Note, then take these", BankLabels.heading(a, true, 3));
		assertEquals("Click here. If it asks, type 1,230", BankLabels.heading(new Packing.Line(new Supply(ItemID.COINS, "Coins", 1230), 0, 5000), false, 3));
		assertFalse(BankClicks.isTyped(28));
		assertEquals("All packed", BankLabels.heading(new Packing(tools, owned, owned).getLines().get(0), false, 0));
	}

	private static List<Integer> order(Packing list)
	{
		return list.inOrder(l -> false).stream().map(l -> l.need.getItemId()).collect(java.util.stream.Collectors.toList());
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
