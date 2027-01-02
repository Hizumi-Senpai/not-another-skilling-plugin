package com.keida.naspconstruction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.keida.naspconstruction.core.SpendStyle;
import com.keida.naspconstruction.core.Supply;
import com.keida.naspconstruction.making.Boost;
import com.keida.naspconstruction.making.Craft;
import com.keida.naspconstruction.making.MakePlan;
import com.keida.naspconstruction.making.Recipe;
import com.keida.naspconstruction.making.Room;
import com.keida.naspconstruction.making.Upgrade;
import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.Experience;
import net.runelite.api.Quest;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class HouseTest
{
	@Test
	public void everythingToMakeAddsUp()
	{
		for (Craft craft : Craft.values())
		{
			List<Recipe> recipes = Recipe.of(craft);
			int from = 1;
			assertTrue(craft + " has something to start with", recipes.stream().anyMatch(r -> r.getLevel() <= from && r.getMissing(Map.of()) == null));
			for (Recipe recipe : recipes)
			{
				int slots = MakePlan.load(recipe, recipe.getLoad(), List.of()).stream().mapToInt(s -> s.isStacking() ? 1 : s.getQuantity()).sum();
				assertTrue(recipe.getName() + " fits in one inventory: " + slots, slots <= 28);
				assertTrue(recipe.getName(), recipe.getXp() > 0 && recipe.getRate() > 0);
			}
			MakePlan plan = new MakePlan(recipes, Experience.getXpForLevel(from), 99, SpendStyle.FASTEST, Map.of(), null);
			assertEquals(craft + " goes all the way", 99, plan.getLegs().get(plan.getLegs().size() - 1).to);
		}
	}

	@Test
	public void furnitureKnowsItsRoom()
	{
		for (Recipe recipe : Recipe.of(Craft.CONSTRUCTION))
		{
			assertTrue(recipe.getName(), recipe.isContract() || recipe.getRoom() != null && recipe.getSpots().size() > 1);
		}
		assertEquals("Build the oak larder in your kitchen, take it out and build it again", Recipe.of(Craft.CONSTRUCTION).stream()
			.filter(r -> r.getName().equals("Oak larder")).map(r -> r.getCraft().describe(r)).findFirst().orElse(""));
		assertEquals("Taverley", 2893, Craft.houseIn(2).x);
		assertEquals("Rimmington when it can't be told", 2953, Craft.houseIn(7).x);
	}

	@Test
	public void theHouseBuildsUp()
	{
		Upgrade pool = Upgrade.best("POOL");
		assertEquals("Ornate pool", pool.getName());
		Boost saw = Boost.SAW;
		Boost tea = Boost.TEA;
		Boost stew = Boost.STEW;
		assertEquals("no boosts", 90, pool.getLevel(Set.of()));
		assertEquals("90 with a saw", 87, pool.getLevel(Set.of(saw)));
		assertEquals("90 with a saw and tea", 84, pool.getLevel(Set.of(saw, tea)));
		assertEquals("90 with a saw and a stew", 82, pool.getLevel(Set.of(saw, stew)));
		assertEquals("a fairy ring takes no saw", 82, Upgrade.best("RING").getLevel(Set.of(saw, tea)));
		assertEquals("no trimmed cups at 42", 42, Upgrade.best("GLORY").getLevel(Set.of(saw, tea)));
		assertEquals("the saw alone", 44, Upgrade.best("GLORY").getLevel(Set.of(saw)));
		assertTrue("tea or stew", tea.isInsteadOf(stew) && stew.isInsteadOf(tea) && !saw.isInsteadOf(tea) && !tea.isInsteadOf(saw));
		Upgrade first = Upgrade.left("POOL", List.of()).get(0);
		assertEquals("a saw doesn't help with the garden for it", 65, first.getLevel(Set.of(saw)));
		assertEquals("a stew does", 60, first.getLevel(Set.of(saw, stew)));
		assertEquals("80 for the gallery, with trimmed cups", 77, Upgrade.left("BOX", List.of()).get(0).getLevel(Set.of(saw, tea)));
		List<String> built = Upgrade.builtIn(Set.of("frozen fancy pool of rejuvenation", "portal nexus", "33409", "spirit tree space"));
		assertEquals("only the last pool", 1, Upgrade.left("POOL", built).size());
		assertEquals("the nexus by its number", "Crystalline nexus", Upgrade.left("NEXUS", built).get(0).getName());
		assertEquals("a space is not a tree", 1, Upgrade.left("TREE", built).size());
		Recipe glory = Upgrade.best("GLORY").getRecipe();
		assertTrue(glory.isForHouse());
		assertEquals("quest hall", glory.getRoom());
		assertEquals(Set.of(15394), glory.getSpots());
		MakePlan plan = new MakePlan(List.of(), 0, 1, SpendStyle.FASTEST, Map.of(), null);
		plan.buildFirst(glory, 41, 1);
		assertEquals("one of it", 1, plan.getLegs().get(0).count);
		assertEquals("a kitchen by what's in it", Room.KITCHEN, Room.of("kitchen"));
		assertTrue(Room.KITCHEN.isIn(Set.of("larder space", "15403")) && !Room.KITCHEN.isIn(Set.of("bookcase space", "4521")));
		assertTrue(Packing.isFound("Gold leaf", "lea"));
		assertFalse(Packing.isFound("Gold leaf", ""));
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
	public void whatIsNotSoldSaysWhereItComesFrom()
	{
		Upgrade ring = Upgrade.best("RING");
		assertTrue(Upgrade.howToGet(ring.getUnsold(Map.of())).contains("Zanaris"));
		assertEquals("they have it", null, ring.getUnsold(Map.of(ItemID.POH_FAIRY_ENCHANTMENT, 1)));
		assertEquals("all of it is sold", null, Upgrade.best("POOL").getUnsold(Map.of()));
		assertEquals("a watering can and no saw", List.of(ItemID.WATERING_CAN_0), ring.getRecipe().getTools().stream().map(Supply::getItemId).collect(Collectors.toList()));
		assertEquals("an achievement gallery", Room.ACHIEVEMENT_GALLERY.getWithArticle());
	}

	@Test
	public void teaIsMadeOneStepAtATime()
	{
		int kettle = ItemID.POH_KETTLE_EMPTY;
		int cup = ItemID.POH_CHINACUP_EMPTY;
		int pot = ItemID.POH_TEAPOT_PORCELAIN_EMPTY;
		int leaves = ItemID.POH_TEAPOT_PORCELAIN_LEAVES;
		assertTrue(Tea.next(Map.of()).startsWith("Take a kettle"));
		assertEquals("Take tea leaves from your larder", Tea.next(Map.of(kettle, 1, cup, 1, pot, 1)));
		assertEquals("Use the kettle on the sink", Tea.next(Map.of(kettle, 1, cup, 1, leaves, 1)));
		assertEquals("only the kettle, and nothing of what's built after", Set.of(kettle), Tea.use("Use the kettle on the sink."));
		assertEquals(Set.of(ItemID.POH_KETTLE_WATER), Tea.use(Tea.next(Map.of(ItemID.POH_KETTLE_WATER, 1, cup, 1, leaves, 1)) + "."));
		assertTrue("the larder is clicked, and nothing in the inventory", Tea.use("Take tea leaves from your larder.").isEmpty());
		assertEquals("the kettle is on the stove", "Take the kettle off the stove once it boils", Tea.next(Map.of(cup, 1, leaves, 1)));
		assertTrue(Tea.next(Map.of(ItemID.POH_CHINACUP_TEA, 1)).startsWith("Drink"));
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
		int oak = ItemID.PLANK_OAK;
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
	public void aButlerNeedsTwoBedroomsWithABed()
	{
		List<Upgrade> beds = Upgrade.left(Upgrade.BED, Set.of());
		assertEquals(List.of("bedroom", "second bedroom"), beds.stream().map(u -> u.getRoom().getLabel()).collect(Collectors.toList()));
		assertFalse("not something to pick", Upgrade.parts().stream().anyMatch(Upgrade::isForServant));
		assertEquals("dining room", Upgrade.left(Upgrade.BELL, Set.of()).get(0).getRoom().getLabel());
		assertEquals("a better one is fine too", 0, Upgrade.left(Upgrade.BELL, Upgrade.builtIn(Set.of("13308"))).size());
		assertEquals("one bed is there", 1, Upgrade.left(Upgrade.BED, Upgrade.builtIn(Set.of("bed 1"))).size());
		assertEquals("both", 0, Upgrade.left(Upgrade.BED, Upgrade.builtIn(Set.of("bed 1", "bed 2"))).size());
		assertTrue(Room.BEDROOM.isIn(Set.of("bedroom")) && !Room.SECOND_BEDROOM.isIn(Set.of("bedroom")));
		Recipe hire = Recipe.hire("Butler", 40, 5_000);
		assertTrue(hire.isHiring() && hire.isForHouse());
		assertEquals(5_000, MakePlan.load(hire, 1, List.of()).stream().filter(s -> s.getItemId() == ItemID.COINS).findFirst().get().getQuantity());
	}

	@Test
	public void nexusTeleportsCostAThousandCasts()
	{
		List<Upgrade> teleports = Upgrade.teleports();
		assertEquals("by Magic level", teleports.stream().map(Upgrade::getMagic).sorted().collect(Collectors.toList()), teleports.stream().map(Upgrade::getMagic).collect(Collectors.toList()));
		assertTrue("not something to build", Upgrade.parts().stream().noneMatch(p -> p.startsWith("TELE")));
		assertTrue("only whole thousands of things that stack", teleports.stream().flatMap(t -> t.getMaterials().stream()).allMatch(m -> m.getQuantity() % 1000 == 0));
		Upgrade ardougne = teleports.stream().filter(t -> t.getDestination().contains("Ardougne")).findFirst().get();
		assertEquals(Quest.PLAGUE_CITY, ardougne.getQuest());
		assertTrue(ardougne.isForFarming() && ardougne.getRecipe().isTeleport() && !Upgrade.best("NEXUS").getRecipe().isTeleport());
		teleports.forEach(Upgrade::getQuest);
		assertEquals(4, Upgrade.fits(Set.of("Marble nexus")));
		assertEquals(0, Upgrade.fits(Set.of("Varrock teleport")));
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
