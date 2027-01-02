package com.keida.nasp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.GardenPie;
import com.keida.nasp.farming.PatchReader;
import com.keida.nasp.farming.PatchReading;
import com.keida.nasp.farming.Revival;
import com.keida.nasp.hunter.BirdHouses;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.events.PluginMessage;
import org.junit.Test;

public class RunGuideTest
{
	private static final long NOW = 1_800_000_000L;
	private final FarmingPack pack = new FarmingPack();
	private final PatchReader reader = new PatchReader(pack.options());
	private final Slot varrock = pack.slots().get(1);
	private final Slot lumbridge = pack.slots().get(2);

	private final List<PluginMessage> sent = new ArrayList<>();
	private final List<WayFinder.Way> ways = new ArrayList<>();
	private final WayFinder finder = new WayFinder("farming", m -> sent.add((PluginMessage) m), ways::add);

	private PatchReading tree(int value)
	{
		return reader.read(FarmingPack.TREE, value + ":" + NOW, NOW, null, null);
	}

	private void answer(boolean reached, Slot slot, Object... names)
	{
		List<Map<String, Object>> transports = new ArrayList<>();
		Arrays.stream(names).forEach(n -> transports.add(Map.of("displayInfo", n)));
		finder.onMessage(new PluginMessage("shortestpath", "result", Map.of("id", sent.get(sent.size() - 1).getData().get("id"),
			"reached", reached, "target", WayFinder.tile(slot), "transports", transports)));
	}

	@Test
	public void handingOverThePaymentCountsAsPaying()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock));
		guide.goTo(varrock);
		guide.update(tree(3), false, true);
		assertFalse("not time to pay yet", guide.sawPayment(0, 10));
		guide.update(tree(48), false, true);
		assertEquals(RunGuide.Step.PAY, guide.getStep());
		assertFalse(guide.sawPayment(5, 10));
		assertFalse("picked up more", guide.sawPayment(40, 10));
		assertFalse("dropped one", guide.sawPayment(39, 10));
		assertTrue(guide.sawPayment(30, 10));

		guide.goTo(lumbridge);
		guide.update(tree(3), false, true);
		guide.update(tree(48), false, true);
		assertFalse("the last stop's payment doesn't count here", guide.sawPayment(30, 10));
	}

	@Test
	public void aStopGoesThroughEveryStep()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock, lumbridge));
		guide.goTo(varrock);
		assertEquals(1, guide.getStopNumber());

		// Known to be ready from far away, but not there yet.
		guide.update(tree(45), false, false);
		assertEquals(RunGuide.Step.CHECK, guide.getStep());
		assertFalse(guide.hasArrived());

		assertTrue("arriving should refresh what's shown", guide.update(tree(45), false, true));
		assertTrue(guide.hasArrived());
		guide.update(tree(46), false, true);
		assertEquals(RunGuide.Step.CLEAR, guide.getStep());
		guide.update(tree(3), false, true);
		assertEquals(RunGuide.Step.PLANT, guide.getStep());
		guide.update(tree(48), false, true);
		assertEquals(RunGuide.Step.PAY, guide.getStep());
		guide.update(tree(48), true, true);
		assertEquals(RunGuide.Step.DONE, guide.getStep());

		guide.next();
		assertEquals(List.of(lumbridge), guide.getLeft());
		assertEquals(2, guide.getStopNumber());
		guide.goTo(lumbridge);
		assertFalse(guide.hasArrived());
		guide.next();
		assertFalse(guide.isActive());
	}

	@Test
	public void aTreeAlreadyGrowingIsLeftAlone()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock));
		guide.goTo(varrock);
		guide.update(reader.read(FarmingPack.TREE, null, NOW, null, null), false, true);
		assertEquals(RunGuide.Step.LOOK, guide.getStep());
		guide.update(tree(50), false, true);
		assertEquals(RunGuide.Step.DONE, guide.getStep());
	}

	@Test
	public void aStopWithNothingToDoDoesntCount()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock, lumbridge));
		guide.goTo(varrock);
		guide.update(tree(50), false, true);
		assertFalse(guide.wasNeeded());
		guide.next();
		assertEquals(1, guide.getTotal());
		assertEquals(1, guide.getStopNumber());
	}

	@Test
	public void droppingTheCurrentStopKeepsTheCountRight()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock, lumbridge));
		guide.goTo(varrock);
		guide.drop(varrock);
		assertNull(guide.getCurrent());
		assertEquals(1, guide.getTotal());
		assertEquals(1, guide.getStopNumber());
	}

	@Test
	public void anOldTreeIsPaidFor()
	{
		Option yew = pack.options().stream().filter(o -> o.getKey().equals("YEW")).findFirst().get();
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock));
		guide.goTo(varrock);
		guide.update(tree(46), false, true);
		RunView paying = new RunView(guide, yew, new Supply(ItemID.COINS, "Coins", 200), List.of(), true, null, null, null, null, null, false);
		assertEquals("Pay the gardener 200 coins to clear the old tree", paying.todo);
		assertEquals("Pay to clear the old tree", paying.getSign());
		assertEquals("coins and not the sapling", "200 x Coins", paying.getUseName());
		RunView broke = new RunView(guide, yew, null, List.of(), true, null, null, null, null, null, false);
		assertTrue("so Yes is pointed out", paying.isPaying());
		assertFalse("nothing to say yes to", broke.isPaying());
		assertEquals("Chop the old tree down, then dig up the stump", broke.todo);
		assertNull(broke.getUseName());
	}

	@Test
	public void aMissingToolComesFirst()
	{
		Option yew = pack.options().stream().filter(o -> o.getKey().equals("YEW")).findFirst().get();
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock));
		guide.goTo(varrock);
		guide.update(tree(3), false, true);
		RunView view = new RunView(guide, yew, null, List.of(), true, "a spade", null, null, null, null, false);
		assertEquals("Get a spade from the tool leprechaun first", view.todo);
		assertEquals("Get a spade here", view.getSign());
		assertFalse("the sapling can wait", view.isUsing());
	}

	private PatchReading fruitTree(int value)
	{
		return new PatchReader(pack.options()).read(FarmingPack.FRUIT, value + ":1000", 1000, null, null);
	}

	@Test
	public void theFruitComesOffBeforeTheTreeGoes()
	{
		// Papaya: 169 is bare, 175 has six on it, 188 is the stump and 189 still needs its health checked.
		assertEquals(0, fruitTree(169).getFruit());
		assertEquals(6, fruitTree(175).getFruit());
		assertEquals(0, fruitTree(188).getFruit());
		assertEquals(0, tree(12).getFruit());

		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock));
		guide.goTo(varrock);
		guide.update(fruitTree(189), false, true, true, false);
		assertEquals(RunGuide.Step.CHECK, guide.getStep());
		guide.update(fruitTree(175), false, true, true, false);
		assertEquals(RunGuide.Step.FRUIT, guide.getStep());
		RunView view = new RunView(guide, null, null, List.of(), true, null, null, "6 left on this tree", null, null, false);
		assertEquals("Pick the fruit. 6 left on this tree", view.todo);
		assertEquals("Pick the fruit", view.getSign());
		assertFalse(view.isUsing());
		guide.update(fruitTree(169), false, true, true, false);
		assertEquals(RunGuide.Step.CLEAR, guide.getStep());
		guide.update(fruitTree(175), false, true, false, false);
		assertEquals("left on", RunGuide.Step.CLEAR, guide.getStep());
	}

	private PatchReading celastrus(int value)
	{
		return new PatchReader(pack.options()).read(FarmingPack.CELASTRUS, value + ":1000", 1000, null, null);
	}

	private Slot slot(String kind)
	{
		return pack.slots().stream().filter(s -> s.getKind().equals(kind)).findFirst().get();
	}

	@Test
	public void aCelastrusIsHarvestedCompostedAndPaidFor()
	{
		Slot slot = slot(FarmingPack.CELASTRUS);
		RunGuide guide = new RunGuide();
		guide.start(List.of(slot));
		guide.goTo(slot);
		int[] values = {13, 14, 16, 17, 28, 3};
		RunGuide.Step[] steps = {RunGuide.Step.CHECK, RunGuide.Step.BARK, RunGuide.Step.BARK, RunGuide.Step.CLEAR, RunGuide.Step.CLEAR, RunGuide.Step.PLANT};
		for (int i = 0; i < values.length; i++)
		{
			guide.update(celastrus(values[i]), false, true, true, true);
			assertEquals("at " + values[i], steps[i], guide.getStep());
		}
		guide.update(celastrus(8), false, true, true, true);
		assertEquals(RunGuide.Step.COMPOST, guide.getStep());
		assertFalse(guide.sawPayment(3, 1));
		assertFalse(guide.isComposted());
		assertTrue(guide.sawPayment(2, 1));
		assertTrue(guide.isComposted());
		guide.update(celastrus(8), false, true, true, false);
		assertEquals(RunGuide.Step.PAY, guide.getStep());
		assertFalse("compost isn't the payment", guide.sawPayment(2, 8));
		guide.update(celastrus(8), true, true, true, false);
		assertEquals(RunGuide.Step.DONE, guide.getStep());
	}

	@Test
	public void whatTheGardenersAsk()
	{
		assertEquals(200, FarmingPack.cuttingFee(slot(FarmingPack.TREE)));
		assertEquals(2000, FarmingPack.cuttingFee(slot(FarmingPack.REDWOOD)));
		assertEquals("that one is up to the player", 0, FarmingPack.cuttingFee(slot(FarmingPack.CELASTRUS)));
	}

	@Test
	public void aPieIsEatenBeforeGoingInAndBeforePlanting()
	{
		Slot slot = slot(FarmingPack.CELASTRUS);
		Option tree = pack.options().stream().filter(o -> o.getKey().equals("CELASTRUS")).findFirst().get();
		RunGuide guide = new RunGuide();
		guide.start(List.of(slot));
		guide.goTo(slot);
		Supply pie = new Supply(ItemID.GARDEN_PIE, "Garden pie", 1);
		RunView outside = new RunView(guide, tree, null, List.of(), true, null, pie, null, null, null, false);
		assertEquals("Eat a garden pie, then go in", outside.todo);
		assertTrue(outside.isUsing());
		guide.update(celastrus(3), false, true, true, false);
		assertEquals("Eat a garden pie, then plant the celastrus sapling", new RunView(guide, tree, null, List.of(), true, null, pie, null, null, null, false).todo);
	}

	@Test
	public void whatWasPackedIsStillGoodAfterALevel()
	{
		Option oak = pack.options().stream().filter(o -> o.getKey().equals("OAK")).findFirst().get();
		Option willow = pack.options().stream().filter(o -> o.getKey().equals("WILLOW")).findFirst().get();
		Map<Integer, Integer> bag = Map.of(oak.getPlant().getItemId(), 2, ItemID.PLANTPOT_APPLE_SAPLING, 4);
		assertEquals("packed at 28, now 30", oak, NaspPlugin.carried(willow, pack.options(), bag, 30));
		assertEquals("the plan when that's there too", willow, NaspPlugin.carried(willow, pack.options(), Map.of(oak.getPlant().getItemId(), 1, willow.getPlant().getItemId(), 1), 30));
		assertEquals("never something of another kind", willow, NaspPlugin.carried(willow, pack.options(), Map.of(ItemID.PLANTPOT_APPLE_SAPLING, 4), 30));
		assertEquals("nor above the level", oak, NaspPlugin.carried(oak, pack.options(), Map.of(willow.getPlant().getItemId(), 1), 28));
	}

	@Test
	public void aClosedHerbSackIsOpenedFirst()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock));
		guide.goTo(varrock);
		RunView view = new RunView(guide, null, null, List.of(), true, null, new Supply(ItemID.SLAYER_HERB_SACK, "Herb sack", 1), null, null, null, false);
		assertEquals("Open your herb sack, then pick the herbs", view.todo);
		assertEquals("Herb sack", view.getUseName());
		assertTrue("gets the outline", view.isUsing());
	}

	@Test
	public void theSignShowsWhatToUse()
	{
		Option yew = pack.options().stream().filter(o -> o.getKey().equals("YEW")).findFirst().get();
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock));
		guide.goTo(varrock);
		guide.update(tree(45), false, false);
		RunView far = new RunView(guide, yew, yew.getPayment(), List.of(), true, null, null, null, null, null, false);
		assertEquals("Yew sapling", far.getUseName());
		assertFalse("not there yet", far.isUsing());

		guide.update(tree(3), false, true);
		assertTrue(new RunView(guide, yew, null, List.of(), true, null, null, null, null, null, false).isUsing());
		guide.update(tree(35), false, true);
		assertEquals("10 x Cactus spine", new RunView(guide, yew, yew.getPayment(), List.of(), true, null, null, null, null, null, false).getUseName());
		assertNull(new RunView(guide, null, null, List.of(), true, null, null, null, null, null, false).getUseName());
	}

	@Test
	public void shortestPathPicksTheStop()
	{
		finder.ask(List.of(varrock, lumbridge));
		assertEquals("query", sent.get(0).getName());
		assertEquals(2, ((Collection<?>) sent.get(0).getData().get("target")).size());
		answer(true, lumbridge, "Lumbridge Teleport", "Lumbridge Teleport", "");
		assertEquals(lumbridge, ways.get(0).slot);
		assertEquals(1, ways.get(0).travel.size());
		assertEquals("Lumbridge Teleport", ways.get(0).travel.get(0).label);
		assertTrue(ways.get(0).found);
	}

	@Test
	public void withoutShortestPathTheListOrderIsUsed()
	{
		finder.ask(List.of(varrock, lumbridge));
		for (int i = 0; i < WayFinder.PATIENCE; i++)
		{
			finder.onTick();
		}
		assertTrue(ways.isEmpty());
		finder.onTick();
		finder.onTick();
		assertEquals(1, ways.size());
		assertEquals(varrock, ways.get(0).slot);
		assertFalse(ways.get(0).found);

		// A slow answer still counts.
		answer(true, lumbridge);
		assertEquals(lumbridge, ways.get(1).slot);
	}

	@Test
	public void answersToOldOrOtherQuestionsAreIgnored()
	{
		finder.ask(List.of(varrock));
		PluginMessage first = sent.get(0);
		finder.ask(List.of(lumbridge));
		finder.onMessage(new PluginMessage("shortestpath", "result", Map.of("id", first.getData().get("id"), "reached", true,
			"target", WayFinder.tile(varrock))));
		finder.onMessage(new PluginMessage("questhelper", "result", sent.get(1).getData()));
		assertTrue(ways.isEmpty());
	}

	@Test
	public void unreachableFallsBack()
	{
		finder.ask(List.of(varrock, lumbridge));
		answer(false, lumbridge);
		assertEquals(varrock, ways.get(0).slot);
		assertFalse(ways.get(0).found);
	}

	@Test
	public void onlyOurOwnLineIsCleared()
	{
		finder.clear();
		assertTrue(sent.isEmpty());
		finder.draw(varrock);
		finder.clear();
		finder.clear();
		assertEquals(2, sent.size());
		assertEquals("clear", sent.get(1).getName());
	}

	@Test
	public void everyPatchHasAGardener()
	{
		pack.slots().forEach(s -> assertTrue(s.getPlace(), FarmingPack.gardener(s) > 0 && FarmingPack.varbit(s) > 0));
	}

	@Test
	public void aRunCanBePutAsideAndPickedUp()
	{
		SavedRun saved = SavedRun.read(SavedRun.write(NOW, true, true, List.of(varrock), List.of(lumbridge), varrock));
		assertEquals(NOW, saved.time);
		assertTrue(saved.paused);
		assertTrue(saved.packed);
		assertEquals(List.of(varrock.getKey()), saved.left);
		assertEquals(List.of(lumbridge.getKey()), saved.later);
		assertEquals(varrock.getKey(), saved.working);
		saved = SavedRun.read(SavedRun.write(NOW, false, false, List.of(), List.of(), null));
		assertTrue(saved.left.isEmpty() && saved.later.isEmpty() && saved.working.isEmpty());
		assertNull(SavedRun.read(null));
		assertNull(SavedRun.read("nonsense"));
		assertNull(SavedRun.read("x|true|true|||"));
	}

	@Test
	public void aTreePlantedBeforeTheBreakStillGetsPaidFor()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(lumbridge));
		guide.finish(varrock);
		assertEquals(2, guide.getTotal());
		guide.goTo(varrock);
		guide.update(tree(48), false, true);
		assertEquals(RunGuide.Step.PAY, guide.getStep());
		assertEquals(varrock, guide.getHalfDone());
		guide.next();
		guide.goTo(lumbridge);
		guide.update(tree(48), false, true);
		assertEquals("this one was growing all along", RunGuide.Step.DONE, guide.getStep());
	}

	@Test
	public void aPieIsNamedEvenWithNothingPlannedForThePatch()
	{
		Slot slot = new FarmingPack().slots().get(0);
		RunGuide guide = new RunGuide();
		guide.start(List.of(slot));
		guide.goTo(slot);
		guide.update(PatchReading.of(PatchReading.State.EMPTY, 0), false, true);
		RunView view = new RunView(guide, null, null, List.of(), true, null, new Supply(GardenPie.ITEMS.get(0), "Garden pie", 1), null, null, null, false);
		assertEquals("Eat a garden pie, then go in", view.todo);
	}

	@Test
	public void aFullInventoryGoesToTheLeprechaun()
	{
		Slot herbs = CropPack.herbPatches().get(1);
		RunGuide guide = new RunGuide();
		guide.start(List.of(herbs));
		guide.goTo(herbs);
		guide.update(PatchReading.of(PatchReading.State.READY, 0), false, true);
		Option ranarr = CropPack.options().stream().filter(o -> o.getKey().equals("RANARR")).findFirst().get();
		Errand.Bag bag = new Errand.Bag();
		bag.compost = 6;
		RunView storing = new RunView(guide, ranarr, null, List.of(), true, "your magic secateurs", null, null, errand(bag, Errand.Moment.PICKING, 3, false), null, false);
		assertEquals("No room left. Give your ultracompost to the tool leprechaun. He has it at every patch", storing.todo);
		assertTrue("the compost is outlined", storing.isUsing());
		assertTrue(storing.isAtLeprechaun() && !storing.isNoting());
		bag.notable = 5;
		RunView noting = new RunView(guide, ranarr, null, List.of(), true, null, null, null, errand(bag, Errand.Moment.PICKING, 3, false), null, false);
		assertEquals("Use a herb on him", noting.getSign());
		assertTrue(noting.isNoting() && noting.isAtLeprechaun());
		assertFalse("the seed stays out of it", noting.isUsing());
		assertEquals(InterfaceID.FarmingTools.SPADE, DestinationOverlay.slotFor("a spade"));
		assertEquals(InterfaceID.FarmingTools.DIBBER, DestinationOverlay.slotFor("a seed dibber"));
		assertEquals(InterfaceID.FarmingTools.RAKE, DestinationOverlay.slotFor("a rake"));
		assertEquals(InterfaceID.FarmingTools.SECATEURS, DestinationOverlay.slotFor("your magic secateurs"));
		RunView room = new RunView(guide, ranarr, null, List.of(), true, null, null, null, null, null, false);
		assertEquals("Pick it", room.getSign());
		assertFalse(room.isAtLeprechaun());
	}

	private static Errand errand(Errand.Bag bag, Errand.Moment moment, int next, boolean open)
	{
		return Errand.next(bag, moment, "a herb", true, next, open);
	}

	/** One visit does it all: herbs noted, compost handed over, and as much taken out as there's room for. */
	@Test
	public void oneVisitToTheLeprechaunIsEnough()
	{
		Errand.Bag bag = new Errand.Bag();
		bag.empty = 5;
		bag.notable = 7;
		bag.notedCompost = 8;
		assertNull("room to go on picking", errand(bag, Errand.Moment.PICKING, 3, false));
		assertEquals(Errand.Kind.NOTE, errand(bag, Errand.Moment.COMPOSTING, 3, false).kind);
		bag.notable = 0;
		bag.empty = 12;
		assertEquals(Errand.Kind.STORE, errand(bag, Errand.Moment.COMPOSTING, 3, false).kind);
		bag.notedCompost = 0;
		bag.stored = 8;
		bag.empty = 13;
		assertEquals("four fit next to a harvest, and that's all of them", "Get 4 ultracompost from the tool leprechaun", errand(bag, Errand.Moment.COMPOSTING, 3, true).todo);
		bag.compost = 1;
		bag.stored = 7;
		bag.empty = 12;
		assertEquals("3 ultracompost", errand(bag, Errand.Moment.COMPOSTING, 3, true).what);
		assertNull("walked off with one", errand(bag, Errand.Moment.COMPOSTING, 3, false));

		bag.compost = 2;
		bag.empty = 4;
		bag.notable = 7;
		assertEquals("Before you go: click a herb, then the tool leprechaun, to note them", errand(bag, Errand.Moment.LEAVING, 2, false).todo);
		assertNull("nothing else to pick", errand(bag, Errand.Moment.LEAVING, 0, false));
		bag.empty = 9;
		assertNull("the next lot fits", errand(bag, Errand.Moment.LEAVING, 2, false));
		bag.empty = 2;
		bag.sack = true;
		assertNull("herbs go in the sack", errand(bag, Errand.Moment.LEAVING, 2, false));
	}

	@Test
	public void herbsAreNotedWhenTheNextTreeNeedsTheRoom()
	{
		Errand.Bag bag = new Errand.Bag();
		bag.empty = 5;
		bag.notable = 7;
		assertNull("nothing left to pick", errand(bag, Errand.Moment.LEAVING, 0, false));
		bag.ahead = Errand.FRUIT;
		assertEquals("a fruit tree after this", Errand.Kind.NOTE, errand(bag, Errand.Moment.LEAVING, 0, false).kind);
		bag.junk = Map.of(ItemID.PLANTPOT_EMPTY, 1);
		assertEquals("one pot makes enough room", Errand.Kind.JUNK, errand(bag, Errand.Moment.LEAVING, 0, false).kind);
		bag.empty = 6;
		assertNull("it all fits", errand(bag, Errand.Moment.LEAVING, 0, false));
	}

	@Test
	public void emptyPotsGoBeforeTheBirdHouses()
	{
		Errand.Bag bag = new Errand.Bag();
		bag.empty = 3;
		assertNull("nothing to drop", Errand.clear(bag));
		bag.junk = Map.of(ItemID.PLANTPOT_EMPTY, 6);
		assertEquals("Drop your empty pots", Errand.clear(bag).todo);
		bag.empty = 9;
		assertNull("room enough", Errand.clear(bag));
		bag.dropping = true;
		assertEquals("all of them, once started", Errand.Kind.JUNK, Errand.clear(bag).kind);
	}

	@Test
	public void compostWaitsWhenPickingNeedsTheRoom()
	{
		Errand.Bag bag = new Errand.Bag();
		bag.stored = 5;
		bag.empty = 1;
		assertNull("the only slot there is", errand(bag, Errand.Moment.PICKING, 4, true));
		assertEquals(Errand.Kind.TAKE, errand(bag, Errand.Moment.COMPOSTING, 4, true).kind);
		bag.empty = 9;
		assertEquals("plenty, and he's here anyway", Errand.Kind.TAKE, errand(bag, Errand.Moment.PICKING, 4, true).kind);
	}

	private static List<String> visit(Errand.Bag bag, Errand.Moment moment, int next, String tool, boolean buckets, boolean open, int chosen)
	{
		return Visit.steps(Errand.plan(bag, moment, "a herb", true, next, open), tool, buckets, open, chosen, Set.of()).stream().map(s -> s.text).collect(Collectors.toList());
	}

	@Test
	public void theWholeVisitIsInOrder()
	{
		Errand.Bag bag = new Errand.Bag();
		bag.empty = 12;
		bag.notedCompost = 8;
		assertEquals(List.of("Exchange with the tool leprechaun", "Put in your empty buckets", "Click All", "Put in your ultracompost", "Click 1", "Click the ultracompost 4 times"),
			visit(bag, Errand.Moment.COMPOSTING, 3, null, true, false, -1));

		bag = new Errand.Bag();
		bag.empty = 12;
		bag.notedCompost = 4;
		assertEquals("all of it fits, so All is fine", List.of("Put in your ultracompost", "Take 4 ultracompost", "Take a spade"), visit(bag, Errand.Moment.COMPOSTING, 3, "a spade", false, true, InterfaceID.FarmingTools.QUANTITY_ALL));

		bag = new Errand.Bag();
		bag.empty = 4;
		bag.notable = 7;
		bag.compost = 3;
		assertEquals(List.of("Click a herb", "Click the tool leprechaun"), visit(bag, Errand.Moment.LEAVING, 3, null, true, false, -1));
		assertEquals("his window was opened first", List.of("Put in your empty buckets", "Close this window", "Click a herb", "Click the tool leprechaun"),
			visit(leaving(), Errand.Moment.LEAVING, 3, null, true, true, InterfaceID.FarmingTools.QUANTITY_ALL));

		bag = leaving();
		bag.compost = 0;
		bag.stored = 9;
		assertEquals("no need to open it twice", List.of("Click 1", "Click the ultracompost 2 times", "Close this window", "Click a herb", "Click the tool leprechaun"),
			visit(bag, Errand.Moment.LEAVING, 3, null, false, true, InterfaceID.FarmingTools.QUANTITY_ALL));
	}

	@Test
	public void itSaysHowOftenToClickForMoreThanOne()
	{
		Errand.Bag bag = new Errand.Bag();
		bag.empty = 12;
		bag.stored = 3;
		assertEquals(List.of("Click the ultracompost 3 times"), visit(bag, Errand.Moment.COMPOSTING, 3, null, false, true, InterfaceID.FarmingTools.QUANTITY_1));
		bag = new Errand.Bag();
		bag.empty = 12;
		bag.stored = 9;
		assertEquals("five would be too many", List.of("Click 1", "Click the ultracompost 4 times"), visit(bag, Errand.Moment.COMPOSTING, 3, null, false, true, InterfaceID.FarmingTools.QUANTITY_5));
		bag = new Errand.Bag();
		bag.empty = 12;
		bag.stored = 9;
		assertEquals(List.of("Take 1 ultracompost"), visit(bag, Errand.Moment.COMPOSTING, 0, null, false, true, InterfaceID.FarmingTools.QUANTITY_1));
	}

	@Test
	public void whatToClickInHisWindowStartsAtOne()
	{
		assertEquals("", Visit.number(0));
		assertEquals("1.", Visit.number(1));
	}

	@Test
	public void withTheLeftClickThereIsNoAmountToSet()
	{
		Set<String> swaps = Set.of("Store-All", "Remove-1", "Remove-5", "Remove-All");
		Errand.Bag bag = new Errand.Bag();
		bag.empty = 14;
		bag.notedCompost = 8;
		assertEquals(List.of("Exchange with the tool leprechaun", "Put in your ultracompost", "Click the ultracompost 2 times"), Visit.steps(Errand.plan(bag, Errand.Moment.COMPOSTING, "a herb", true, 5, false), null, false, false, -1, swaps)
			.stream().map(s -> s.text).collect(Collectors.toList()));
		bag = new Errand.Bag();
		bag.empty = 14;
		bag.stored = 3;
		assertEquals("all there is", List.of("Take 3 ultracompost"), Visit.steps(Errand.plan(bag, Errand.Moment.COMPOSTING, "a herb", true, 5, true), null, false, true, InterfaceID.FarmingTools.QUANTITY_1, swaps)
			.stream().map(s -> s.text).collect(Collectors.toList()));
	}

	@Test
	public void herbsAreNotedWhileStandingNextToTheLeprechaun()
	{
		Errand.Bag bag = new Errand.Bag();
		bag.empty = 5;
		bag.notable = 4;
		bag.compost = 1;
		assertNull("on the way back to the patch", errand(bag, Errand.Moment.COMPOSTING, 3, false));
		bag.beside = true;
		assertEquals(Errand.Kind.NOTE, errand(bag, Errand.Moment.COMPOSTING, 3, false).kind);
		assertNull("nothing left to pick after this", errand(bag, Errand.Moment.COMPOSTING, 0, false));
		assertEquals("and after opening his window for compost", List.of("Click the ultracompost 3 times", "Close this window", "Click a herb", "Click the tool leprechaun"),
			visit(beside(), Errand.Moment.COMPOSTING, 5, null, false, true, InterfaceID.FarmingTools.QUANTITY_1));
	}

	private static Errand.Bag beside()
	{
		Errand.Bag bag = new Errand.Bag();
		bag.empty = 7;
		bag.notable = 4;
		bag.stored = 9;
		bag.beside = true;
		return bag;
	}

	@Test
	public void onlyWhatHasToBeClickedIsPointedOut()
	{
		RunGuide guide = new RunGuide();
		Slot house = BirdHouses.slots().get(0);
		Option oak = BirdHouses.best(14, 4, Map.of(), Map.of(), true);
		guide.start(List.of(house));
		guide.goTo(house);
		guide.update(PatchReading.of(PatchReading.State.READY, 0), false, true);
		assertFalse("a click on the spot does it", view(guide, oak, oak.getPayment()).isClickingItem());
		guide.update(PatchReading.of(PatchReading.State.EMPTY, 0), false, true);
		assertFalse(view(guide, oak, oak.getPayment()).isClickingItem());
		guide.update(PatchReading.of(PatchReading.State.BUILT, 0), false, true);
		assertTrue("seeds are used on it", view(guide, oak, oak.getPayment()).isClickingItem());

		Slot herb = CropPack.herbPatches().get(1);
		guide.start(List.of(herb));
		guide.goTo(herb);
		guide.setWeedy(true);
		guide.update(PatchReading.of(PatchReading.State.EMPTY, 0), false, false);
		assertEquals("Rake if needed, then plant an oak bird house", view(guide, oak, null).todo);
		guide.update(PatchReading.of(PatchReading.State.EMPTY, 0), false, true);
		assertEquals("Rake the weeds", view(guide, oak, null).todo);
		assertEquals("Rake the weeds", view(guide, oak, null).getSign());
		assertFalse(view(guide, oak, null).isClickingItem());
		guide.setWeedy(false);
		assertEquals("Plant an oak bird house", view(guide, oak, null).todo);
		assertEquals("Plant it here", view(guide, oak, null).getSign());
		assertTrue(view(guide, oak, null).isClickingItem());
	}

	/** One level on the way made it a willow house, and other seeds. */
	@Test
	public void birdHousesUseWhatIsInTheInventory()
	{
		Option willow = BirdHouses.best(24, 1, Map.of(ItemID.ASGARNIAN_HOP_SEED, 900), Map.of(), true);
		Option held = BirdHouses.held(willow, Map.of(ItemID.BIRDHOUSE_OAK, 1, ItemID.ONION_SEED, 10));
		assertEquals("Oak bird house", held.getPlant().getName());
		assertEquals("Onion seed", held.getPayment().getName());
		assertSame("no change to show", held, BirdHouses.held(willow, Map.of(ItemID.BIRDHOUSE_OAK, 1, ItemID.ONION_SEED, 10)));
		assertSame(willow, BirdHouses.held(willow, Map.of()));
		assertSame(willow, BirdHouses.held(willow, Map.of(ItemID.BIRDHOUSE_WILLOW, 1, ItemID.ASGARNIAN_HOP_SEED, 10, ItemID.BIRDHOUSE_OAK, 2)));
	}

	private static Errand.Bag leaving()
	{
		Errand.Bag bag = new Errand.Bag();
		bag.empty = 4;
		bag.notable = 7;
		bag.compost = 3;
		return bag;
	}

	@Test
	public void compostNeverTakesTheRoomForTheHerbs()
	{
		Errand.Bag bag = new Errand.Bag();
		bag.stored = 50;
		bag.empty = 6;
		assertEquals("always one for here", 1, Errand.wanted(bag, Errand.Moment.COMPOSTING, 5));
		assertEquals(0, Errand.wanted(bag, Errand.Moment.LEAVING, 5));
		bag.empty = 12;
		assertEquals("the one for here is gone by the next patch", 4, Errand.wanted(bag, Errand.Moment.COMPOSTING, 5));
		assertEquals("not when there's still a harvest here", 3, Errand.wanted(bag, Errand.Moment.PICKING, 5));
		bag.junk = Map.of(ItemID.BUCKET_EMPTY, 2);
		assertEquals(6, Errand.wanted(bag, Errand.Moment.COMPOSTING, 5));
		bag.empty = 28;
		assertEquals(6, Errand.wanted(bag, Errand.Moment.COMPOSTING, 5));
		bag.stored = 0;
		bag.bottomless = true;
		assertEquals("Get your bottomless bucket from the tool leprechaun", errand(bag, Errand.Moment.COMPOSTING, 5, false).todo);
	}

	@Test
	public void aFullInventoryAlwaysGetsAnAnswer()
	{
		Errand.Bag bag = new Errand.Bag();
		assertEquals(Errand.Kind.DROP, errand(bag, Errand.Moment.PICKING, 0, false).kind);
		bag.notable = 1;
		assertEquals(Errand.Kind.NOTE, errand(bag, Errand.Moment.PICKING, 0, false).kind);
		bag.junk = Map.of(ItemID.BUCKET_EMPTY, 1);
		assertEquals("No room left. Drop your empty buckets", errand(bag, Errand.Moment.PICKING, 0, false).todo);
		bag.junk = Map.of();
		assertEquals(Errand.Kind.NOTE, errand(bag, Errand.Moment.PICKING, 0, false).kind);
		bag.compost = 2;
		assertEquals(Errand.Kind.STORE, errand(bag, Errand.Moment.PICKING, 0, false).kind);
		assertEquals("fruit isn't counted", Errand.Kind.NOTE, Errand.next(bag, Errand.Moment.PICKING, "the fruit", false, 0, false).kind);
	}

	@Test
	public void somethingDiseasedNeedsTheRightCure()
	{
		assertEquals(ItemID.PLANT_CURE, FarmingPack.cure(CropPack.HERB).getItemId());
		assertEquals(ItemID.PLANT_CURE, FarmingPack.cure(FarmingPack.HARDWOOD).getItemId());
		assertEquals(ItemID.SECATEURS, FarmingPack.cure(FarmingPack.FRUIT).getItemId());
		PatchReading sick = null;
		for (int i = 0; i < 256 && sick == null; i++)
		{
			PatchReading reading = tree(i);
			sick = reading != null && reading.getState() == PatchReading.State.DISEASED ? reading : null;
		}
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock));
		guide.goTo(varrock);
		guide.update(sick, false, true);
		Option yew = pack.options().stream().filter(o -> o.getKey().equals("YEW")).findFirst().get();
		RunView buying = new RunView(guide, yew, null, List.of(), true, null, null, null, null, "Lyra", false);
		assertEquals("Buy a plant cure from Lyra", buying.todo);
		assertNull("not what's planted after this", buying.getUseName());
		assertTrue("it grows on, so there's nothing to plant", buying.after.isEmpty());
		RunView curing = new RunView(guide, yew, FarmingPack.cure(CropPack.HERB), List.of(), true, null, null, null, null, null, false);
		assertEquals("Use the plant cure on it", curing.todo);
		assertTrue(curing.isUsing());
		assertEquals("Prune it with your secateurs", new RunView(guide, yew, FarmingPack.cure(FarmingPack.TREE), List.of(), true, null, null, null, null, null, false).todo);
		assertEquals("Cure it, or clear it", new RunView(guide, yew, null, List.of(), true, null, null, null, null, null, false).todo);
	}

	@Test
	public void theLastTreeIsNotMistakenForThisOne()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock, lumbridge));
		guide.goTo(varrock);
		guide.update(tree(45), true, true);
		assertEquals(RunGuide.Step.CHECK, guide.getStep());
		for (int i = 0; i < 4; i++)
		{
			guide.update(tree(48), true, true);
			assertFalse("nobody touched it yet", guide.isDone());
		}
		guide.update(tree(45), true, true);
		assertEquals("there it is", RunGuide.Step.CHECK, guide.getStep());
		guide.update(tree(3), false, true);
		guide.update(tree(48), false, true);
		assertEquals(RunGuide.Step.PAY, guide.getStep());
		guide.update(tree(48), true, true);
		assertTrue("no waiting after that", guide.isDone());

		guide.next();
		guide.goTo(lumbridge);
		int ticks = 0;
		while (!guide.isDone() && ticks < 50)
		{
			guide.update(tree(48), true, true);
			ticks++;
		}
		assertEquals("really growing, so on to the next", 8, ticks);

		guide.start(List.of(varrock));
		guide.goTo(varrock);
		guide.update(tree(3), true, false);
		guide.update(tree(3), true, true);
		guide.update(tree(48), true, true);
		assertFalse("an empty patch can look planted too", guide.isDone());
	}

	/** Eight empty pots and two herbs, with a contract for something else than what grows there. */
	@Test
	public void emptyPotsGoBeforeAFewHerbs()
	{
		Slot slot = CropPack.herbPatches().get(0);
		RunGuide guide = new RunGuide();
		guide.start(List.of(slot));
		guide.goTo(slot);
		guide.update(PatchReading.of(PatchReading.State.READY, 0), false, true);
		Option snapdragon = CropPack.options().stream().filter(o -> o.getKey().equals("SNAPDRAGON")).findFirst().get();
		Errand.Bag bag = new Errand.Bag();
		bag.junk = Map.of(ItemID.PLANTPOT_EMPTY, 8);
		bag.notable = 1;
		bag.notedCompost = 8;
		RunView full = new RunView(guide, snapdragon, null, List.of(), true, null, null, null, errand(bag, Errand.Moment.PICKING, 3, false), null, false);
		assertEquals("No room left. Drop your empty pots", full.todo);
		assertEquals("the pots are outlined, not the seed", ItemID.PLANTPOT_EMPTY, full.use.getItemId());
		assertTrue(full.isUsing());
		assertFalse("he doesn't take those", full.isAtLeprechaun());
		assertTrue(full.isDropping());
		bag.empty = 1;
		bag.notable = 2;
		assertNull("there is room, so no need to ask", errand(bag, Errand.Moment.PICKING, 3, false));
		bag.dropping = true;
		bag.junk = Map.of(ItemID.PLANTPOT_EMPTY, 1);
		assertEquals("the rest of them too", "Drop your empty pots", errand(bag, Errand.Moment.PICKING, 3, false).todo);
		bag.junk = Map.of();
		assertNull(errand(bag, Errand.Moment.PICKING, 3, false));
		bag.empty = 0;
		bag.junk = Map.of(ItemID.PLANTPOT_EMPTY, 8);
		bag.dropping = false;
		bag.notable = 9;
		assertEquals("more room for less work", Errand.Kind.NOTE, errand(bag, Errand.Moment.PICKING, 3, false).kind);
		assertEquals("pots and no fruit yet", Errand.Kind.JUNK, fruitErrand(8, 0).kind);
		assertEquals(Errand.Kind.NOTE, fruitErrand(2, 5).kind);
	}

	@Test
	public void aBushHasNoStump()
	{
		for (Slot slot : CropPack.contractPatches())
		{
			RunGuide guide = new RunGuide();
			guide.start(List.of(slot));
			guide.goTo(slot);
			guide.update(PatchReading.of(PatchReading.State.CHECKED, 0), false, true);
			RunView view = new RunView(guide, null, null, List.of(), true, null, null, null, null, null, false);
			boolean bush = slot.getKind().equals(CropPack.BUSH) || slot.getKind().equals(CropPack.CACTUS);
			assertEquals(slot.getKind(), bush ? "Pick what's on it, then dig it up" : "Chop the old tree down, then dig up the stump", view.todo);
			assertEquals(slot.getKind(), bush ? "Pick it, then dig it up" : "Chop it, then dig up the stump", view.getSign());
		}
	}

	@Test
	public void goingBackToTheBankKeepsTheCount()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock, lumbridge));
		guide.goTo(varrock);
		guide.holdOff();
		assertNull(guide.getCurrent());
		assertEquals(List.of(varrock, lumbridge), guide.getLeft());
		assertEquals(1, guide.getStopNumber());
		assertEquals(2, guide.getTotal());
	}

	@Test
	public void anEmptyVialIsJunkToo()
	{
		assertTrue(Errand.JUNK.contains(ItemID.VIAL_EMPTY));
		assertEquals("empty vials", Errand.junk(Set.of(ItemID.VIAL_EMPTY)));
		assertEquals("what a garden pie leaves", "pie dishes and weeds", Errand.junk(Set.of(ItemID.PIEDISH, ItemID.WEEDS)));
		assertEquals("empty pots, buckets, vials, pie dishes and weeds", Errand.junk(Set.copyOf(Errand.JUNK)));
	}

	@Test
	public void droppingJunkSavesNoting()
	{
		Errand.Bag bag = new Errand.Bag();
		bag.junk = Map.of(ItemID.WEEDS, 3, ItemID.BUCKET_EMPTY, 1, ItemID.PLANTPOT_EMPTY, 1);
		bag.empty = 5;
		bag.fresh = true;
		Errand first = errand(bag, Errand.Moment.PICKING, 3, false);
		assertEquals("a harvest wouldn't fit", "Drop your empty pots, buckets and weeds", first.todo);
		assertEquals("Empty pots, buckets and weeds", first.use.getName());
		bag.fresh = false;
		assertNull("not halfway through picking", errand(bag, Errand.Moment.PICKING, 3, false));
		bag.fresh = true;
		bag.empty = 9;
		assertNull("it fits", errand(bag, Errand.Moment.PICKING, 3, false));
		bag.notable = 7;
		bag.empty = 4;
		assertEquals("Before you go: drop your empty pots, buckets and weeds", errand(bag, Errand.Moment.LEAVING, 3, false).todo);
		bag.empty = 3;
		assertEquals("that wouldn't be enough", Errand.Kind.NOTE, errand(bag, Errand.Moment.LEAVING, 3, false).kind);
		assertEquals("weeds", Errand.junk(java.util.Set.of(ItemID.WEEDS)));
		assertEquals("empty buckets and weeds", Errand.junk(java.util.Set.of(ItemID.WEEDS, ItemID.BUCKET_EMPTY)));
	}

	private static Errand fruitErrand(int pots, int fruit)
	{
		Errand.Bag bag = new Errand.Bag();
		bag.junk = Map.of(ItemID.PLANTPOT_EMPTY, pots);
		bag.notable = fruit;
		return Errand.next(bag, Errand.Moment.PICKING, "the fruit", false, 0, false);
	}

	/** Yew logs over an oak would look like that's what grows there. */
	@Test
	public void theSignOnlyNamesWhatThisStepTakes()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock));
		guide.goTo(varrock);
		Option yew = pack.options().stream().filter(o -> o.getKey().equals("YEW")).findFirst().get();
		guide.update(tree(45), false, true);
		assertEquals(RunGuide.Step.CHECK, guide.getStep());
		assertFalse("not the sapling yet", view(guide, yew, null).isNaming());
		guide.update(tree(46), false, true);
		assertEquals(RunGuide.Step.CLEAR, guide.getStep());
		assertFalse("by hand", view(guide, yew, null).isNaming());
		assertEquals("200 x Coins", view(guide, yew, new Supply(ItemID.COINS, "Coins", 200)).getUseName());
		assertTrue(view(guide, yew, new Supply(ItemID.COINS, "Coins", 200)).isNaming());
		guide.update(tree(3), false, true);
		assertTrue("now it is", view(guide, yew, null).isNaming());

		RunGuide fruit = new RunGuide();
		Slot catherby = pack.slots().stream().filter(s -> s.getKind().equals(FarmingPack.FRUIT)).findFirst().get();
		fruit.start(List.of(catherby));
		fruit.goTo(catherby);
		fruit.update(fruitTree(175), false, true, true, false);
		assertEquals(RunGuide.Step.FRUIT, fruit.getStep());
		assertFalse("an apple tree isn't an orange sapling", view(fruit, yew, null).isNaming());
	}

	@Test
	public void aMissingSeedIsFetchedOrSaidToBeGone()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock));
		guide.goTo(varrock);
		guide.update(tree(3), false, true);
		Option yew = pack.options().stream().filter(o -> o.getKey().equals("YEW")).findFirst().get();
		RunView fetching = new RunView(guide, yew, null, List.of(), true, null, null, null, null, null, true);
		assertEquals("Get a yew sapling from the bank first, or press Next stop", fetching.todo);
		RunView gone = new RunView(guide, yew, null, List.of(), true, null, null, null, Errand.outOf("yew sapling"), null, false);
		assertEquals("You have no yew sapling left, so you'll go on to the next stop", gone.todo);
		assertFalse("there's none to use", gone.isNaming());
		assertFalse(gone.isAtLeprechaun());
	}

	private static RunView view(RunGuide guide, Option plant, Supply care)
	{
		return new RunView(guide, plant, care, List.of(), true, null, null, null, null, null, false);
	}

	@Test
	public void theGuildmasterNeedsAFreeSlot()
	{
		Errand.Bag bag = new Errand.Bag();
		bag.notable = 15;
		assertEquals("Before you go: click what you picked, then the tool leprechaun, to note them",
			Errand.next(bag, Errand.Moment.LEAVING, Errand.CROPS, true, 1, false).todo);
		assertEquals(Errand.Kind.NOTE, Errand.forReward(bag, Errand.CROPS).kind);
		assertTrue(Errand.forReward(bag, Errand.CROPS).todo.startsWith("No room for your reward. Click what you picked"));
		bag.junk = Map.of(ItemID.BUCKET_EMPTY, 2);
		assertEquals("quicker", "No room for your reward. Drop your empty buckets", Errand.forReward(bag, Errand.CROPS).todo);
		bag.junk = Map.of();
		bag.notable = 0;
		assertEquals(Errand.Kind.DROP, Errand.forReward(bag, Errand.CROPS).kind);
		assertTrue(CropPack.isPickedCrop(ItemID.CABBAGE));
		assertTrue(CropPack.isPickedCrop(ItemID.SWEETCORN));
		assertFalse("herbs are noted as herbs", CropPack.isPickedCrop(ItemID.RANARR_WEED));
		assertFalse(CropPack.isPickedCrop(ItemID.SPADE));
	}

	@Test
	public void compostPutBackWasntUsed()
	{
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock));
		guide.goTo(varrock);
		guide.update(tree(3), false, true);
		guide.update(tree(48), false, true);
		assertFalse(guide.sawPayment(6, 1));
		guide.putAway();
		assertFalse("put one back with the tool leprechaun", guide.sawPayment(5, 1));
		assertTrue("used one", guide.sawPayment(4, 1));
	}

	@Test
	public void clearingATreeWithoutEnoughCoins()
	{
		RunGuide guide = new RunGuide();
		Slot tree = new FarmingPack().slots().stream().filter(s -> s.getKind().equals(FarmingPack.FRUIT)).findFirst().orElseThrow();
		guide.start(List.of(tree));
		guide.goTo(tree);
		guide.update(PatchReading.of(PatchReading.State.CHECKED, 0), false, true);
		assertEquals(RunGuide.Step.CLEAR, guide.getStep());
		RunView fetching = new RunView(guide, null, new Supply(ItemID.COINS, "Coins", 200), List.of(), true, null, null, null, null, null, true);
		assertEquals("Get 200 coins from the bank first, or press Next stop", fetching.todo);
		assertEquals("Get this from the bank", fetching.getSign());
		assertFalse("the gardener comes after that", fetching.isPaying());
		RunView paying = new RunView(guide, null, new Supply(ItemID.COINS, "Coins", 200), List.of(), true, null, null, null, null, null, false);
		assertTrue(paying.isPaying());
		RunView broke = new RunView(guide, null, null, List.of(), true, null, null, null, Errand.unpaid(200), null, false);
		assertEquals("Clearing this tree takes 200 coins or an axe. Press Next stop to go on", broke.todo);
		assertFalse(broke.isAtLeprechaun());
	}

	@Test
	public void whatDiedCanBeBroughtBack()
	{
		PatchReading dead = null;
		for (int i = 0; i < 256 && dead == null; i++)
		{
			PatchReading reading = tree(i);
			dead = reading != null && reading.getState() == PatchReading.State.DEAD ? reading : null;
		}
		RunGuide guide = new RunGuide();
		guide.start(List.of(varrock));
		guide.goTo(varrock);
		guide.setReviving(true);
		guide.update(dead, false, true);
		assertEquals(RunGuide.Step.REVIVE, guide.getStep());
		guide.setReviving(false);
		guide.update(dead, false, true);
		assertEquals("out of runes", RunGuide.Step.BURY, guide.getStep());
		guide.setReviving(true);
		guide.update(tree(3), false, true);
		assertEquals("it didn't work, which clears it", RunGuide.Step.PLANT, guide.getStep());
		guide.update(tree(48), false, true);
		assertEquals("it did, so it can be paid for", RunGuide.Step.PAY, guide.getStep());
	}

	@Test
	public void bringingBackTakesRunesAndHasToBeWorthThem()
	{
		Map<Integer, Integer> runes = new java.util.HashMap<>(Map.of(ItemID.EARTHRUNE, 20, ItemID.DUSTRUNE, 5, ItemID.BLOODRUNE, 8, ItemID.NATURERUNE, 12, ItemID.SOULRUNE, 8));
		assertTrue(Revival.hasRunes(runes, java.util.Set.of()));
		runes.remove(ItemID.DUSTRUNE);
		assertFalse(Revival.hasRunes(runes, java.util.Set.of()));
		assertTrue("a staff gives the earth", Revival.hasRunes(runes, java.util.Set.of(ItemID.STAFF_OF_EARTH)));
		runes.put(ItemID.SOULRUNE, 7);
		assertFalse(Revival.hasRunes(runes, java.util.Set.of(ItemID.STAFF_OF_EARTH)));
		Option oak = pack.options().stream().filter(o -> o.getKey().equals("OAK")).findFirst().get();
		Map<Integer, Long> prices = new java.util.HashMap<>(Map.of(ItemID.EARTHRUNE, 5L, ItemID.BLOODRUNE, 300L, ItemID.NATURERUNE, 100L, ItemID.SOULRUNE, 300L, oak.getPlant().getItemId(), 500L));
		assertFalse("a cheap sapling", Revival.isWorthIt(oak, 99, prices));
		prices.put(oak.getPlant().getItemId(), 50_000L);
		assertTrue(Revival.isWorthIt(oak, 78, prices));
		assertTrue("nobody knows what it was", Revival.isWorthIt(null, 78, prices));
	}

	@Test
	public void whatToAddToThePouch()
	{
		Map<Integer, Integer> all = Map.of(ItemID.DUSTRUNE, 40, ItemID.BLOODRUNE, 100, ItemID.NATURERUNE, 100, ItemID.SOULRUNE, 100);
		List<Supply> missing = Revival.missing(Map.of(ItemID.NATURERUNE, 5), all, java.util.Set.of());
		assertEquals("dust runes when there's no earth", ItemID.DUSTRUNE, missing.get(0).getItemId());
		assertEquals(4, missing.size());
		assertEquals("with the 5 already there", 12, missing.get(2).getQuantity());
		assertEquals("a staff saves the earth runes", 3, Revival.missing(Map.of(), all, java.util.Set.of(ItemID.STAFF_OF_EARTH)).size());
		assertEquals(ItemID.DUSTRUNE, Revival.loose(Map.of(), Map.of(), all, java.util.Set.of()).getItemId());
		assertEquals("the one the pouch doesn't have", ItemID.SOULRUNE,
			Revival.loose(Map.of(), Map.of(ItemID.DUSTRUNE, 1, ItemID.BLOODRUNE, 1, ItemID.NATURERUNE, 1), all, java.util.Set.of()).getItemId());
		assertEquals("the one that's loose already", ItemID.BLOODRUNE, Revival.loose(Map.of(ItemID.BLOODRUNE, 9), Map.of(), all, java.util.Set.of()).getItemId());
		assertNull(Revival.loose(Map.of(), Map.of(), all, java.util.Set.of(ItemID.STAFF_OF_EARTH)));
		assertTrue(Revival.canAdd(Map.of(), all, java.util.Set.of()));
		Map<Integer, Integer> mixed = Map.of(ItemID.EARTHRUNE, 15, ItemID.DUSTRUNE, 10, ItemID.BLOODRUNE, 8, ItemID.NATURERUNE, 12, ItemID.SOULRUNE, 8);
		assertFalse("there's nothing to mark for that", Revival.canAdd(Map.of(), mixed, java.util.Set.of()));
		assertTrue("the rest is carried already", Revival.canAdd(Map.of(ItemID.EARTHRUNE, 15), mixed, java.util.Set.of()));
	}
}
