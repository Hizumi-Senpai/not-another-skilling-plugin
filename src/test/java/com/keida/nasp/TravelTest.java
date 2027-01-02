package com.keida.nasp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

public class TravelTest
{
	private static Map<String, Object> transport(int x, int y, int toX, int toY, String click, String display)
	{
		Map<String, Object> transport = new HashMap<>();
		transport.put("origin", new WorldPoint(x, y, 0));
		transport.put("destination", new WorldPoint(toX, toY, 0));
		transport.put("objectInfo", click);
		transport.put("displayInfo", display);
		return transport;
	}

	@Test
	public void theMountainGuideIsSpelledOut()
	{
		// Shortest Path gives this one no display name, so its line just seems to stop.
		List<Hop> hops = Hop.read(List.of(
			transport(1697, 3140, 1510, 3222, "Travel Renu 13350", "Quetzacalli Gorge"),
			transport(1486, 3232, 1361, 3309, "Follow Mountain Guide 14529", null)));
		assertEquals(2, hops.size());
		assertEquals("Travel Renu: Quetzacalli Gorge", hops.get(0).label);
		assertEquals("Quetzacalli Gorge", hops.get(0).getQuetzalStop());
		assertEquals("Follow Mountain Guide", hops.get(1).label);
		assertEquals(14529, hops.get(1).id);
		assertNull(hops.get(1).getQuetzalStop());
	}

	@Test
	public void doorsAndLaddersAreLeftOut()
	{
		assertTrue(Hop.read(List.of(transport(10, 10, 11, 10, "Open Door 1535", null), transport(10, 10, 10, 10, null, ""))).isEmpty());
		assertTrue(Hop.read(null).isEmpty());
	}

	@Test
	public void twoTeleportsToOnePlaceAreAChoice()
	{
		List<Hop> hops = Hop.read(List.of(transport(3000, 3000, 3213, 3424, null, "Varrock tablet"),
			transport(3000, 3000, 3213, 3424, null, "Varrock Teleport")));
		assertEquals(1, hops.size());
		assertEquals("Varrock tablet or Varrock Teleport", hops.get(0).label);
		assertEquals(-1, hops.get(0).id);
	}

	private static boolean leadsTo(String option, String label)
	{
		Hop hop = new Hop(label, null, -1, null, null);
		return TeleportClick.leadsTo(option, hop, TeleportClick.places(hop));
	}

	@Test
	public void theLeftClickGoesToTheNextStopOnly()
	{
		assertTrue(leadsTo("Farm Teleport", "Ardougne cloak: Ardougne Farm"));
		assertTrue(leadsTo("Ardougne Farm", "Ardougne cloak: Ardougne Farm"));
		assertFalse(leadsTo("Monastery Teleport", "Ardougne cloak: Ardougne Farm"));
		assertTrue(leadsTo("<col=ff9040>Farming Guild</col>", "Skills necklace: Farming Guild"));
		assertFalse(leadsTo("Fishing Guild", "Skills necklace: Farming Guild"));
		assertTrue(leadsTo("Teleport", "Farming cape: Farming Guild"));
		assertFalse(leadsTo("Teleport", "Slayer ring: Stronghold"));
		assertTrue(leadsTo("Ralos' Rise", "Pendant of ates: 3. Ralos' Rise"));
		assertTrue(leadsTo("Tele to POH", "Construction cape: Tele to POH"));
		assertTrue(leadsTo("Draynor Village", "Amulet of glory: Draynor Village"));
		assertFalse(leadsTo("Edgeville", "Amulet of glory: Draynor Village"));
		assertTrue(leadsTo("Teleport", "Explorer's ring: Teleport"));
		for (String other : List.of("Wear", "Remove", "Use", "Drop", "Destroy", "Examine", "Rub", "Check", ""))
		{
			assertFalse(other, leadsTo(other, "Farming cape: Farming Guild"));
			assertFalse(other, leadsTo(other, "Varrock tablet"));
		}
		assertFalse(leadsTo(null, "Farming cape: Farming Guild"));
	}

	@Test
	public void theLeftClickPutsGearOn()
	{
		assertTrue(TeleportClick.isPutOn("Wear", 9));
		assertTrue(TeleportClick.isPutOn("Wield", 9));
		assertTrue("whatever the word", TeleportClick.isPutOn("Hold", 9));
		assertFalse(TeleportClick.isPutOn("Deposit-All", 8));
		assertFalse(TeleportClick.isPutOn("Rub", 7));
		assertFalse(TeleportClick.isPutOn("Examine", 10));
		assertFalse(TeleportClick.isPutOn(null, 9));
	}

	@Test
	public void theLeftClickTravelsAndPays()
	{
		assertTrue(TeleportClick.isAction("Travel", "Travel Cabin Boy Colin"));
		assertTrue(TeleportClick.isAction("Brimhaven", "Brimhaven Captain Barnaby: Brimhaven"));
		assertFalse("the other place he goes to", TeleportClick.isAction("Rimmington", "Brimhaven Captain Barnaby: Brimhaven"));
		assertTrue(TeleportClick.isAction("Pay", "Pay"));
		assertTrue(TeleportClick.isAction("Pay (tree patch)", "Pay"));
		for (String other : List.of("Talk-to", "Trade", "Attack", "Examine", ""))
		{
			assertFalse(other, TeleportClick.isAction(other, "Pay"));
			assertFalse(other, TeleportClick.isAction(other, "Travel Cabin Boy Colin"));
		}
		assertFalse(TeleportClick.isAction(null, "Pay"));
	}

	@Test
	public void peopleGoByTheirNameToo()
	{
		Hop veos = Hop.read(List.of(transport(3055, 3245, 1824, 3691, "Port Piscarilius Veos 8630", "Port Piscarilius"))).get(0);
		assertTrue("he has another ID after some quests", veos.isWith("Veos"));
		assertFalse(veos.isWith("Captain Tobias"));
		assertFalse(veos.isWith(null));
		assertTrue(Hop.read(List.of(transport(2578, 2840, 2909, 3226, "Travel Cabin Boy Colin 7967", null))).get(0).isWith("Cabin Boy Colin"));
		assertFalse("a teleport isn't a person", new Hop("Varrock tablet", null, -1, null, null).isWith("tablet"));
	}

	@Test
	public void nothingIsSaidTwice()
	{
		List<Hop> hops = Hop.read(List.of(transport(1858, 7051, 2662, 3305, "Enter Ardougne Portal 13619", "Ardougne Portal"),
			transport(2683, 3275, 2775, 3233, "Brimhaven Captain Barnaby 9250", "Brimhaven")));
		assertEquals("Enter Ardougne Portal", hops.get(0).getText());
		assertEquals("the nexus menu is still read", Set.of("ardougne"), hops.get(0).getChoices());
		assertEquals("Captain Barnaby: Brimhaven", hops.get(1).getText());
		assertEquals("Travel Renu: Quetzacalli Gorge", Hop.read(List.of(transport(1697, 3140, 1510, 3222, "Travel Renu 13350", "Quetzacalli Gorge"))).get(0).getText());
		assertEquals("Skills necklace: Farming Guild", new Hop("Skills necklace: Farming Guild", "Skills necklace: Farming Guild", -1, null, null).getText());
	}

	@Test
	public void whistlesPickAStopToo()
	{
		assertEquals("Auburnvale", Hop.read(List.of(transport(1, 1, 1411, 3361, null, "Quetzal whistle: Auburnvale"))).get(0).getQuetzalStop());
		assertNull(Hop.read(List.of(transport(1, 1, 3213, 3424, null, "Varrock tablet"))).get(0).getQuetzalStop());
	}

	@Test
	public void menusShowWhichDestinationToPick()
	{
		assertEquals(Set.of("farming guild"), Hop.read(List.of(transport(1, 1, 1249, 3718, null, "Skills necklace: Farming Guild"))).get(0).getChoices());
		assertEquals(Set.of("nemus retreat"), Hop.read(List.of(transport(1, 1, 1360, 3300, null, "Pendant of ates: 6. Nemus Retreat"))).get(0).getChoices());
		assertEquals(Set.of("brimhaven"), Hop.read(List.of(transport(1, 1, 2800, 3203, "Travel Spirit tree 1295", "9: Brimhaven"))).get(0).getChoices());
		assertEquals(Set.of(), Hop.read(List.of(transport(1, 1, 3213, 3424, null, "Varrock tablet"))).get(0).getChoices());
	}

	/** Icons at 0.6 pixels a tile with north up, a few pixels off like a hand-drawn map, seven with known models. */
	private static List<QuetzalMap.Icon> map()
	{
		int[][] spots = {{1697, 3140, 51208}, {1437, 3171, 51205}, {1548, 2995, 51187}, {1585, 3053, 51185}, {1389, 2901, 54547},
			{1510, 3222, 54539}, {1226, 3091, 56665}, {1411, 3361, 1}, {1344, 3022, 2}, {1779, 3111, 3}, {1700, 3037, 4}, {1613, 3300, 5}};
		List<QuetzalMap.Icon> icons = new ArrayList<>();
		for (int i = 0; i < spots.length; i++)
		{
			icons.add(new QuetzalMap.Icon(spots[i][2], "", (int) ((spots[i][0] - 1200) * 0.6) + i % 3 * 3, (int) ((3400 - spots[i][1]) * 0.6) - i % 2 * 4));
		}
		return icons;
	}

	@Test
	public void unknownStopsAreFoundByWhereTheyAre()
	{
		assertEquals(5, QuetzalMap.find(map(), "Quetzacalli Gorge"));
		assertEquals(7, QuetzalMap.find(map(), "Auburnvale"));
		assertEquals(8, QuetzalMap.find(map(), "Kastori"));
		assertEquals(11, QuetzalMap.find(map(), "Salvager Overlook"));
	}

	@Test
	public void aNameOnTheIconIsEnough()
	{
		assertEquals(1, QuetzalMap.find(List.of(new QuetzalMap.Icon(9, null, 0, 0), new QuetzalMap.Icon(8, "<col=ff9040>Auburnvale", 5, 5)), "Auburnvale"));
	}

	@Test
	public void whenUnsureNothingIsPointedOut()
	{
		assertEquals("no such place", -1, QuetzalMap.find(map(), "Varrock"));
		assertEquals("not on this map", -1, QuetzalMap.find(map().subList(0, 7), "Auburnvale"));
		assertEquals("nothing to line it up with", -1, QuetzalMap.find(map().subList(6, 12), "Auburnvale"));
		List<QuetzalMap.Icon> scrambled = new ArrayList<>(map());
		scrambled.set(0, new QuetzalMap.Icon(51208, "", 0, 400));
		assertEquals("map isn't to scale", -1, QuetzalMap.find(scrambled, "Auburnvale"));
	}

	@Test
	public void everythingToClickIsPointedOutInOrder()
	{
		List<Map<String, Object>> route = List.of(
			transport(10, 10, 11, 10, "Open Door 9398", null),
			transport(20, 10, 20, 14, "Climb-over Stile 7527", null),
			transport(3046, 2996, 3042, 9399, "Enter Cave entrance 58092", null),
			transport(1, 1, 2, 2, null, "Falador tablet"));
		List<Hop> clicks = Hop.clicks(route);
		assertEquals("a tablet isn't clicked in the world", 3, clicks.size());
		assertEquals("Enter Cave entrance", clicks.get(2).label);
		assertEquals(58092, clicks.get(2).id);
		assertTrue(clicks.get(0).isShort());
		assertTrue("worth a line of its own", !clicks.get(2).isShort());

		assertEquals(0, NextClick.passed(clicks, 0, new WorldPoint(8, 10, 0)));
		assertEquals("in front of the door", 0, NextClick.passed(clicks, 0, new WorldPoint(10, 10, 0)));
		assertEquals("through it", 1, NextClick.passed(clicks, 0, new WorldPoint(12, 10, 0)));
		assertEquals(2, NextClick.passed(clicks, 1, new WorldPoint(20, 15, 0)));
		assertEquals("at the cave", 2, NextClick.passed(clicks, 2, new WorldPoint(3046, 2996, 0)));
		assertEquals("inside, however it was done", 3, NextClick.passed(clicks, 0, new WorldPoint(3043, 9398, 0)));
	}

	@Test
	public void fairyRingsAreDialled()
	{
		Hop ring = Hop.read(List.of(transport(3000, 3000, 2780, 3613, "Configure Fairy ring 29495", "A J R"))).get(0);
		assertEquals("AJR", ring.getFairyCode());
		assertEquals("from the house", "AJR", new Hop("Configure Fairy ring: Fairy Ring A J R", "Fairy Ring A J R", -1, null, null).getFairyCode());
		assertNull("Zanaris is already the left click", new Hop("Configure Fairy ring: ZANARIS", "ZANARIS", -1, null, null).getFairyCode());
		assertNull("several in a row", new Hop("Configure Fairy ring: A I R - D L R", "A I R - D L R", -1, null, null).getFairyCode());
		assertNull(new Hop("Varrock tablet", null, -1, null, null).getFairyCode());
		assertTrue(TeleportClick.isLast("Last-destination (AJR)", "AJR"));
		assertTrue(TeleportClick.isLast("Ring-last-destination (<col=ffffff>AJR</col>)", "AJR"));
		assertFalse("somewhere else", TeleportClick.isLast("Last-destination (CKS)", "AJR"));
		assertFalse(TeleportClick.isLast("Configure", "AJR"));
		assertFalse(TeleportClick.isLast(null, "AJR"));
		assertTrue(DestinationOverlay.isRow("A J R", "AJR"));
		assertTrue(DestinationOverlay.isRow("(Shortest Path) A J R", "AJR"));
		assertTrue(DestinationOverlay.isRow("(Shortest Path) Dial: A J R", "AJR"));
		assertFalse("the hideout ends in one too", DestinationOverlay.isRow("A I R - D L R - D J Q - A J S", "AJS"));
		assertFalse(DestinationOverlay.isRow("(Shortest Path) A I R - D L R - D J Q - A J S", "AJS"));
		assertEquals("AIP", DestinationOverlay.dialled(0, 0, 0));
		assertEquals("BKS", DestinationOverlay.dialled(3, 2, 1));
	}

	@Test
	public void theMushtreeWindowIsRead()
	{
		assertEquals(Set.of("sticky swamp"), Hop.read(List.of(transport(3764, 3879, 3676, 3755, "Use Magic Mushtree 30924", "3. Sticky Swamp"))).get(0).getChoices());
	}

	@Test
	public void theNexusHasAKeyForEachPlace()
	{
		assertEquals("Enter Falador Portal (J)", Hop.read(List.of(transport(1858, 7051, 2965, 3379, "Enter Falador Portal 13617", "J: Falador Portal"))).get(0).getText());
		assertEquals("Travel Spirit tree: C: Your house", Hop.read(List.of(transport(3184, 3508, 1858, 7051, "Travel Spirit tree 26263", "C: Your house"))).get(0).getText());
	}

	@Test
	public void objectsGoByTheirName()
	{
		Hop seers = Hop.read(List.of(transport(1858, 7051, 2726, 3487, "Seers' Village Seers' Village Portal 33095", "Seers' Village Portal"))).get(0);
		assertTrue(seers.isObject("Seers' Village Portal"));
		assertTrue("it's called that until it's switched", seers.isObject("Camelot Portal"));
		assertFalse(seers.isObject("Varrock Portal"));
		assertFalse(seers.isObject("Portal Nexus"));
		assertFalse(seers.isObject(null));
		Hop tree = Hop.read(List.of(transport(3184, 3508, 1858, 7051, "Travel Spirit tree 26263", "C: Your house"))).get(0);
		assertTrue(tree.isObject("Spirit Tree"));
		assertFalse("any other tree", tree.isObject("Oak"));
		assertEquals(Set.of("your house"), tree.getChoices());
		assertTrue(Hop.read(List.of(transport(1858, 7051, 3087, 3496, "Edgeville Amulet of Glory 13523", "Edgeville"))).get(0).isObject("Amulet of Glory"));
		assertFalse("that's an item", new Hop("Amulet of glory: Edgeville", "Amulet of glory: Edgeville", -1, null, null).isObject("Amulet of Glory"));
	}

	@Test
	public void onlyTheRightPlaceIsPointedOut()
	{
		List<String> boaty = List.of("Where would you like to go?", "Molch Island", "Molch", "Battlefront", "Cancel");
		assertEquals(Set.of(2), DestinationOverlay.matches(boaty, Set.of("molch")));
		assertEquals(Set.of(1), DestinationOverlay.matches(boaty, Set.of("molch island")));
		assertEquals("numbered", Set.of(1), DestinationOverlay.matches(List.of("5. Nemus Retreat East", "<col=ff>6. Nemus Retreat</col>"), Set.of("nemus retreat")));
		assertEquals("with more to it", Set.of(0), DestinationOverlay.matches(List.of("Go to Falador (tree)", "Varrock"), Set.of("falador")));
		assertEquals("several ways", Set.of(0, 1), DestinationOverlay.matches(List.of("J: Falador", "Varrock", ""), Set.of("falador", "varrock")));
		assertEquals(Set.of(), DestinationOverlay.matches(boaty, Set.of()));
	}

	@Test
	public void sayingYesToAGardenerIsPointedOut()
	{
		assertEquals(Set.of(1), DestinationOverlay.agree(List.of("Pay 200 coins to have your tree chopped down?", "Yes.", "No.")));
		assertEquals("only the plain one", Set.of(1), DestinationOverlay.agree(List.of("Select an option", "<col=ff>Yes.</col>", "Yes, and don't ask again.", "No.")));
		assertEquals("digging up a patch", Set.of(1), DestinationOverlay.agree(List.of("Are you sure you want to dig up this patch?", "Yes, I want to clear it for new crops.", "Yes, clear the patch and don't ask me again.", "No, I want to leave it as it is.")));
		assertEquals("without the don't ask", Set.of(1), DestinationOverlay.agree(List.of("Are you sure you want to dig up this patch?", "Yes, I want to clear it for new crops.", "No, I want to leave it as it is.")));
		assertEquals("by way of Talk-to", Set.of(1), DestinationOverlay.agree(List.of("Select an option", "Would you chop down my tree for me?", "Can you give me any Farming advice?")));
		assertEquals(Set.of(1), DestinationOverlay.agree(List.of("Select an option", "Here's 200 Coins - chop my tree down please.", "I don't want to pay that much, sorry.")));
		assertEquals("something else", Set.of(), DestinationOverlay.agree(List.of("Select an option", "Can you give me any Farming advice?", "I'll come back another time.")));
		assertEquals(Set.of(), DestinationOverlay.agree(List.of()));
	}

	private static Map<String, Object> transport(String click, String place, int x, int to)
	{
		Map<String, Object> transport = new HashMap<>();
		transport.put("objectInfo", click);
		transport.put("displayInfo", place);
		transport.put("origin", new WorldPoint(x, 3000, 0));
		transport.put("destination", new WorldPoint(to, 3000, 0));
		return transport;
	}

	@Test
	public void whatsClickedFirstIsKnownByTheRoute()
	{
		Object route = List.of(transport("Squeeze-through Loose Railing 2186", null, 3000, 3001), transport("Follow Elkoy 4968", "Elkoy", 3010, 3100),
			transport("Climb-over Stile 993", null, 3110, 3112));
		List<Hop> clicks = Hop.clicks(route);
		Hop elkoy = Hop.read(route).get(0);
		assertEquals("Elkoy", elkoy.place);
		assertTrue("the railing, then Elkoy", clicks.get(0).isBefore(elkoy));
		assertFalse("the stile is on the other side", clicks.get(2).isBefore(elkoy));
		assertFalse(clicks.get(1).isBefore(elkoy));
	}
}
