package com.keida.naspconstruction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.keida.naspconstruction.core.Supply;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class PackingTest
{
	private static final Supply PLANKS = new Supply(ItemID.PLANK_OAK, "Oak plank", 24);
	private static final Supply SAW = new Supply(ItemID.POH_SAW, "Saw", 1);
	private static final Supply COINS = Supply.stacking(ItemID.COINS, "Coins for a kitchen", 5_000);

	@Test
	public void onlyWhatsMissingComesOut()
	{
		Packing packing = new Packing(List.of(PLANKS, SAW, COINS), Map.of(PLANKS.getItemId(), 4, SAW.getItemId(), 1), Map.of(PLANKS.getItemId(), 104, SAW.getItemId(), 1, COINS.getItemId(), 9_000));
		assertEquals(List.of(20, 0, 5_000), Arrays.asList(packing.getLines().stream().map(Packing.Line::getTakeNow).toArray()));
		assertTrue(packing.getLines().get(1).isTaken());
		assertEquals("20 planks and a pile of coins", 1, packing.getSlotsToClear(20));
	}

	@Test
	public void notesGoInTheBankFirst()
	{
		Packing packing = new Packing(List.of(PLANKS), Map.of(), Map.of(PLANKS.getItemId(), 300)).withNotes(Map.of(PLANKS.getItemId(), 300));
		Packing.Line line = packing.getLines().get(0);
		assertTrue(line.isSwap());
		assertTrue("planks as notes can't be built with", line.isWrongWay(true, false));
		assertFalse(line.isWrongWay(false, false));
		assertFalse("coins never are", line.isWrongWay(true, true));
		assertFalse("there's enough without them", new Packing(List.of(PLANKS), Map.of(), Map.of(PLANKS.getItemId(), 300)).withNotes(Map.of(PLANKS.getItemId(), 100)).getLines().get(0).isSwap());
	}

	@Test
	public void theTeleportsThePlayerHasComeAlong()
	{
		int tab = ItemID.POH_TABLET_TELEPORTTOHOUSE;
		assertNull("nothing to bring", Teleport.home(Map.of(), Map.of(), Spells.none()));
		assertEquals(tab, Teleport.home(Map.of(), Map.of(tab, 20), Spells.none()).getItemId());
		assertEquals("a cape goes before tabs", ItemID.SKILLCAPE_CONSTRUCTION, Teleport.home(Map.of(), Map.of(tab, 20, ItemID.SKILLCAPE_CONSTRUCTION, 1), Spells.none()).getItemId());
		Spells spells = new Spells(50, Map.of(ItemID.AIRRUNE, 10, ItemID.EARTHRUNE, 10, ItemID.LAWRUNE, 10), false);
		assertNull("a spell takes no room", Teleport.home(Map.of(), Map.of(tab, 20), spells));
		assertTrue(Teleport.isTab(tab) && !Teleport.isTab(ItemID.SKILLCAPE_CONSTRUCTION));
		assertEquals("the one that's on already", ItemID.RING_OF_WEALTH_3, Teleport.toBank(Map.of(ItemID.RING_OF_WEALTH_3, 1), Map.of(ItemID.RING_OF_DUELING_8, 1)).getItemId());
		assertEquals("dueling, since that's cheap", ItemID.RING_OF_DUELING_8, Teleport.toBank(Map.of(), Map.of(ItemID.RING_OF_WEALTH_3, 1, ItemID.RING_OF_DUELING_8, 1)).getItemId());
		assertEquals(ItemID.ARDY_CAPE_ELITE, Teleport.toArdougne(Map.of(), Map.of(ItemID.ARDY_CAPE_ELITE, 1, ItemID.POH_TABLET_ARDOUGNETELEPORT, 5)).getItemId());
		assertNull(Teleport.toArdougne(Map.of(), Map.of()));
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
		assertEquals("Click here. If it asks, type 1,230", BankLabels.heading(new Packing.Line(Supply.stacking(ItemID.COINS, "Coins", 1230), 0, 5000), false, 3));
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
		assertEquals("Withdraw-All", BankClicks.best("Withdraw", options, 24, 24));
		clicks.click(PLANKS.getItemId(), "Withdraw-All", 0, 10);
		assertTrue("on its way", clicks.isEnough(PLANKS.getItemId(), 24, 11));
		assertFalse("it never came", clicks.isEnough(PLANKS.getItemId(), 24, 20));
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
