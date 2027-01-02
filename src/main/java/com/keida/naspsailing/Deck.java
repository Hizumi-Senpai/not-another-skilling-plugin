package com.keida.naspsailing;

import com.keida.naspsailing.SailingView.Stop;
import com.keida.naspsailing.core.Supply;
import com.keida.naspsailing.sailing.Chart;
import com.keida.naspsailing.sailing.Dock;
import com.keida.naspsailing.sailing.Reach;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;

/**
 * What to do on the boat right now: take the helm, set or trim the sails, keep going, or stop because it's close enough.
 * Everything here is worked out once a tick on the client thread.
 */
@Singleton
class Deck
{
	enum Step
	{
		HOLD("Open the cargo hold"),
		HELM("Click the helm to steer"),
		SAILS("Set your sails"),
		STEER("Follow the line"),
		STAND("Stand on the glowing spot"),
		CHART("Close enough! Click it to chart"),
		DRINK("Drink the bottle in your inventory"),
		DOCK("Close enough! Click the gangplank");

		final String label;

		Step(String label)
		{
			this.label = label;
		}
	}

	private static final String REACH = "sailingReach.";
	private static final String DOCKED = "sailingDocked.";
	/** What the game sets while the player is steering. */
	private static final int STEERING = 2;
	private static final int HELMS_PER_SIZE = 22;
	/** How far around a dock or charting spot its things can be. */
	private static final int DOCK_THINGS = 25;
	private static final int GANGPLANK = 8;
	private static final int CHART_THINGS = 4;
	private static final int FURTHEST_DOCKING = 25;
	/** Close enough to see what to click when walking. */
	private static final int ON_FOOT = 8;
	/** Ticks for a click to turn into something charted. Looking through the spyglass takes a while. */
	private static final int PATIENCE = 12;

	/** The game swaps between these at the dock the player's boat is at. */
	private static final Set<Integer> GANGPLANKS = Set.of(ObjectID.SAILING_GANGPLANK_PROXY, ObjectID.SAILING_GANGPLANK_PROXY_WIDE,
		ObjectID.SAILING_GANGPLANK_PROXY_WIDE_VIKING, ObjectID.SAILING_GANGPLANK_DISEMBARK, ObjectID.SAILING_GANGPLANK_EMBARK,
		ObjectID.SAILING_MOORING_DISEMBARK, ObjectID.SAILING_MOORING_EMBARK);

	private final Client client;
	private final SailingGuide guide;
	private final ConfigManager configManager;
	private final Map<String, Reach> reaches = new HashMap<>();

	private volatile Step step;
	private volatile boolean trimming;
	private volatile int tilesLeft;
	private volatile Zone zone;
	/** The thing to click at the stop, the helm and the sails, or null if they aren't in sight. */
	private volatile GameObject target;
	/** Whoever there is to click at the stop: a mermaid, a weather troll or a duck. */
	private volatile NPC person;
	private volatile GameObject helm;
	private volatile GameObject sails;
	private volatile GameObject hold;
	private volatile String holdTodo;
	private volatile boolean steering;

	/** Where the boat can dock from by dock, as far as we know. */
	private final Map<Integer, int[]> docks = new HashMap<>();
	/** The dock the boat was heading for and where it was, until the player gets off. */
	private Dock lastDock;
	private WorldPoint lastBoat;
	private int ticks;
	private Stop watched;
	private int distance;
	/** Clicks on the spot that nothing has come of yet: the tick, and how far off the boat was. */
	private final List<int[]> clicks = new ArrayList<>();

	@Inject
	Deck(Client client, SailingGuide guide, ConfigManager configManager)
	{
		this.client = client;
		this.guide = guide;
		this.configManager = configManager;
	}

	/** Forgets what was learned about reach, for another account to read its own. */
	void reset()
	{
		reaches.clear();
		docks.clear();
		lastDock = null;
		watched = null;
		clicks.clear();
	}

	/** What to do now, or null when not aboard or with nowhere to go. */
	Step getStep()
	{
		return step;
	}

	/** Whether the player is at the helm. */
	boolean isSteering()
	{
		return steering;
	}

	/** Whether there's wind to catch. */
	boolean isTrimming()
	{
		return trimming;
	}

	/** Whether the boat is where it has to be. */
	boolean isClose()
	{
		return step == Step.CHART || step == Step.DRINK || step == Step.DOCK;
	}

	Zone getZone()
	{
		return zone;
	}

	GameObject getTarget()
	{
		return target;
	}

	NPC getPerson()
	{
		return person;
	}

	GameObject getHelm()
	{
		return helm;
	}

	/** The cargo hold, or null if there isn't one. */
	GameObject getHold()
	{
		return hold;
	}

	GameObject getSails()
	{
		return sails;
	}

	private GameObject onBoat(Predicate<Integer> kind)
	{
		WorldView boat = client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldView();
		return boat == null || boat.isTopLevel() ? null : first(Scenery.all(boat, o -> kind.test(o.getId())), kind);
	}

	/** How good the helm is, from 0 for the first one, or -1. */
	int getHelmTier()
	{
		GameObject now = onBoat(Deck::isHelm);
		return now == null ? -1 : helmTier(now.getId());
	}

	/** Each size of boat has the same helms, and each helm is there three times: as built, in use and idle. */
	static int helmTier(int id)
	{
		return (id - ObjectID.SAILING_BOAT_STEERING_KANDARIN_1X3_WOOD) % HELMS_PER_SIZE / 3;
	}

	/** Which mast the boat has, counted from a raft's wooden one, or -1. */
	int getMast()
	{
		GameObject mast = onBoat(Deck::isMast);
		return mast == null ? -1 : mast.getId() - ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_WOOD;
	}

	/** The step in words. */
	String getTodo()
	{
		Step now = step;
		if (now == Step.HOLD)
		{
			return holdTodo;
		}
		if (now == Step.CHART || now == Step.DRINK)
		{
			return getClose();
		}
		return now == null ? null : now == Step.STEER ? now.label + ", " + Format.count(tilesLeft, "tile") + " to go" : now.label;
	}

	/** What to click now that it's close enough. */
	String getClose()
	{
		Step now = step;
		if (now == Step.DRINK)
		{
			return steering ? "Let go of the helm, then drink the bottle" : now.label;
		}
		Supply tool = getTool();
		Stop stop = watched;
		return tool != null ? "Click your " + tool.getName() : now == Step.CHART && stop != null && stop.chart != null ? stop.chart.getClick() : now == null ? "" : now.label;
	}

	/** The tool to click in the inventory right now, or null if it isn't time for one. */
	Supply getTool()
	{
		Stop stop = watched;
		if (step == Step.DRINK && stop != null && stop.chart != null)
		{
			return stop.chart.getBottle();
		}
		return step == Step.CHART && stop != null && stop.chart != null && stop.chart.isUsingTool() ? stop.chart.getTools().get(0) : null;
	}

	/** The spot the boat or the player is at, ready to be charted, or null. */
	Chart getReady()
	{
		Stop stop = watched;
		return (step == Step.CHART || step == Step.DRINK) && stop != null ? stop.chart : null;
	}

	static Step next(boolean steering, boolean sailsSet, boolean close, boolean docking)
	{
		return close ? docking ? Step.DOCK : Step.CHART : !steering ? Step.HELM : !sailsSet ? Step.SAILS : Step.STEER;
	}

	void refresh()
	{
		ticks++;
		learn();
		SailingView view = guide.getView();
		Stop stop = view == null || !guide.isGuiding() ? null : view.stop;
		boolean aboard = guide.isAboard();
		steering = aboard && client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_HELM_STATUS) == STEERING;
		WorldPoint here = guide.where();
		if (stop != watched)
		{
			boolean same = stop != null && watched != null && stop.chart != null && stop.chart == watched.chart;
			watched = stop;
			if (!same)
			{
				clicks.clear();
			}
		}
		if (here != null)
		{
			learnDock(aboard, here);
		}
		target = stop == null || here == null ? null : find(stop, aboard);
		person = stop == null || stop.chart == null || !stop.chart.isAlive() ? null
			: Scenery.findNpc(client, n -> n.getId() >= NpcID.SAILING_CHARTING_CURRENT_DUCK_MOVING && n.getId() <= NpcID.SAILING_CHARTING_MERMAID_GUIDE_5,
				new WorldPoint(stop.spotX, stop.spotY, 0));
		WorldView boat = client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldView();
		if (!aboard || here == null || boat == null || boat.isTopLevel() || !guide.isGuiding())
		{
			// On foot there's only the spot itself to click.
			int away = aboard || here == null || stop == null || stop.chart == null || stop.sail ? Integer.MAX_VALUE
				: here.distanceTo(new WorldPoint(stop.spotX, stop.spotY, here.getPlane()));
			distance = away;
			step = away > ON_FOOT ? null : stop.chart.isUsingTool() && away > reach(stop.chart.getType()).getTiles() ? Step.STAND : Step.CHART;
			hold = null;
			zone = null;
			helm = null;
			sails = null;
			trimming = false;
			return;
		}
		List<GameObject> parts = Scenery.all(boat, o -> isHelm(o.getId()) || isSail(o.getId()) || isMast(o.getId()) || isHold(o.getId()));
		hold = first(parts, Deck::isHold);
		helm = first(parts, Deck::isHelm);
		GameObject cloth = first(parts, Deck::isSail);
		// The game only lets the sails be clicked while there's a gust to catch.
		trimming = cloth != null && cloth.isOpShown(0);
		sails = cloth == null ? first(parts, Deck::isMast) : cloth;
		if (stop == null)
		{
			step = null;
			zone = null;
			return;
		}
		Dock dock = stop.dock;
		if (dock == null && stop.chart == null)
		{
			zone = null;
			distance = Math.max(Math.abs(here.getX() - stop.x), Math.abs(here.getY() - stop.y));
		}
		else if (dock == null)
		{
			WorldPoint spot = new WorldPoint(stop.spotX, stop.spotY, 0);
			int size = target == null ? 0 : target.sizeX() / 2;
			distance = Math.max(0, here.distanceTo(spot) - size);
			zone = Zone.around(spot, reach(stop.chart.getType()).getTiles() + size);
		}
		else
		{
			distance = here.distanceTo(new WorldPoint(dock.getX(), dock.getY(), 0));
			zone = around(dock);
			lastDock = dock;
			lastBoat = here;
		}
		boolean close = zone != null && zone.contains(here);
		tilesLeft = Math.max(1, zone == null ? distance : zone.tilesTo(here));
		holdTodo = hold == null ? null : guide.getHoldTodo(close && dock != null);
		if (holdTodo != null)
		{
			step = Step.HOLD;
			return;
		}
		if (stop.chart != null && guide.hasBottle(stop.chart))
		{
			// The crate is done with. What's in it has to be drunk on board, but not at the helm.
			step = Step.DRINK;
			target = null;
			zone = null;
			return;
		}
		step = next(steering,
			client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_MOVE_MODE) != 0, close, dock != null);
	}

	/** Where the boat can dock from, with any place further out that it has docked from before. */
	private Zone around(Dock dock)
	{
		int[] area = docks.computeIfAbsent(dock.getId(), id -> widen(dock.getArea(), configManager.getRSProfileConfiguration(SailingConfig.GROUP, DOCKED + id)));
		return new Zone(area[0], area[1], area[2], area[3]);
	}

	/** @param saved an area as saved, or null */
	static int[] widen(int[] area, String saved)
	{
		String[] parts = saved == null ? new String[0] : saved.split(",");
		try
		{
			for (int i = 0; parts.length == area.length && i < area.length; i++)
			{
				int edge = Integer.parseInt(parts[i]);
				area[i] = i < 2 ? Math.min(area[i], edge) : Math.max(area[i], edge);
			}
		}
		catch (NumberFormatException e)
		{
			// Damaged, so it's learned again.
		}
		return area;
	}

	/** Getting off from outside the area we know of means that it's bigger than that. */
	private void learnDock(boolean aboard, WorldPoint here)
	{
		Dock dock = lastDock;
		WorldPoint from = lastBoat;
		if (aboard || dock == null || from == null)
		{
			return;
		}
		lastDock = null;
		WorldPoint land = new WorldPoint(dock.getX(), dock.getY(), 0);
		// Capsizing or teleporting off isn't docking.
		if (here.distanceTo(land) > GANGPLANK || from.distanceTo(land) > FURTHEST_DOCKING || around(dock).contains(from))
		{
			return;
		}
		String spot = from.getX() + "," + from.getY() + "," + from.getX() + "," + from.getY();
		int[] area = widen(docks.get(dock.getId()), spot);
		configManager.setRSProfileConfiguration(SailingConfig.GROUP, DOCKED + dock.getId(), area[0] + "," + area[1] + "," + area[2] + "," + area[3]);
	}

	private GameObject find(Stop stop, boolean aboard)
	{
		if (stop.dock != null && (aboard || stop.boarding))
		{
			return Scenery.find(client, new WorldPoint(stop.dock.getX(), stop.dock.getY(), 0), GANGPLANK,
				o -> o.getId() == stop.dock.getGangplank() || GANGPLANKS.contains(o.getId()));
		}
		WorldPoint spot = new WorldPoint(stop.spotX, stop.spotY, 0);
		if (stop.chart != null)
		{
			return Scenery.find(client, spot, CHART_THINGS,
				o -> o.getId() >= ObjectID.SAILING_CHARTING_HINT_MARKER_SPYGLASS && o.getId() <= ObjectID.SAILING_CHARTING_GENERIC_CRAB_HOLE);
		}
		return stop.object < 0 ? null : Scenery.find(client, spot, DOCK_THINGS, o -> o.getId() == stop.object);
	}

	/** Notes how far off the boat is when the player clicks the spot. */
	void onClick(MenuOptionClicked event)
	{
		GameObject spot = target;
		NPC someone = person;
		NPC clickedOn = event.getMenuEntry().getNpc();
		boolean clicked = watched != null && watched.chart != null && (watched.chart.isUsingTool()
			? event.getItemId() == watched.chart.getTools().get(0).getItemId() : clickedOn != null ? clickedOn == someone : spot != null && event.getId() == spot.getId());
		if (clicked && guide.isAboard() && step != null && watched.dock == null && !"Examine".equals(event.getMenuOption()) && !guide.lacks(watched.chart))
		{
			clicks.add(new int[]{ticks, distance});
		}
	}

	/** Learns from clicks on a spot how close is close enough. */
	private void learn()
	{
		if (watched == null || watched.chart == null || watched.dock != null || clicks.isEmpty())
		{
			return;
		}
		String type = watched.chart.getType();
		Reach reach = reach(type);
		String before = reach.save();
		if (guide.isDone(watched.chart))
		{
			// While clicking on the way in, it's hard to say which one worked, so go by the closest.
			reach.worked(clicks.stream().mapToInt(c -> c[1]).min().getAsInt());
			clicks.clear();
		}
		else
		{
			clicks.stream().filter(c -> ticks - c[0] > PATIENCE).forEach(c -> reach.failed(c[1]));
			clicks.removeIf(c -> ticks - c[0] > PATIENCE);
		}
		if (!reach.save().equals(before))
		{
			configManager.setRSProfileConfiguration(SailingConfig.GROUP, REACH + type, reach.save());
		}
	}

	private Reach reach(String type)
	{
		return reaches.computeIfAbsent(type, t -> Reach.of(t, configManager.getRSProfileConfiguration(SailingConfig.GROUP, REACH + t)));
	}

	private static GameObject first(List<GameObject> parts, Predicate<Integer> kind)
	{
		return parts.stream().filter(p -> kind.test(p.getId())).findFirst().orElse(null);
	}

	private static boolean isHelm(int id)
	{
		return id >= ObjectID.SAILING_BOAT_STEERING_KANDARIN_1X3_WOOD && id <= ObjectID.SAILING_BOAT_STEERING_KANDARIN_3X8_ROSEWOOD_IDLE;
	}

	private static boolean isSail(int id)
	{
		return id >= ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_LINEN && id <= ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_RED;
	}

	static boolean isHold(int id)
	{
		return (id >= ObjectID.SAILING_BOAT_CARGO_HOLD_REGULAR_RAFT && id <= ObjectID.SAILING_BOAT_CARGO_HOLD_ROSEWOOD_LARGE)
			|| (id >= ObjectID.SAILING_BOAT_CARGO_HOLD_REGULAR_RAFT_NO_CARGO && id <= ObjectID.SAILING_BOAT_CARGO_HOLD_ROSEWOOD_LARGE_CARGO);
	}

	private static boolean isMast(int id)
	{
		return id >= ObjectID.SAILING_BOAT_SAIL_KANDARIN_1X3_WOOD && id <= ObjectID.SAILING_BOAT_SAIL_KANDARIN_3X8_ROSEWOOD;
	}
}
