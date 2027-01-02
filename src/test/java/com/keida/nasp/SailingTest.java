package com.keida.nasp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.keida.nasp.core.Supply;
import com.keida.nasp.sailing.Boat;
import com.keida.nasp.sailing.Chart;
import com.keida.nasp.sailing.Courier;
import com.keida.nasp.sailing.CourierPlanner;
import com.keida.nasp.sailing.Crewmate;
import com.keida.nasp.sailing.Delivery;
import com.keida.nasp.sailing.Dock;
import com.keida.nasp.sailing.Method;
import com.keida.nasp.sailing.Place;
import com.keida.nasp.sailing.Plans;
import com.keida.nasp.sailing.Port;
import com.keida.nasp.sailing.RaceProgress;
import com.keida.nasp.sailing.RaceSearch;
import com.keida.nasp.sailing.RaceSpot;
import com.keida.nasp.sailing.RateMeter;
import com.keida.nasp.sailing.Reach;
import com.keida.nasp.sailing.Refit;
import com.keida.nasp.sailing.RepairKit;
import com.keida.nasp.sailing.Shoal;
import com.keida.nasp.sailing.Voyage;
import com.keida.nasp.sailing.Waters;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;
import net.runelite.api.Experience;
import net.runelite.api.MenuEntry;
import net.runelite.api.Quest;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;


public class SailingTest
{
	/** What's open at level 5. */
	private static final List<Dock> DOCKS = Dock.all().stream().filter(d -> d.getLevel() <= 5).collect(Collectors.toList());
	private static final Port SARIM = Port.PORT_SARIM;
	private static final Port PANDEMONIUM = Port.PANDEMONIUM;
	private static final Port MUSA = Port.MUSA_POINT;

	private final Courier out = new Courier(8664, 1, "Platebodies", 1, SARIM, SARIM, PANDEMONIUM, 1, 78, 100);
	private final Courier outToo = new Courier(8670, 2, "Battleaxes", 1, SARIM, SARIM, PANDEMONIUM, 1, 78, 100);
	private final Courier there = new Courier(8665, 3, "Spice", 1, SARIM, PANDEMONIUM, SARIM, 1, 155, 100);
	private final Courier farther = new Courier(8671, 4, "Fish", 10, SARIM, SARIM, MUSA, 1, 99, 100);
	private final Courier back = new Courier(8684, 5, "Steel", 1, PANDEMONIUM, SARIM, PANDEMONIUM, 1, 155, 100);
	private final CourierPlanner planner = new CourierPlanner(1.5, List.of(out, there, back, farther));

	private static List<Delivery> fresh(Courier... tasks)
	{
		return java.util.Arrays.stream(tasks).map(t -> new Delivery(t, 0, 0)).collect(Collectors.toList());
	}

	@Test
	public void portsKnowHowFarApartTheyAre()
	{
		assertEquals(234, SARIM.distanceTo(PANDEMONIUM));
		assertEquals(234, PANDEMONIUM.distanceTo(SARIM));
		assertEquals(0, MUSA.distanceTo(MUSA));
		for (Port a : Port.values())
		{
			for (Port b : Port.values())
			{
				assertTrue(a + " " + b, a == b || a.distanceTo(b) > 20);
			}
		}
		assertEquals(PANDEMONIUM, Port.fromRow(8588));
		assertNull(Port.fromRow(1));
	}

	@Test
	public void taskSlotsGrowWithLevel()
	{
		assertEquals(1, CourierPlanner.slots(6));
		assertEquals(2, CourierPlanner.slots(7));
		assertEquals(3, CourierPlanner.slots(28));
		assertEquals(5, CourierPlanner.slots(99));
	}

	@Test
	public void endingWithoutANoticeBoardCostsTheTripOn()
	{
		Port end = Port.LANDS_END;
		Port quiet = Port.HOSIDIUS;
		assertFalse(quiet.hasBoard());
		Courier there = new Courier(1, 1, "Fish", 5, end, end, quiet, 1, 200, 100);
		Courier home = new Courier(2, 2, "Vegetables", 5, end, quiet, end, 1, 200, 100);
		assertTrue(planner.rate(fresh(there, home), end) > 1.4 * planner.rate(fresh(there), end));
		assertEquals(2, planner.pick(List.of(there, home), List.of(), 2, end).size());
	}

	@Test
	public void picksGoTogetherWithWhatsAlreadyTaken()
	{
		// Heading for the Pandemonium anyway, so the task on the way pays better than one somewhere else.
		assertEquals(List.of(there), planner.pick(List.of(there, farther), fresh(out), 1, SARIM));
		assertTrue("no room", planner.pick(List.of(there), fresh(out), 0, SARIM).isEmpty());
	}

	@Test
	public void deliveriesKnowWhatsNext()
	{
		Courier two = new Courier(1, 9, "Books", 1, SARIM, SARIM, MUSA, 2, 500, 100);
		Delivery half = new Delivery(two, 1, 0);
		assertFalse(half.isFetched());
		assertEquals(SARIM, half.getNextPort());
		assertEquals(1, half.getLeft());
		Delivery aboard = new Delivery(two, 2, 1);
		assertEquals(MUSA, aboard.getNextPort());
		assertEquals(1, aboard.getLeft());
	}

	@Test
	public void theBoardHasToBeWithinReach()
	{
		assertEquals(SARIM, planner.bestBoard(1, SARIM.getX(), SARIM.getY()));
		assertTrue(planner.bestRate(1) > 1000);
		assertEquals(0, new CourierPlanner(1.5, List.of(farther)).bestRate(5), 0);
		assertNull(new CourierPlanner(1.5, List.of(farther)).bestBoard(5, 0, 0));
	}

	@Test
	public void combinationsStayQuick()
	{
		List<Courier> many = new java.util.ArrayList<>();
		for (Port to : Port.values())
		{
			if (to != SARIM)
			{
				many.add(new Courier(many.size(), many.size(), to.getLabel(), 1, SARIM, SARIM, to, 1, SARIM.distanceTo(to), 100));
			}
		}
		long start = System.nanoTime();
		assertTrue(planner.pick(many, List.of(), 5, SARIM).size() <= 5);
		assertTrue("too slow for the client", System.nanoTime() - start < 500_000_000L);
	}

	@Test
	public void chartsAreAllThere()
	{
		List<Chart> all = Chart.all();
		assertTrue(all.size() + " charts", all.size() == 358);
		assertTrue(all.stream().allMatch(c -> c.getX() > 0 && c.getY() > 0 && c.getVarbit() > 0 && !c.getTodo().isEmpty() && !c.getSea().isEmpty()));
		assertTrue("plenty to do before any quest", all.stream().filter(c -> c.isOpen(1)).count() > 100);
	}

	@Test
	public void aSeaThatCanBeFinishedIsWorthMore()
	{
		List<Chart> here = Chart.bestSea(Chart.all(), 1, SARIM.getX(), SARIM.getY());
		assertFalse(here.isEmpty());
		assertEquals("one sea at a time", 1, here.stream().map(Chart::getSea).distinct().count());
		assertTrue(here.stream().allMatch(c -> c.isOpen(1)));
		// Charting it all leaves the next sea, until there's nothing left.
		Set<Chart> left = new HashSet<>(Chart.all());
		int seas = 0;
		for (List<Chart> sea = here; !sea.isEmpty(); sea = Chart.bestSea(left, 1, SARIM.getX(), SARIM.getY()))
		{
			left.removeAll(sea);
			seas++;
		}
		assertTrue(seas > 10);
		assertTrue(left.stream().noneMatch(c -> c.isOpen(1)));
	}

	private static double rate(Method method, int level)
	{
		return method == Method.COURIERS ? 4000 : method.rate(level, 1);
	}

	@Test
	public void theRoadUsesActivitiesAndNeverQuests()
	{
		Voyage voyage = new Voyage(0, 40, EnumSet.of(Method.CHARTING, Method.COURIERS, Method.TEMPOR), SailingTest::rate, SailingTest::rate, Chart.all());
		assertTrue(voyage.isReached());
		assertEquals(Method.CHARTING, voyage.getLegs().get(0).getMethod());
		Voyage.Leg last = voyage.getLegs().get(voyage.getLegs().size() - 1);
		assertEquals(Method.TEMPOR, last.getMethod());
		assertEquals(30, last.getFrom());
		assertEquals(40, last.getTo());
		double hours = (Experience.getXpForLevel(40) - Experience.getXpForLevel(30)) / 19_342.0;
		assertEquals(hours, last.getHours(), 0.01);
	}

	@Test
	public void aSlowerPlayerGetsTheSamePlanWithAnHonestTime()
	{
		Set<Method> on = EnumSet.of(Method.COURIERS, Method.TEMPOR);
		Voyage usual = new Voyage(Experience.getXpForLevel(30), 40, on, SailingTest::rate, SailingTest::rate, List.of());
		Voyage slow = new Voyage(Experience.getXpForLevel(30), 40, on, SailingTest::rate, (m, l) -> rate(m, l) / (m == Method.TEMPOR ? 10 : 1), List.of());
		assertEquals(Method.TEMPOR, slow.getLegs().get(0).getMethod());
		assertEquals(usual.getHours() * 10, slow.getHours(), 0.01);
	}

	@Test
	public void switchedOffMeansOff()
	{
		Voyage couriers = new Voyage(0, 40, EnumSet.of(Method.COURIERS), SailingTest::rate, SailingTest::rate, Chart.all());
		assertEquals(1, couriers.getLegs().size());
		assertFalse("nothing left to do", new Voyage(0, 40, EnumSet.noneOf(Method.class), SailingTest::rate, SailingTest::rate, Chart.all()).isReached());
		assertFalse("trials don't open until 30", new Voyage(0, 40, EnumSet.of(Method.TEMPOR), SailingTest::rate, SailingTest::rate, Chart.all()).isReached());
		assertTrue("already there", new Voyage(Experience.getXpForLevel(40), 40, EnumSet.of(Method.TEMPOR), SailingTest::rate, SailingTest::rate, Chart.all()).getLegs().isEmpty());
	}

	@Test
	public void chartsRunOut()
	{
		Voyage voyage = new Voyage(0, 60, EnumSet.of(Method.CHARTING, Method.COURIERS), SailingTest::rate, SailingTest::rate, List.of());
		assertEquals(Method.COURIERS, voyage.getLegs().get(0).getMethod());
		assertEquals(1, voyage.getLegs().size());
	}

	@Test
	public void trialRatesFollowTheRank()
	{
		assertEquals(0, Method.TEMPOR.rate(29, 3), 0);
		assertEquals(19_342, Method.TEMPOR.rate(30, 0), 0);
		assertEquals(24_519, Method.TEMPOR.rate(30, 3), 0);
		assertEquals(10_000, Method.CHARTING.rate(22, 0), 0);
		assertTrue(Method.CHARTING.rate(1, 0) < Method.CHARTING.rate(12, 0));
		assertEquals("barracuda", Method.wreckName(2));
	}

	@Test
	public void theRealRateNeedsAFewMinutesAndSkipsBreaks()
	{
		RateMeter meter = new RateMeter();
		long now = 1_000_000;
		meter.start(now);
		meter.gain(100, now += 60);
		assertEquals("too soon to say", 0, meter.getRate(), 0);
		for (int i = 0; i < 9; i++)
		{
			meter.gain(100, now += 60);
		}
		assertEquals(6000, meter.getRate(), 1);
		meter.gain(100, now += 60 * 60);
		assertEquals("lunch doesn't count", 6000, meter.getRate(), 1);
		assertEquals(6000, RateMeter.load(meter.save()).getRate(), 1);
		assertEquals(0, RateMeter.load("soup").getRate(), 0);
	}

	private static final Set<Method> TRIALS = EnumSet.of(Method.COURIERS, Method.TEMPOR, Method.JUBBLY, Method.GWENITH);

	/** A boat with these parts, and nothing known about what else is on it. */
	private static int[] boat(int kind, int hull, int sails, int helm, int keel)
	{
		int[] boat = new int[Refit.Part.values().length];
		Arrays.fill(boat, -1);
		System.arraycopy(new int[]{kind, hull, sails, helm, keel, 0}, 0, boat, 0, 6);
		return boat;
	}

	private static Refit refit(int[] raft, int[] skiff, int[] sloop, int level, int construction, int goal, Set<Method> on)
	{
		int[][] boats = {raft, skiff, sloop};
		double hours = road(boats, boats, level, goal, on, l -> true);
		return Refit.next(boats, level, construction, goal, on, hours,
			r -> hours - road(boats, r.fit(boats), level, goal, on, l -> l >= r.getSailing() && l < r.getUntil(construction)));
	}

	private static double road(int[][] boats, int[][] with, int level, int goal, Set<Method> on, IntPredicate when)
	{
		return new Voyage(Experience.getXpForLevel(level), goal, on, SailingTest::rate, (m, l) -> Refit.rate(m, l, rate(m, l), when.test(l) ? with : boats, 2), List.of()).getHours();
	}

	private static String next(int[] skiff, int level, int construction, int goal)
	{
		Refit next = refit(null, skiff, null, level, construction, goal, TRIALS);
		return next == null ? null : next.getName();
	}

	private static List<String> ready(int[] boat, int level, int construction, Method... on)
	{
		int[][] boats = new int[3][];
		boats[boat[0]] = boat;
		return Refit.ready(boats, boat[0], level, construction, 99, Set.of(on)).stream().map(Refit::getName).collect(Collectors.toList());
	}

	@Test
	public void everythingInOneTrip()
	{
		assertEquals(List.of("Oak hull", "Iron keel", "Oak mast and linen sails", "Iron helm"), ready(boat(1, 0, 0, 0, 0), 24, 30, Method.COURIERS));
		assertEquals("only what's better", List.of("Iron keel"), ready(boat(1, 1, 1, 1, 0), 24, 30, Method.COURIERS));
		assertEquals("the best of each", List.of("Teak hull"), ready(boat(1, 0, 1, 1, 1), 35, 30, Method.COURIERS));
		assertEquals("a raft has no keel", List.of("Oak base", "Iron helm"), ready(boat(0, 0, 1, 0, 0), 22, 30, Method.COURIERS));
		int[] bare = boat(1, 1, 1, 1, 1);
		bare[Refit.Part.HOOK.ordinal()] = 1;
		assertEquals("for who salvages", List.of("Iron salvaging hook"), ready(bare, 24, 30, Method.SALVAGING));
		assertEquals(List.of(), ready(bare, 24, 30, Method.COURIERS));
	}

	@Test
	public void buyingAheadStopsAtTheGoal()
	{
		int[] skiff = boat(1, 1, 1, 1, 0);
		assertEquals("the next of each, the first to open first", List.of("Teak hull", "Teak mast and canvas sails", "Steel helm", "Steel keel"), later(skiff, 24, 40));
		assertEquals(List.of("Teak hull", "Teak mast and canvas sails"), later(skiff, 24, 36));
		assertEquals("not what can be built now", List.of("Steel helm", "Steel keel"), later(skiff, 36, 40));
		assertEquals("the one after that waits", List.of("Mahogany hull", "Mahogany mast and canvas sails"), later(boat(1, 2, 2, 2, 2), 40, 53));
	}

	private static List<String> later(int[] skiff, int level, int goal)
	{
		int[][] boats = {null, skiff, null};
		Set<Method> on = EnumSet.of(Method.COURIERS);
		return Refit.later(boats, 1, level, 99, goal, on, Refit.ready(boats, 1, level, 99, goal, on)).stream().map(Refit::getName).collect(Collectors.toList());
	}

	@Test
	public void aRaftWillDoUntilTheTrials()
	{
		assertNull(refit(null, null, null, 5, 1, 12, TRIALS));
		assertNull(refit(null, null, null, 5, 1, 30, TRIALS));
		assertEquals("Skiff", refit(null, null, null, 15, 1, 31, TRIALS).getName());
		int[] raft = boat(0, 0, 0, 0, 0);
		assertNull("not before it can be built", refit(raft, null, null, 5, 1, 16, TRIALS));
		assertEquals("Iron helm", refit(raft, null, null, 5, 1, 22, TRIALS).getName());
		assertEquals("a raft takes less", 4, refit(raft, null, null, 5, 1, 22, TRIALS).getMaterials().get(1).getQuantity());
		assertEquals("a skiff's, if there is one", 6, refit(raft, boat(1, 0, 0, 0, 0), null, 5, 1, 22, TRIALS).getMaterials().get(1).getQuantity());
		raft = boat(0, 0, 0, 1, 0);
		assertEquals("Oak base", refit(raft, null, null, 5, 1, 22, TRIALS).getName());
		assertNull("not before it can be built", refit(raft, null, null, 5, 1, 19, TRIALS));
		assertNull(refit(boat(0, 1, 0, 1, 0), null, null, 5, 1, 22, TRIALS));
	}

	@Test
	public void theBoatGetsWhatTheTrialsNeedFirst()
	{
		assertEquals("Iron helm", next(boat(1, 0, 0, 0, 0), 30, 30, 50));
		assertEquals("Oak mast and linen sails", next(boat(1, 0, 0, 1, 0), 30, 30, 50));
		assertEquals("a better one will do right away", "Mithril helm", next(boat(1, 0, 0, 0, 0), 60, 60, 80));
		assertEquals("Adamant keel", next(boat(1, 2, 3, 3, 0), 72, 70, 90));
		assertEquals("nothing for a trial past the goal", "Teak hull", next(boat(1, 0, 1, 1, 0), 32, 30, 50));
	}

	@Test
	public void aFasterHullIsSuggestedWhenItSavesTime()
	{
		assertEquals("straight to the best that can be built", "Camphor hull", next(boat(1, 0, 3, 3, 4), 73, 70, 90));
		assertEquals("only as far as Construction goes", "Teak hull", next(boat(1, 0, 3, 3, 4), 73, 50, 90));
		assertEquals("a shipwright helps with the easier ones", "Teak hull", next(boat(1, 0, 3, 3, 4), 73, 1, 90));
		assertEquals("no point in a stronger hull that's no faster", "Mahogany mast and canvas sails", next(boat(1, 2, 2, 3, 4), 60, 99, 80));
		assertEquals("Camphor hull", next(boat(1, 2, 4, 3, 4), 70, 99, 85));
		assertFalse("it isn't worth it this close to the goal", "Camphor hull".equals(next(boat(1, 2, 4, 3, 4), 69, 99, 70)));
		assertNull("done", next(boat(1, 0, 0, 0, 0), 80, 99, 80));
	}

	@Test
	public void whatIsNotKnownIsNotCalledMissing()
	{
		int[] skiff = boat(1, 4, 4, 4, 4);
		assertEquals("Ironwood mast and cotton sails", next(skiff, 84, 99, 90));
		skiff[Refit.Part.EXTRACTOR.ordinal()] = 0;
		assertEquals("Crystal extractor", next(skiff, 84, 99, 90));
		skiff[Refit.Part.EXTRACTOR.ordinal()] = 1;
		assertEquals("Ironwood mast and cotton sails", next(skiff, 84, 99, 90));
	}

	@Test
	public void salvagersGetHooksAndASloop()
	{
		Set<Method> on = EnumSet.of(Method.SALVAGING);
		int[] skiff = boat(1, 2, 0, 1, 0);
		skiff[Refit.Part.HOOK.ordinal()] = 0;
		assertEquals("there's no salvaging without one", "Steel salvaging hook", refit(null, skiff, null, 30, 30, 50, on).getName());
		skiff[Refit.Part.HOOK.ordinal()] = 4;
		skiff[Refit.Part.STATION.ordinal()] = 1;
		assertEquals("Sloop", refit(null, skiff, null, 60, 60, 80, on).getName());
		int[] sloop = boat(2, 2, 0, 1, 0);
		sloop[Refit.Part.HOOK.ordinal()] = 4;
		sloop[Refit.Part.STATION.ordinal()] = 0;
		assertEquals("Adamant salvaging hook", refit(null, skiff, sloop, 60, 60, 80, on).getName());
		sloop[Refit.Part.HOOK.ordinal()] = 5;
		assertEquals("Salvaging station", refit(null, skiff, sloop, 60, 60, 80, on).getName());
		sloop[Refit.Part.STATION.ordinal()] = 1;
		assertEquals("something to get ready for", "Adamant helm", refit(null, skiff, sloop, 60, 60, 80, on).getName());
	}

	@Test
	public void theBoatCountsForTheRate()
	{
		int[][] slow = {null, boat(1, 2, 0, 0, 0), null};
		int[][] fast = {null, boat(1, 6, 0, 0, 0), null};
		assertEquals("the wiki says a rosewood hull gives about 15% more", 1.15, Refit.rate(Method.GWENITH, 93, 1, fast, 2), 0.01);
		assertTrue(Refit.rate(Method.GWENITH, 80, 1000, slow, 2) < 1000);
		assertEquals("couriers already go by the speed of the boat", 1000, Refit.rate(Method.COURIERS, 80, 1000, slow, 2), 0);
		assertEquals(0, Refit.rate(Method.GWENITH, 60, 0, fast, 2), 0);
		assertEquals(198_119, Refit.rate(Method.GWENITH, 75, 184_369, new int[][]{null, extractor(), null}, 2), 200);
		assertEquals("no boat to go by", 1000, Refit.rate(Method.GWENITH, 80, 1000, new int[3][], 2), 0);
	}

	private static int[] extractor()
	{
		int[] boat = boat(1, 4, 4, 4, 4);
		boat[Refit.Part.EXTRACTOR.ordinal()] = 1;
		return boat;
	}

	@Test
	public void whatIsOnDeckIsToldApart()
	{
		assertEquals(1, Fittings.hook(ObjectID.SALVAGING_HOOK_RAFT_BRONZE));
		assertEquals(4, Fittings.hook(ObjectID.SALVAGING_HOOK_MITHRIL));
		assertEquals(7, Fittings.hook(ObjectID.SALVAGING_HOOK_DRAGON));
		assertEquals(6, Fittings.hook(ObjectID.SALVAGING_HOOK_LARGE_RUNE));
		assertEquals("the other side of a sloop", 6, Fittings.hook(ObjectID.SALVAGING_HOOK_LARGE_RUNE_B));
		assertEquals(0, Fittings.hook(ObjectID.SAILING_GALE_CATCHER_ACTIVATED));
		assertEquals(2, Fittings.tier(Refit.Part.CATCHER, ObjectID.SAILING_GALE_CATCHER_ACTIVATED));
		assertEquals(0, Fittings.tier(Refit.Part.STATION, ObjectID.SAILING_GALE_CATCHER_ACTIVATED));
	}

	@Test
	public void onlyWhatCanBePickedUpIsAFind()
	{
		assertEquals("Pick up the castaway", SeaOverlay.find(NpcID.SAILING_CHANCE_ENCOUNTERS_RESCUE_DOG1_ADRIFT));
		assertNull("already on board", SeaOverlay.find(NpcID.SAILING_CHANCE_ENCOUNTERS_RESCUE_DOG1_PASSENGER));
		assertEquals("Pick up the clue casket", SeaOverlay.find(NpcID.SAILING_CHANCE_ENCOUNTER_LOST_GOODS_CASKET_EASY));
		assertNull("it has eaten already", SeaOverlay.find(NpcID.SAILING_CHANCE_ENCOUNTERS_CLAM_CLOSED));
	}

	@Test
	public void everySpotHasSomewhereToStop()
	{
		for (Chart chart : Chart.all())
		{
			double off = Math.hypot(chart.getX() - chart.getStopX(), chart.getY() - chart.getStopY());
			assertTrue(chart.getTodo(), off <= 10);
		}
		Chart rock = Chart.all().stream().filter(c -> c.getTodo().contains("near Draynor Village")).findFirst().get();
		assertFalse("on the water, not on the rock", rock.getX() == rock.getStopX() && rock.getY() == rock.getStopY());
		assertFalse(rock.isAshore());
		assertTrue(Chart.all().stream().filter(c -> c.getTodo().contains("port task board in Port Sarim")).findFirst().get().isAshore());
	}

	@Test
	public void theWayToTheBoatIsWhereItsDocked()
	{
		Dock sarim = Dock.of(0);
		assertEquals("Port Sarim", sarim.getName());
		assertNull("lost at sea", Dock.of(253));
		Boat raft = new Boat(1, 0, sarim, false, false);
		// From the Grand Exchange.
		List<Boat.Way> ways = Boat.ways(List.of(raft), DOCKS, false, 3165, 3487);
		assertEquals(1, ways.size());
		assertEquals(sarim, ways.get(0).getDock());
		assertFalse(ways.get(0).isRecovery());
		assertEquals("raft", raft.getKind());
	}

	@Test
	public void aLostOrFarawayRaftCanBeBroughtOver()
	{
		List<Boat.Way> lost = Boat.ways(List.of(new Boat(1, 0, null, false, false)), DOCKS, false, 3165, 3487);
		assertFalse(lost.isEmpty());
		assertTrue(lost.stream().allMatch(w -> w.isRecovery() && w.getDock().hasShipwright() && w.getDock().getLevel() <= 5));

		Dock lands = Dock.of(2);
		List<Boat.Way> far = Boat.ways(List.of(new Boat(1, 0, lands, false, false)), DOCKS, false, 3165, 3487);
		assertTrue("go there", far.stream().anyMatch(w -> !w.isRecovery() && w.getDock() == lands));
		assertTrue("or pay a little", far.stream().anyMatch(w -> w.isRecovery() && w.getDock().getName().equals("Port Sarim")));
		assertEquals("crates would be lost", 1, Boat.ways(List.of(new Boat(1, 0, lands, false, false)), DOCKS, true, 3165, 3487).size());
		assertEquals("a sloop costs too much to move", 1, Boat.ways(List.of(new Boat(1, 2, lands, false, false)), DOCKS, false, 3165, 3487).size());
		assertTrue(Boat.ways(List.of(), DOCKS, false, 0, 0).isEmpty());
	}

	@Test
	public void spotsSayWhatTheyTake()
	{
		Chart charles = Chart.all().stream().filter(c -> c.getTodo().contains("Chartin' Charles")).findFirst().get();
		assertEquals("spyglass", charles.getTools().get(0).getName());
		assertNull(charles.getQuest());
		Chart crate = Chart.all().stream().filter(c -> c.getKind().equals("Sealed crate") && c.isOpen(12)).findFirst().get();
		assertEquals("crowbar", crate.getTools().get(0).getName());
		assertTrue("a quest teaches it", crate.getQuest() != null);
		assertFalse("not without the quest", crate.open(false).isOpen(99));
		assertEquals(crate.getVarbit(), crate.open(false).getVarbit());
		long crates = Chart.all().stream().filter(c -> c.getBottle() != null).count();
		assertEquals("those, two parts of diving gear, what replaces it, a weather station empty and full, and what's in the crates", 8 + crates, Chart.toolItems().size());
		assertTrue(Chart.all().stream().allMatch(c -> c.getType().equals("CRATE") == (c.getBottle() != null)));
		Chart dive = Chart.all().stream().filter(Chart::isDive).findFirst().get();
		assertEquals(2, dive.getTools().size());
		assertTrue("a quest gives those", dive.getQuest() != null);
		assertTrue(Banks.ALL.stream().anyMatch(b -> b.getPlace().equals("The Pandemonium bank")));
	}

	@Test
	public void gearComesOutOfTheBank()
	{
		List<Supply> gear = List.of(new Supply(1, "spyglass", 1));
		assertEquals(Packing.Step.CHECK, Packing.gear(gear, Map.of(), Map.of(), false).getStep());
		assertEquals(Packing.Step.TAKE, Packing.gear(gear, Map.of(), Map.of(1, 1), true).getStep());
		assertEquals("not in there, so nothing to do at the bank", Packing.Step.READY, Packing.gear(gear, Map.of(), Map.of(), true).getStep());
		assertEquals(Packing.Step.READY, Packing.gear(gear, Map.of(1, 1), Map.of(1, 1), true).getStep());
		assertEquals(Packing.Step.READY, Packing.gear(List.of(), Map.of(), Map.of(), true).getStep());
	}

	@Test
	public void islandsAreOnlyForThoseWhoCanDockThere()
	{
		Chart nest = Chart.all().stream().filter(c -> c.getTodo().contains("Find a nest on Vatrachos Island")).findFirst().get();
		assertFalse("docking there takes 46", nest.isOpen(45));
		assertTrue(nest.isOpen(46));
		Chart cave = Chart.all().stream().filter(c -> c.getTodo().contains("from the cave entrance on the island")).findFirst().get();
		assertTrue(cave.isOpen(1));
		assertEquals("a walk from the dock", Dock.of(1).getLand(), cave.getLand());
		assertFalse(cave.isAshore());
		Dock dock = Dock.closest(cave.getStopX(), cave.getStopY(), cave.getLand(), 1);
		assertEquals("The Pandemonium", dock.getName());
		assertTrue(dock.getGangplank() > 0);
		assertNull(Dock.closest(0, 0, Dock.of(41).getLand(), 45));
	}

	@Test
	public void theBoatStepsComeInOrder()
	{
		assertEquals(Deck.Step.HELM, Deck.next(false, false, false, false));
		assertEquals(Deck.Step.SAILS, Deck.next(true, false, false, false));
		assertEquals(Deck.Step.STEER, Deck.next(true, true, false, true));
		assertEquals(Deck.Step.CHART, Deck.next(true, true, true, false));
		assertEquals("no need to go back to the helm first", Deck.Step.DOCK, Deck.next(false, false, true, true));
	}

	@Test
	public void howCloseIsLearnedFromClicks()
	{
		Reach reach = Reach.of("GENERIC", null);
		assertEquals(5, reach.getTiles());
		reach.failed(9);
		assertEquals("that was further than we thought anyway", 5, reach.getTiles());
		reach.failed(5);
		assertEquals(4, reach.getTiles());
		reach.worked(7);
		assertEquals("so that click failed for some other reason", 7, reach.getTiles());
		assertEquals(7, Reach.of("GENERIC", reach.save()).getTiles());
		assertEquals("right on top of it", 1, Reach.of("SPYGLASS", "broken").getTiles());
	}

	@Test
	public void howCloseToDock()
	{
		int[] area = Dock.of(1).getArea();
		Zone zone = new Zone(area[0], area[1], area[2], area[3]);
		assertTrue("well off the pier, where the game lets go of the boat", zone.contains(new WorldPoint(3079, 2985, 0)));
		assertFalse(zone.contains(new WorldPoint(3090, 2985, 0)));
		assertEquals(6, zone.tilesTo(new WorldPoint(3090, 2985, 0)));
		for (Dock dock : Dock.all())
		{
			int[] a = dock.getArea();
			assertTrue(dock.getName(), a[0] < a[2] && a[1] < a[3] && a[2] - a[0] <= 45 && a[3] - a[1] <= 45);
			assertTrue(dock.getName(), new Zone(a[0], a[1], a[2], a[3]).tilesTo(new WorldPoint(dock.getX(), dock.getY(), 0)) <= 3);
		}

		// Having docked from further out makes it bigger, never smaller.
		assertEquals("[0, 0, 12, 10]", Arrays.toString(Deck.widen(new int[]{0, 0, 10, 10}, "12,5,12,5")));
		assertEquals("[0, 0, 10, 10]", Arrays.toString(Deck.widen(new int[]{0, 0, 10, 10}, "a,b,c,d")));

		Zone square = Zone.around(new WorldPoint(100, 100, 0), 5);
		assertTrue(square.contains(new WorldPoint(105, 95, 0)));
		assertFalse(square.contains(new WorldPoint(106, 100, 0)));
	}

	@Test
	public void theAlertFadesOnce()
	{
		assertTrue(SpotAlert.strength(0) > SpotAlert.strength(400));
		assertTrue(SpotAlert.strength(400) > 0);
		assertEquals(0, SpotAlert.strength(1000));
		assertEquals(0, SpotAlert.strength(60_000));
	}

	@Test
	public void cratesAreAboardUntilTheyreHandedIn()
	{
		Courier task = new Courier(1, 1, "Battleaxes", 1, SARIM, SARIM, PANDEMONIUM, 2, 200, 100);
		assertFalse(new Delivery(task, 0, 0).isAboard());
		assertTrue("one fetched, one to go", new Delivery(task, 1, 0).isAboard());
		assertEquals(SARIM, new Delivery(task, 1, 0).getNextPort());
		assertTrue(new Delivery(task, 2, 1).isAboard());
		assertFalse(new Delivery(task, 2, 2).isAboard());
	}

	@Test
	public void theBoostLastsAsLongAsTheMastIsGood()
	{
		assertEquals("a raft's wooden mast", 20, SpeedBoost.ticks(0));
		assertEquals("a raft's mahogany one", 26, SpeedBoost.ticks(3));
		assertEquals("a skiff's wooden one", 20, SpeedBoost.ticks(7));
		assertEquals("a skiff's mahogany one", 27, SpeedBoost.ticks(10));
		assertEquals("a sloop's rosewood one", 36, SpeedBoost.ticks(20));
		assertEquals("no idea", 20, SpeedBoost.ticks(-1));
	}

	@Test
	public void rapidsAreRedUntilTheHelmIsGoodEnough()
	{
		int raft = ObjectID.SAILING_BOAT_STEERING_KANDARIN_1X3_WOOD_IN_USE;
		assertEquals(0, Deck.helmTier(raft));
		assertEquals("iron", 1, Deck.helmTier(ObjectID.SAILING_BOAT_STEERING_KANDARIN_1X3_OAK_IDLE));
		assertEquals("a skiff's mithril one", 3, Deck.helmTier(ObjectID.SAILING_BOAT_STEERING_KANDARIN_2X5_MAHOGANY));
		assertEquals("a sloop's dragon one", 6, Deck.helmTier(ObjectID.SAILING_BOAT_STEERING_KANDARIN_3X8_ROSEWOOD_IDLE));
		assertFalse("gentle ones too", SeaOverlay.isSafe(ObjectID.SAILING_RAPIDS, 0));
		assertTrue(SeaOverlay.isSafe(ObjectID.SAILING_RAPIDS, 1));
		assertFalse(SeaOverlay.isSafe(ObjectID.SAILING_RAPIDS_STRONG, 2));
		assertTrue(SeaOverlay.isSafe(ObjectID.SAILING_RAPIDS_STRONG, 3));
		assertFalse("better safe than sorry", SeaOverlay.isSafe(ObjectID.SAILING_RAPIDS, -1));
	}

	@Test
	public void ducksAndWeatherStationsLeadSomewhere()
	{
		List<Chart> starts = Chart.all().stream().filter(c -> c.isDuck() || c.isWeather()).collect(Collectors.toList());
		assertEquals("54 ducks and 31 trolls", 85, starts.size());
		for (Chart start : starts)
		{
			Chart next = start.next();
			assertEquals("charts the same spot", start.getVarbit(), next.getVarbit());
			assertEquals(start.getSea(), next.getSea());
			assertEquals(start.isWeather(), next.isReading());
			assertEquals("a duck has to be clicked", start.isDuck(), next.isAlive());
			assertEquals(start.isWeather(), next.isUsingTool());
			double away = Math.hypot(next.getX() - start.getX(), next.getY() - start.getY());
			assertTrue(start.getTodo() + " leads " + away + " tiles away", away > 3 && away < 400);
			assertNull("out at sea", Dock.all().stream().filter(d -> d.getLand() == next.getLand()).findFirst().orElse(null));
		}
		assertTrue("the riddles come with their answers", Chart.all().stream().filter(Chart::isDive).allMatch(c -> c.getTodo().contains("answer is")));
	}

	@Test
	public void crateLabelsAreShortAndDifferent()
	{
		assertEquals("Sarim", SARIM.getShortName());
		assertEquals("Pande", PANDEMONIUM.getShortName());
		assertEquals("Unkah", Port.RUINS_OF_UNKAH.getShortName());
		assertEquals("Lands", Port.LANDS_END.getShortName());
		assertEquals(Port.values().length, Arrays.stream(Port.values()).map(Port::getShortName).distinct().count());
		assertEquals("Sarim", CrateLabels.label(EnumSet.of(SARIM)));
		assertEquals("2 ports", CrateLabels.label(EnumSet.of(SARIM, MUSA)));
	}

	@Test
	public void knowsWhatIsOnTheWater()
	{
		assertTrue(SeaOverlay.isCrate(ObjectID.SAILING_BT_TEMPOR_TANTRUM_COLLECTABLE_36));
		assertFalse(SeaOverlay.isCrate(ObjectID.SAILING_BT_TEMPOR_TANTRUM_NORTH_LOC_PARENT));
		assertEquals(15, SeaOverlay.wreckLevel(ObjectID.SAILING_SMALL_SHIPWRECK));
		assertEquals(73, SeaOverlay.wreckLevel(ObjectID.SAILING_MERCENARY_SHIPWRECK));
		assertEquals(87, SeaOverlay.wreckLevel(ObjectID.SAILING_MERCHANT_SHIPWRECK_STUMP));
		assertTrue(SeaOverlay.wreckLevel(ObjectID.SAILING_SMALL_SHIPWRECK - 1) > 99);
		assertTrue(SeaOverlay.isEmpty(ObjectID.SAILING_PIRATE_SHIPWRECK_STUMP));
		assertFalse(SeaOverlay.isEmpty(ObjectID.SAILING_PIRATE_SHIPWRECK));
		assertTrue(SeaOverlay.isLast("2 / 3 Jubblies lured"));
		assertFalse(SeaOverlay.isLast("1 / 3"));
		assertFalse(SeaOverlay.isLast(""));
		assertFalse(SeaOverlay.isLast(null));
	}

	@Test
	public void aPackedItemIsLeftAlone()
	{
		// The last one is what a left click does.
		MenuEntry[] menu = {entry("Cancel"), entry("Examine"), entry("Withdraw-All"), entry("Withdraw-1")};
		assertEquals("Examine Withdraw-All Withdraw-1 Cancel", options(TeleportClick.cancelFirst(menu)));
	}

	private static MenuEntry entry(String option)
	{
		return (MenuEntry) Proxy.newProxyInstance(MenuEntry.class.getClassLoader(), new Class<?>[]{MenuEntry.class}, (p, m, a) -> option);
	}

	private static String options(MenuEntry[] entries)
	{
		return Arrays.stream(entries).map(MenuEntry::getOption).collect(Collectors.joining(" "));
	}

	@Test
	public void menuOrderOnlyMovesWhatItShould()
	{
		MenuEntry[] menu = {entry("Cancel"), entry("Walk"), entry("Open"), entry("Trim"), entry("Set")};
		assertEquals("the left click is the last one", "Cancel Walk Trim Set Open", options(DeckClicks.first(menu, e -> e.getOption().equals("Open"))));
		assertEquals("Cancel stays at the bottom", "Cancel Trim Set Walk Open", options(DeckClicks.last(menu, e -> !Set.of("Walk", "Open").contains(e.getOption()))));
		assertEquals("Cancel Walk Open Trim Set", options(DeckClicks.last(menu, e -> false)));
		assertEquals(0, DeckClicks.last(new MenuEntry[0], e -> true).length);
	}

	@Test
	public void everyTrialHasARouteForEveryRank()
	{
		int[][] crates = {{14, 25, 36}, {20, 38, 56}, {30, 59, 96}};
		Method[] trials = {Method.TEMPOR, Method.JUBBLY, Method.GWENITH};
		for (int t = 0; t < trials.length; t++)
		{
			for (int rank = 1; rank <= 3; rank++)
			{
				List<RaceSpot> route = RaceSpot.route(trials[t], rank);
				assertEquals(trials[t] + " " + rank, crates[t][rank - 1], route.stream().filter(s -> s.getKind() == RaceSpot.CRATE).count());
				for (int i = 0; i < route.size() - 1; i++)
				{
					assertTrue("a way out of every portal", route.get(i).getKind() != RaceSpot.PORTAL || route.get(i + 1).getKind() == RaceSpot.EXIT);
				}
			}
		}
		assertTrue(RaceSpot.route(Method.TEMPOR, 4).isEmpty());
	}

	@Test
	public void whatWasMissedStaysNext()
	{
		List<RaceSpot> route = RaceSpot.route(Method.TEMPOR, 1);
		RaceProgress progress = new RaceProgress(route);
		assertEquals("three crates ahead", 3, progress.ahead().size());
		progress.collect(s -> s == route.get(1));
		assertEquals("the first one was missed", route.get(0), progress.ahead().get(0).getSpot());
		progress.collect(s -> true);
		assertEquals(RaceSpot.RUM, progress.ahead().get(0).getSpot().getKind());
		progress.finish(s -> s.getKind() == RaceSpot.RUM);
		assertEquals(RaceSpot.DELIVERY, progress.ahead().get(0).getSpot().getKind());
		progress.finish(s -> s.getKind() == RaceSpot.DELIVERY);
		assertTrue("all done", progress.ahead().isEmpty());
	}

	@Test
	public void portalsStopTheLineUntilTheBoatIsThrough()
	{
		List<RaceSpot> route = RaceSpot.route(Method.GWENITH, 1);
		RaceProgress progress = new RaceProgress(route);
		int portal = route.indexOf(route.stream().filter(s -> s.getKind() == RaceSpot.PORTAL).findFirst().get());
		progress.collect(s -> route.indexOf(s) < portal);
		assertEquals("nothing past it", RaceSpot.PORTAL, progress.ahead().get(progress.ahead().size() - 1).getSpot().getKind());
		progress.finish(s -> s.getKind() == RaceSpot.PORTAL);
		assertTrue(progress.ahead().isEmpty());
		RaceSpot out = route.get(portal + 1);
		progress.pass(out.getX() + 40, out.getY());
		assertTrue("not there yet", progress.ahead().isEmpty());
		progress.pass(out.getX() + 3, out.getY());
		assertFalse(progress.ahead().isEmpty());
	}

	@Test
	public void linesGoAroundRocksAndOverRapids()
	{
		RaceProgress progress = new RaceProgress(RaceSpot.route(Method.TEMPOR, 1));
		RaceSpot first = progress.ahead().get(0).getSpot();
		int x = first.getX();
		int y = first.getY() + 30;
		List<RaceProgress.Goal> goals = progress.ahead().subList(0, 1);
		BitSet bad = new BitSet();
		for (int wall = x - 6; wall <= x + 6; wall++)
		{
			bad.set(RaceSearch.key(wall, y - 15));
		}
		List<int[]> around = new RaceSearch(bad, Set.of(), false).find(x, y, RaceSearch.heading(0), goals);
		assertTrue(around.stream().noneMatch(t -> bad.get(RaceSearch.key(t[0], t[1]))));
		assertTrue("got there", first.distanceTo(around.get(around.size() - 1)[0], around.get(around.size() - 1)[1]) <= first.getReach());
		for (int i = 1; i < around.size(); i++)
		{
			assertTrue("one tile at a time", Math.max(Math.abs(around.get(i)[0] - around.get(i - 1)[0]), Math.abs(around.get(i)[1] - around.get(i - 1)[1])) == 1);
		}
		int rapid = RaceSearch.key(x + 1, y - 12);
		assertTrue(new RaceSearch(new BitSet(), Set.of(rapid), false).find(x, y, -1, goals).stream().anyMatch(t -> RaceSearch.key(t[0], t[1]) == rapid));
	}

	@Test
	public void readsTheTrial()
	{
		assertEquals("south", 18, RaceSearch.heading(0));
		assertEquals("west", 12, RaceSearch.heading(512));
		assertEquals("north", 6, RaceSearch.heading(1024));
		assertEquals("east", 0, RaceSearch.heading(1536));
		assertEquals(108, RaceLine.seconds("1:48.60"));
		assertEquals(5, RaceLine.seconds("<col=ffffff>0:05</col>"));
		assertEquals(0, RaceLine.seconds(null));
		assertEquals(RaceSpot.RUM, RaceLine.told("You collect the rum shipment."));
		assertEquals(0, RaceLine.told("You catch some shrimps."));
		List<int[]> line = List.of(new int[]{10, 10}, new int[]{11, 10}, new int[]{12, 10}, new int[]{13, 10});
		assertEquals(2, RaceLine.closest(line, new WorldPoint(12, 11, 0), 0));
		assertEquals("never back", 3, RaceLine.closest(line, new WorldPoint(10, 10, 0), 3));
		assertEquals(0, RaceLine.closest(List.of(), new WorldPoint(10, 10, 0), 3));
	}

	@Test
	public void picksKitsForTheDamage()
	{
		int wood = ItemID.BOAT_REPAIR_KIT;
		int teak = ItemID.BOAT_REPAIR_KIT_TEAK;
		assertNull(RepairKit.best(Map.of(), 12));
		assertEquals("no waste", RepairKit.WOODEN, RepairKit.best(Map.of(wood, 1, teak, 1), 12));
		assertEquals(RepairKit.TEAK, RepairKit.best(Map.of(wood, 1, teak, 1), 25));
		assertEquals("better than sinking", RepairKit.TEAK, RepairKit.best(Map.of(teak, 1), 12));
		assertEquals(3, RepairKit.fetch(Map.of(), Map.of(wood, 9), 12).getQuantity());
		assertEquals("with the one on hand", 3, RepairKit.fetch(Map.of(wood, 1), Map.of(wood, 9), 12).getQuantity());
		assertEquals("no more than there are", 2, RepairKit.fetch(Map.of(), Map.of(wood, 2), 12).getQuantity());
		assertNull("enough already", RepairKit.fetch(Map.of(wood, 3), Map.of(wood, 9), 12));
		assertNull(RepairKit.fetch(Map.of(), Map.of(), 12));
	}

	@Test
	public void staysHurtUntilMended()
	{
		BoatHealth health = new BoatHealth();
		health.update(11, 20, RepairKit.WOODEN);
		assertFalse("not worth a warning yet", health.isHurt());
		health.update(8, 20, RepairKit.WOODEN);
		assertTrue(health.isHurt());
		health.update(13, 20, RepairKit.WOODEN);
		assertTrue("another kit still fits", health.isHurt());
		health.update(18, 20, RepairKit.WOODEN);
		assertFalse(health.isHurt());
		health.update(10, 20, null);
		assertTrue(health.isHurt());
		health.update(0, 0, null);
		assertFalse("not known", health.isHurt());
	}

	@Test
	public void boatsSailToTheWaterByADock()
	{
		for (Dock dock : Dock.all())
		{
			int[] area = dock.getArea();
			assertTrue(dock.getName(), Math.abs(dock.getWaterX() - dock.getX()) <= 12 && Math.abs(dock.getWaterY() - dock.getY()) <= 12);
			assertTrue(dock.getName(), dock.getWaterX() >= area[0] - 4 && dock.getWaterY() >= area[1] - 4 && dock.getWaterX() <= area[2] + 4 && dock.getWaterY() <= area[3] + 4);
			assertTrue("the tile on land would do for walking from another dock", dock.getWaterX() != dock.getX() || dock.getWaterY() != dock.getY());
		}
		for (Port port : Port.values())
		{
			assertTrue(port.getLabel(), Dock.at(port.getX(), port.getY()) != null);
		}
		assertEquals(Quest.SONG_OF_THE_ELVES, Dock.at(Port.PRIFDDINAS.getX(), Port.PRIFDDINAS.getY()).getQuest());
		assertTrue("takes starting a quest", Dock.at(Port.SUMMER_SHORE.getX(), Port.SUMMER_SHORE.getY()).getVisited() > 0);
	}

	@Test
	public void oneGreatTaskDoesntMakeAGreatBoard()
	{
		List<Courier> tasks = new ArrayList<>();
		for (int i = 0; i < 18; i++)
		{
			tasks.add(new Courier(i, i, "Dull", 1, SARIM, SARIM, PANDEMONIUM, 1, 50, -1));
			tasks.add(new Courier(100 + i, 100 + i, "Good", 1, PANDEMONIUM, PANDEMONIUM, SARIM, 1, 300, -1));
		}
		tasks.add(new Courier(99, 99, "Great", 1, SARIM, SARIM, PANDEMONIUM, 1, 1000, -1));
		CourierPlanner planner = new CourierPlanner(1.5, tasks);
		assertEquals(PANDEMONIUM, planner.bestBoard(5, SARIM.getX(), SARIM.getY()));
		assertEquals("the same every time", planner.bestRate(5), new CourierPlanner(1.5, tasks).bestRate(5), 0);
	}

	@Test
	public void chartsInPassingOnlyIfItPays()
	{
		CourierPlanner planner = new CourierPlanner(1.5, List.of());
		assertTrue(planner.isWorthIt(40, 7_000));
		assertFalse("couriers pay more than that by then", planner.isWorthIt(40, 30_000));
		assertTrue("right on the way", planner.isWorthIt(0, 30_000));
		assertFalse(planner.isWorthIt(200, 7_000));
	}

	@Test
	public void theBoatOnlyGoesWhereItCan()
	{
		int[] skiff = boat(Boat.SKIFF, 2, 1, 3, 2);
		assertTrue(Waters.isSafe('-', null));
		assertTrue("an oak mast is enough for storms", Waters.isSafe('T', skiff));
		assertFalse(Waters.isSafe('C', skiff));
		assertFalse("nobody has looked for a brazier yet", Waters.isSafe('N', skiff));
		assertEquals("mercenary wrecks are in tangled kelp", 4, Place.bestWreck(75, skiff));
		skiff[Refit.Part.HELM.ordinal()] = 4;
		assertEquals(5, Place.bestWreck(75, skiff));
		for (int kind = 0; kind < 8; kind++)
		{
			assertFalse(Method.wreckName(kind), Place.wrecks(kind, all()).isEmpty());
		}
		assertFalse(Place.grounds(NpcID.SAILING_BULL_SHARK, skiff).isEmpty());
		assertTrue(Place.grounds(NpcID.SAILING_ORCA, skiff).size() < Place.grounds(NpcID.SAILING_ORCA, all()).size());
		assertTrue(Place.stations().size() > 20);
	}

	private static int[] all()
	{
		int[] boat = boat(Boat.SLOOP, 6, 6, 6, 6);
		Arrays.fill(boat, Refit.Part.FOCUS.ordinal(), boat.length, 4);
		return boat;
	}

	@Test
	public void tightSpotsTakeASmallerBoat()
	{
		List<Chart> tight = Chart.all().stream().filter(c -> c.getLand() < 0 && !c.isFor(all())).collect(Collectors.toList());
		assertEquals(12, tight.size());
		int[] skiff = all();
		skiff[0] = Boat.SKIFF;
		assertEquals(5, tight.stream().filter(c -> !c.isFor(skiff)).count());
		assertTrue("crystal waters open with the right keel", Chart.all().stream().anyMatch(c -> !c.isOpen(99) && c.isFor(all()) && c.open(true).isOpen(99)));
	}

	@Test
	public void shoalsGoByTheNetAndFishing()
	{
		int[] sloop = all();
		sloop[Refit.Part.NET.ordinal()] = 1;
		assertEquals("Haddock", Shoal.best(99, sloop).get(0).getFish());
		assertEquals("Giant krill", Shoal.best(70, sloop).get(0).getFish());
		assertEquals(4, Shoal.best(70, sloop).size());
		sloop[Refit.Part.NET.ordinal()] = 4;
		assertEquals("Marlin", Shoal.best(99, sloop).get(0).getFish());
		sloop[Refit.Part.BRAZIER.ordinal()] = 0;
		assertEquals("no icy water without a brazier", "Bluefin", Shoal.best(99, sloop).get(0).getFish());
		assertEquals(50, Shoal.ticks("Marlin"));
		assertTrue(Shoal.best(50, sloop).isEmpty());
		assertEquals(43_000, Method.TRAWLING.rate(90, 0), 0);
	}

	@Test
	public void hiddenPlansAndCrewAreAllThere()
	{
		Set<Integer> hidden = new HashSet<>();
		for (Method method : Method.values())
		{
			for (int level = 1; level < 99; level++)
			{
				Refit refit = Refit.next(new int[][]{null, boat(1, 0, 0, 0, 0), all()}, level, 99, 99, Set.of(method), 100, r -> 5);
				if (refit != null && refit.getFound() > 0)
				{
					hidden.add(refit.getFound());
				}
			}
		}
		hidden.forEach(found -> assertTrue(Plans.of(found) != null));
		for (int found = VarbitID.LOST_SCHEMATIC_SALVAGING_STATION; found <= VarbitID.LOST_SCHEMATIC_DRAGON_KEEL; found++)
		{
			Plans plans = Plans.of(found);
			assertEquals(found + 10, plans.getOpened());
			assertEquals(plans.getItem() + 10, plans.getKey());
		}
		assertEquals(10, Crewmate.all().size());
		assertEquals("Jobless Jim", Crewmate.all().get(0).getName());
	}

	@Test
	public void netsAndCannonsAreForWhoWantsThem()
	{
		int[][] boats = {null, all(), all()};
		boats[1][0] = 1;
		boats[2][Refit.Part.NET.ordinal()] = 0;
		boats[2][Refit.Part.CANNON.ordinal()] = 0;
		assertNull(Refit.next(boats, 60, 60, 70, Set.of(Method.COURIERS), 50, r -> 0));
		assertEquals("Rope trawling net", Refit.next(boats, 60, 60, 70, Set.of(Method.TRAWLING), 50, r -> 0).getName());
		assertEquals("Mithril cannon", Refit.next(boats, 60, 60, 68, Set.of(Method.BOUNTIES), 50, r -> 0).getName());
	}

	@Test
	public void holdsAreToldApart()
	{
		assertEquals(1, Cargo.tier(ObjectID.SAILING_BOAT_CARGO_HOLD_REGULAR_RAFT));
		assertEquals(7, Cargo.tier(ObjectID.SAILING_BOAT_CARGO_HOLD_ROSEWOOD_LARGE));
		assertEquals(3, Cargo.tier(ObjectID.SAILING_BOAT_CARGO_HOLD_TEAK_2X5_CARGO));
		assertEquals(20, Cargo.kind(ObjectID.SAILING_BOAT_CARGO_HOLD_ROSEWOOD_LARGE_CARGO));
		assertEquals(0, Cargo.tier(ObjectID.SAILING_KEG_EMPTY));
		assertEquals(3, Fittings.tier(Refit.Part.NET, ObjectID.SAILING_HEMP_TRAWLING_NET_3X8_PORT));
		assertEquals(7, Fittings.tier(Refit.Part.CANNON, ObjectID.SAILING_DRAGON_CANNON));
		assertTrue(ShoalOverlay.isShoal(ObjectID.SAILING_SHOAL_CLICKBOX_MARLIN));
	}

	@Test
	public void theTrialLineKeepsTheSidesOfTheBoatClear()
	{
		List<RaceProgress.Goal> goals = new RaceProgress(List.of(RaceSpot.route(Method.TEMPOR, 1).get(0))).ahead();
		RaceSpot end = goals.get(0).getSpot();
		int x = end.getX() - 30;
		int y = end.getY();
		BitSet wall = new BitSet();
		for (int i = 0; i < 3; i++)
		{
			wall.set(RaceSearch.key(x + 12 + i, y - 12), RaceSearch.key(x + 12 + i, y + 3));
		}
		int wide = new RaceSearch(wall, Set.of(), false).find(x, y, -1, goals).stream().filter(t -> t[0] >= x + 12 && t[0] < x + 15).mapToInt(t -> t[1]).min().orElse(0);
		int fast = new RaceSearch(wall, Set.of(), true).find(x, y, -1, goals).stream().filter(t -> t[0] >= x + 12 && t[0] < x + 15).mapToInt(t -> t[1]).min().orElse(0);
		assertTrue(fast + " " + wide, fast >= y + 3 && wide > fast);
	}

	@Test
	public void aPartGoesOnTheRightBoat()
	{
		int[][] boats = {boat(0, 0, 0, 0, 0), boat(1, 0, 0, 0, 0), null};
		Refit helm = Refit.next(boats, 24, 99, 40, Set.of(Method.TEMPOR), 100, r -> 0);
		assertEquals("Iron helm", helm.getName());
		assertEquals("trials are for a skiff", Boat.SKIFF, helm.getBoat(boats, Set.of(Method.TEMPOR)));
		assertTrue("picked on the board", helm.isOnBoard());
		assertEquals(List.of("helm"), helm.getWords());
		int[][] raft = {boat(0, 0, 0, 0, 0), null, null};
		raft[0][Refit.Part.HOOK.ordinal()] = 0;
		Refit hook = Refit.next(raft, 14, 99, 20, Set.of(Method.SALVAGING), 100, r -> r.isBoat() ? 0 : 5);
		assertEquals(Boat.RAFT, hook.getBoat(raft, Set.of(Method.SALVAGING)));
		assertFalse("built on the boat itself", hook.isOnBoard());
	}
}
