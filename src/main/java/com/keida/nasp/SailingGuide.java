package com.keida.nasp;

import com.keida.nasp.SailingView.Stop;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.Teleport;
import com.keida.nasp.sailing.Boat;
import com.keida.nasp.sailing.Bounty;
import com.keida.nasp.sailing.Chart;
import com.keida.nasp.sailing.Courier;
import com.keida.nasp.sailing.CourierPlanner;
import com.keida.nasp.sailing.Crewmate;
import com.keida.nasp.sailing.Delivery;
import com.keida.nasp.sailing.Dock;
import com.keida.nasp.sailing.Method;
import com.keida.nasp.sailing.Place;
import com.keida.nasp.sailing.Port;
import com.keida.nasp.sailing.RateMeter;
import com.keida.nasp.sailing.Refit;
import com.keida.nasp.sailing.RepairKit;
import com.keida.nasp.sailing.SeaQuest;
import com.keida.nasp.sailing.Shoal;
import com.keida.nasp.sailing.Voyage;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.BiFunction;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.Experience;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.WorldEntity;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.game.ItemManager;

/** Picks what to do for Sailing and leads the way there. Only activities: quests are the player's own business. */
@Singleton
class SailingGuide
{
	private static final String RATE = "sailingRate.";
	/** Set once the bank has been opened with this version, so it's known whether the charting tools are in there. */
	private static final String BANK_READ = "sailingBankRead";
	/** Kept so that everything goes on after a restart. */
	private static final String ON = "sailingOn";
	private static final String SEA = "sailingSea";
	/** Which weather troll the station came from, since it has to go back to the same one. */
	private static final String TROLL = "sailingTroll";
	private static final String ERRAND = "sailingErrand";
	private static final String DUCK_OFF = "You release your current duck";
	private static final String DUCK_STOPS = "Your current duck comes to a stop";
	/** How far from a spot a duck or a troll can be when it starts. */
	private static final int AT_START = 20;
	/** Ticks a duck stays after it stops, and the most one could take in all. */
	private static final int DUCK_STAYS = 200;
	private static final int DUCK_TRIP = 1500;
	private static final int DUCK_GONE = 5;
	/** How the boat's speed is saved: this many to a tile a tick. */
	private static final double SPEED_UNIT = 128;
	private static final double FIRST_BOAT_SPEED = 1.5;
	private static final int BOATS = 5;
	/** What the game puts for the dock of a boat that went down. */
	private static final int CAPSIZED = 254;
	/** From one boat's variables to the next one's. */
	private static final int NEXT_BOAT = VarbitID.SAILING_BOAT_2_OWNED - VarbitID.SAILING_BOAT_1_OWNED;
	/** The lists that the words in a boat's name are from. */
	private static final int[] NAMES = {DBTableID.SailingBoatNameOptions.Row.SAILING_BOAT_NAME_PREFIX_OPTIONS, DBTableID.SailingBoatNameOptions.Row.SAILING_BOAT_NAME_DESCRIPTOR_OPTIONS,
		DBTableID.SailingBoatNameOptions.Row.SAILING_BOAT_NAME_NOUN_OPTIONS};

	/** Close enough to be at a stop, to be in a port, and to have left it again. */
	private static final int AT_STOP = 15;
	/** From how far a teleport is worth bringing, and how close a bank has to be to get one out of it. */
	private static final int FAR_OFF = 150;
	private static final int BY_BANK = 20;
	private static final int IN_PORT = 40;
	private static final int LEFT_PORT = 70;
	private static final int NEAR_TRIAL = 60;
	private static final int AT_CRATE = 20;
	/** How far off something to chart in passing can be. Close enough that there's seldom land in between. */
	private static final int IN_PASSING = 80;
	/** Close enough to a wreck, a shoal or something to hunt to go by what's in sight. */
	private static final int AT_SITE = 40;
	/** How many of the closest ones to choose from. */
	private static final int SITES = 3;
	private static final int TASKS_TO_NEW = 8;
	private static final int SUMMON_LEVEL = 56;
	private static final int SKIFF_PRICE = 15_000;
	/** Where the game keeps these among what's worn. */
	private static final int WEAPON = 3;
	private static final int SHIELD = 5;
	private static final int REFRESH_TICKS = 5;
	/** The same while the player is doing something else, so there's next to nothing to keep up with. */
	private static final int IDLE_TICKS = 100;
	/** XP in one go that's too much to be training, as part of an hour's worth. */
	private static final double LUMP = 0.3;
	private static final int SMALL_LUMP = 1500;

	/** Everything Shortest Path can use besides walking and the player's own boat. The boat has to come along. */
	private static final List<String> OTHER_WAYS = List.of("useBoats", "useCanoes", "useCharterShips", "useShips", "useFairyRings", "useGnomeGliders",
		"useHotAirBalloons", "useMagicCarpets", "useMagicMushtrees", "useMinecarts", "useQuetzals", "useSpiritTrees", "teleportationItemsEnabled",
		"useTeleportationTablets", "useTeleportationLevers", "useTeleportationPortals", "useTeleportationSpells", "useTeleportationSpellsHome",
		"useTeleportationMinigames", "useWildernessObelisks", "usePoh");

	/** For each task slot: which task, crates fetched, and crates handed in. */
	private static final int[][] SLOTS = {
		{VarbitID.PORT_TASK_SLOT_0_ID, VarbitID.PORT_TASK_SLOT_0_CARGO_TAKEN, VarbitID.PORT_TASK_SLOT_0_CARGO_DELIVERED},
		{VarbitID.PORT_TASK_SLOT_1_ID, VarbitID.PORT_TASK_SLOT_1_CARGO_TAKEN, VarbitID.PORT_TASK_SLOT_1_CARGO_DELIVERED},
		{VarbitID.PORT_TASK_SLOT_2_ID, VarbitID.PORT_TASK_SLOT_2_CARGO_TAKEN, VarbitID.PORT_TASK_SLOT_2_CARGO_DELIVERED},
		{VarbitID.PORT_TASK_SLOT_3_ID, VarbitID.PORT_TASK_SLOT_3_CARGO_TAKEN, VarbitID.PORT_TASK_SLOT_3_CARGO_DELIVERED},
		{VarbitID.PORT_TASK_SLOT_4_ID, VarbitID.PORT_TASK_SLOT_4_CARGO_TAKEN, VarbitID.PORT_TASK_SLOT_4_CARGO_DELIVERED}
	};

	private static final int[] HUNTED = {VarbitID.BOUNTY_TASK_ITEM_COUNTER_1, VarbitID.BOUNTY_TASK_ITEM_COUNTER_2, VarbitID.BOUNTY_TASK_ITEM_COUNTER_3,
		VarbitID.BOUNTY_TASK_ITEM_COUNTER_4, VarbitID.BOUNTY_TASK_ITEM_COUNTER_5};

	private final Client client;
	private final ClientThread clientThread;
	private final ConfigManager configManager;
	private final ItemManager itemManager;
	private final ScheduledExecutorService executor;
	private final NaspConfig config;
	private final Fittings fittings;
	private final Cargo hold;
	private Errands errands;
	private String news;
	private final WayFinder finder;
	private final Map<Method, RateMeter> meters = new EnumMap<>(Method.class);

	/** Called on the client thread whenever there's something new to show. */
	private Runnable changed = () -> { };
	private Stock stock;

	private List<Courier> couriers = List.of();
	private List<Bounty> bounties = List.of();
	/** The bounties in hand with how many of each are still to get. */
	private volatile Map<Bounty, Integer> hunts = Map.of();
	/** What the player is getting for the boat, or who they're hiring, or nothing. */
	private String errand = "";
	/** What to do when there's nowhere to go, and the part of the boat to do it at, or null. */
	private List<String> todo = List.of();
	private volatile Refit.Part at;
	/** Whether there's salvage to sort ashore. */
	private boolean sorting;
	/** The same by number, since the tasks in hand are looked up many times a tick. */
	private Map<Integer, Courier> byId = Map.of();
	private CourierPlanner planner = new CourierPlanner(FIRST_BOAT_SPEED, List.of());
	private double speed = FIRST_BOAT_SPEED;
	/** Docks the player can't use yet, for want of a quest or because they've never been there. */
	private final Set<Dock> shut = new HashSet<>();
	private boolean loaded;
	private int ticks;
	private int request;
	private int lastXp = -1;
	private Voyage road;
	private List<Chart> chartsLeft = List.of();
	/** Where the duck that was let go stops, or null, with when it was let go and when it will be gone. */
	private Chart duck;
	private int duckAt;
	private int duckUntil;
	/** The weather troll whose station the player has, or null, and where to use it. */
	private Chart troll;
	private Chart reading;
	/** Where the crates of the tasks in hand go, by item. */
	private volatile Map<Integer, Set<Port>> cargo = Map.of();
	/** The crates on the boat that go to the port it's at, by item. */
	private volatile Set<Integer> unload = Set.of();

	/** Whether the crate in the player's hands came out of the cargo hold, or null if there isn't one or we didn't see. */
	private Boolean fromHold;
	private boolean carrying;
	private boolean bankRead;
	/** Whether the player wants to be shown the way, even while a farming run has taken over for a bit. */
	private boolean on;
	/** Tools to take out of the bank before going on. */
	private List<Supply> tools = List.of();
	/** What's in the inventory, without notes, which can't be built with. */
	private Map<Integer, Integer> bag = Map.of();
	/** Tools that have to come out of the boat's cargo hold. */
	private volatile List<Supply> holdTools = List.of();
	private boolean guiding;
	/** What the last question to Shortest Path was about, so it's only asked again when something changes. */
	private String asked = "";
	private boolean byBoat;
	/** Where the player could go next, and the same as places to ask the way to. */
	private List<Stop> wanted = List.of();
	private Map<Slot, Stop> options = Map.of();
	private Stop stop;
	private WayFinder.Way way;
	private int hopsDone;
	private String sea = "";
	/** The port whose notice board has been looked at on this visit. */
	private Port looked;
	/** What was on the board and how many tasks were held when the picks were worked out. */
	private String boardRead = "";

	private volatile SailingView view;
	private final BoatHealth health = new BoatHealth();
	/** What to take from the notice board that's open, by table row, and what everything on it gives. */
	private volatile Map<Integer, Integer> offers = Map.of();
	private volatile Set<Integer> picks = Set.of();

	@Inject
	SailingGuide(Client client, ClientThread clientThread, ConfigManager configManager, ItemManager itemManager, EventBus eventBus,
		ScheduledExecutorService executor, NaspConfig config, Fittings fittings, Cargo hold)
	{
		this.hold = hold;
		this.fittings = fittings;
		this.client = client;
		this.clientThread = clientThread;
		this.configManager = configManager;
		this.itemManager = itemManager;
		this.executor = executor;
		this.config = config;
		finder = new WayFinder("sailing", eventBus::post, this::go);
	}

	void begin(Stock stock, Runnable changed)
	{
		this.stock = stock;
		errands = new Errands(client, itemManager, stock, this);
		this.changed = changed;
	}

	/** What to click on the way there on foot. */
	List<Hop> getClicks()
	{
		return !guiding || way == null || isAboard() ? List.of() : way.clicks;
	}

	SailingView getView()
	{
		return view;
	}

	BoatHealth getHealth()
	{
		return health;
	}

	boolean isGuiding()
	{
		return guiding;
	}

	/** XP by the row of each task on the board. */
	Map<Integer, Integer> getOffers()
	{
		return offers;
	}

	Set<Integer> getPicks()
	{
		return picks;
	}

	/** Something the player has everything for and just got the level to build, or null. Only tells once. */
	String takeNews()
	{
		String now = news;
		news = null;
		return now;
	}

	Errands getErrands()
	{
		return errands;
	}

	/** The bounties in hand with how many are still to get, while the player does those. */
	Map<Bounty, Integer> getHunts()
	{
		return config.sailBounties() ? hunts : Map.of();
	}

	/** Where on the boat to do what comes next, or null. */
	Refit.Part getAt()
	{
		return guiding && isAboard() ? at : null;
	}

	/** Leads the player to something for the boat or to someone to hire, before going on. @param name what or who, or nothing to go on with training */
	void setErrand(String name)
	{
		errand = name;
		errands.reset();
		configManager.setRSProfileConfiguration(NaspConfig.GROUP, ERRAND, name);
		if (!guiding && !name.isEmpty())
		{
			start();
		}
		refresh();
	}

	void onMessage(PluginMessage message)
	{
		finder.onMessage(message);
	}

	/** Forgets everything and reads what was saved about this account. */
	void reset()
	{
		pause();
		on = Boolean.TRUE.equals(configManager.getRSProfileConfiguration(NaspConfig.GROUP, ON, Boolean.class));
		sea = configManager.getRSProfileConfiguration(NaspConfig.GROUP, SEA);
		sea = sea == null ? "" : sea;
		errand = configManager.getRSProfileConfiguration(NaspConfig.GROUP, ERRAND);
		errand = errand == null ? "" : errand;
		sorting = false;
		request++;
		lastXp = -1;
		road = null;
		view = null;
		duck = null;
		troll = null;
		reading = null;
		bankRead = configManager.getRSProfileConfiguration(NaspConfig.GROUP, BANK_READ) != null;
		shut.clear();
		Dock.all().stream().filter(d -> d.getQuest() != null || d.getVisited() >= 0).forEach(shut::add);
		replan();
		meters.clear();
		for (Method method : Method.values())
		{
			meters.put(method, RateMeter.load(configManager.getRSProfileConfiguration(NaspConfig.GROUP, RATE + method.name())));
		}
	}

	/** Call when the bank's contents are in. */
	void sawBank()
	{
		if (!bankRead)
		{
			bankRead = true;
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, BANK_READ, true);
		}
	}

	/** Whether the player started this and hasn't stopped it since, on this account. */
	boolean isOn()
	{
		return on;
	}

	/** Asks for the way again. Call when Shortest Path may have forgotten it. */
	void askAgain()
	{
		asked = "";
	}

	/** @param bag what's in the inventory, without notes */
	void setBag(Map<Integer, Integer> bag)
	{
		this.bag = bag;
	}

	/** What the player has on them and can use, so without notes. */
	Map<Integer, Integer> getCarried()
	{
		Map<Integer, Integer> carried = new HashMap<>(bag);
		stock.total(NaspPlugin.WORN).forEach((id, n) -> carried.merge(id, n, Integer::sum));
		return carried;
	}

	/** What they have as notes. */
	Map<Integer, Integer> getNotes()
	{
		Map<Integer, Integer> notes = new HashMap<>(stock.total(NaspPlugin.BAG, NaspPlugin.NOTES));
		notes.replaceAll((id, n) -> n - bag.getOrDefault(id, 0));
		return notes;
	}

	/** What to have in the bank tab: the tools to fetch, and materials for the next thing on the boat if it can go on now. */
	Packing getPacking()
	{
		List<Supply> gear = new ArrayList<>(tools);
		SailingView now = view;
		if (Errands.isAll(errand))
		{
			errands.getLoad().stream().filter(m -> tools.stream().noneMatch(t -> t.getItemId() == m.getItemId())).forEach(gear::add);
		}
		else if (now != null && now.refit != null && now.refit.getSailing() <= now.level && !now.planless && (errand.isEmpty() || errand.equals(now.refit.getName())) && !now.refit.isTooHard(now.construction))
		{
			// What's still missing of it is among the tools already.
			now.refit.getMaterials().stream().filter(m -> tools.stream().noneMatch(t -> t.getItemId() == m.getItemId())).forEach(gear::add);
		}
		return Packing.gear(gear, getCarried(), stock.total(NaspPlugin.BAG, NaspPlugin.WORN, NaspPlugin.NOTES, NaspPlugin.BANK), bankRead).withNotes(getNotes());
	}

	/** "spyglass", or whatever else has to come out of the cargo hold first, or null if nothing does. */
	String getHoldTools()
	{
		List<Supply> now = holdTools;
		return now.isEmpty() ? null : now.stream().map(Supply::getName).collect(Collectors.joining(" and "));
	}

	/**
	 * What to do at the cargo hold right now, or null if nothing.
	 *
	 * @param docked whether the boat is close enough to a dock to get off
	 */
	String getHoldTodo(boolean docked)
	{
		if (getHoldTools() != null)
		{
			return "Open the cargo hold and take a " + getHoldTools();
		}
		if (docked && sorting && !hold.isBagFull() && hold.getCount() > 0)
		{
			return "Take salvage out of the cargo hold";
		}
		if (carrying)
		{
			return isStowing() ? "Put the crate in the cargo hold" : null;
		}
		WorldPoint here = docked ? where() : null;
		return here != null && isUnloading(portHere(here)) ? hands() + "Take a crate out of the cargo hold" : null;
	}

	/** Whether the crate the player is carrying goes on the boat, as opposed to being handed in here. */
	private boolean isStowing()
	{
		WorldPoint here = where();
		return carrying && !held().isEmpty() && !(fromHold != null ? fromHold : here != null && isUnloading(portHere(here)));
	}

	/** Whether there are crates on the boat for this port. */
	private boolean isUnloading(Port port)
	{
		return port != null && held().stream().anyMatch(d -> d.isAboard() && d.getTask().getTo() == port);
	}

	/** "Take off your weapon first. " or the like while it's in the way of carrying a crate, or nothing. */
	private String hands()
	{
		ItemContainer worn = client.getItemContainer(InventoryID.WORN);
		Item[] items = worn == null ? new Item[0] : worn.getItems();
		boolean weapon = items.length > WEAPON && items[WEAPON].getId() > 0;
		boolean shield = items.length > SHIELD && items[SHIELD].getId() > 0;
		return weapon || shield ? "Take off your " + (weapon && shield ? "weapon and shield" : weapon ? "weapon" : "shield") + " first. " : "";
	}

	/** Whether there's something in the bank to fetch before going on. */
	boolean isFetching()
	{
		return !tools.isEmpty();
	}

	/** Shows the way, going on with the sea the player was working on. */
	void start()
	{
		guiding = true;
		on = true;
		configManager.setRSProfileConfiguration(NaspConfig.GROUP, ON, true);
		asked = "";
		long now = Instant.now().getEpochSecond();
		meters.values().forEach(m -> m.start(now));
		refresh();
	}

	/** Stops until the player starts it again. */
	void stop()
	{
		on = false;
		configManager.setRSProfileConfiguration(NaspConfig.GROUP, ON, false);
		setSea("");
		pause();
	}

	private void setSea(String name)
	{
		if (!name.equals(sea))
		{
			sea = name;
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, SEA, name);
		}
	}

	/** Takes the way off the screen but remembers what the player was doing. */
	void pause()
	{
		guiding = false;
		tools = List.of();
		holdTools = List.of();
		asked = "";
		stop = null;
		way = null;
		looked = null;
		finder.clear();
		if (view != null)
		{
			refresh();
		}
	}

	/** Clears the page while nobody is logged in. What the player was doing stays. */
	void onLogout()
	{
		request++;
		view = null;
		changed.run();
	}

	/** @param xp the new total */
	void onXp(int xp)
	{
		int gained = lastXp < 0 ? 0 : xp - lastXp;
		lastXp = xp;
		Method method = isRacing() ? nearestTrial() : guiding ? doing() : null;
		RateMeter meter = method == null ? null : meters.get(method);
		// A big lump is a quest reward or a lamp, and not training.
		boolean lump = view != null && gained > Math.max(SMALL_LUMP, view.suggested * LUMP);
		if (gained > 0 && meter != null && !lump)
		{
			meter.gain(gained, Instant.now().getEpochSecond());
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, RATE + method.name(), meter.save());
		}
	}

	/** Call once a tick while logged in. @param watched whether the Sailing page is open */
	void onTick(boolean watched)
	{
		ticks++;
		if (!loaded)
		{
			loaded = true;
			couriers = CourierReader.read(client);
			byId = couriers.stream().filter(c -> c.getId() != 0).collect(Collectors.toMap(Courier::getId, c -> c, (first, second) -> first));
			bounties = CourierReader.readBounties(client);
			replan();
		}
		finder.onTick();
		hunts = readHunts();
		readBoard();
		readHealth();
		readJobs();
		readCargo();
		boolean crate = client.getVarbitValue(VarbitID.SAILING_CARRYING_CARGO) != 0;
		if (crate != carrying)
		{
			carrying = crate;
			fromHold = crate ? isAboard() : null;
		}
		if (guiding)
		{
			follow();
		}
		if (ticks % (view == null || guiding || watched || isAboard() ? REFRESH_TICKS : IDLE_TICKS) == 0)
		{
			refresh();
		}
	}

	/** How the boat is doing. Ashore, that's how the last one was left. */
	private void readHealth()
	{
		int now = client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_HP);
		int most = client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_HP_MAX);
		if (!isAboard())
		{
			int last = client.getVarbitValue(VarbitID.SAILING_LAST_PERSONAL_BOAT_BOARDED) - 1;
			boolean known = last >= 0 && last < BOATS;
			now = known ? client.getVarbitValue(VarbitID.SAILING_BOAT_1_STORED_HP + last) : 0;
			most = known ? client.getVarbitValue(VarbitID.SAILING_BOAT_1_STORED_MAXHP + last) : 0;
		}
		health.update(now, most, RepairKit.best(stock.total(NaspPlugin.BAG), most - now));
	}

	/** A trip to the bank for repair kits before setting off in a damaged boat, or null if there are none to fetch. */
	private List<Stop> kits()
	{
		if (!health.isHurt() || carrying || !stock.hasSeen(NaspPlugin.BAG))
		{
			return null;
		}
		Supply kit = RepairKit.fetch(stock.total(NaspPlugin.BAG), stock.total(NaspPlugin.BANK), health.getDamage());
		if (kit == null)
		{
			return null;
		}
		tools = List.of(kit);
		return banks("Your boat's health is " + health.getLabel() + ". Take out your " + kit.getName() + (kit.getQuantity() > 1 ? "s" : "") + " to mend it.");
	}

	private int level()
	{
		return client.getRealSkillLevel(Skill.SAILING);
	}

	private boolean isRacing()
	{
		return client.getVarbitValue(VarbitID.SAILING_BT_IN_TRIAL) != 0;
	}

	/** Whether there's a crate in the player's hands. */
	boolean isCarrying()
	{
		return carrying;
	}

	boolean isAboard()
	{
		return client.getVarbitValue(VarbitID.SAILING_BOARDED_BOAT) != 0;
	}

	/** Where the player is on the map. Aboard, the player is in the boat's own little world and only the boat is on the map. */
	WorldPoint where()
	{
		Player player = client.getLocalPlayer();
		if (player == null)
		{
			return null;
		}
		WorldEntity boat = player.getWorldView().isTopLevel() ? null : client.getTopLevelWorldView().worldEntities().byIndex(player.getWorldView().getId());
		return boat == null ? player.getWorldLocation() : WorldPoint.fromLocal(client, boat.getLocalLocation());
	}

	private static double distance(WorldPoint from, int x, int y)
	{
		return from == null ? Double.MAX_VALUE : Math.max(Math.abs(from.getX() - x), Math.abs(from.getY() - y));
	}

	private static Port closestPort(WorldPoint here)
	{
		return Arrays.stream(Port.values()).min(Comparator.comparingDouble(p -> distance(here, p.getX(), p.getY()))).get();
	}

	private Port portHere(WorldPoint here)
	{
		Port port = closestPort(here);
		return distance(here, port.getX(), port.getY()) <= IN_PORT ? port : null;
	}

	private Method nearestTrial()
	{
		WorldPoint here = where();
		return Arrays.stream(Method.values()).filter(Method::isTrial).min(Comparator.comparingDouble(m -> distance(here, m.getX(), m.getY()))).get();
	}

	/** What the player should be doing, or null. */
	private Method doing()
	{
		return isFinishing() ? Method.COURIERS : isHunting() ? Method.BOUNTIES : planned();
	}

	/** What's fastest at this level, or null. */
	private Method planned()
	{
		return road == null || road.getLegs().isEmpty() ? null : road.getLegs().get(0).getMethod();
	}

	/** Whether there are courier tasks to finish before going on with something faster. The player took them, so they want them done. */
	private boolean isFinishing()
	{
		return config.sailCouriers() && planned() != Method.COURIERS && !held().isEmpty();
	}

	/** Crates come first, since those are quicker to hand in. */
	private boolean isHunting()
	{
		return !getHunts().isEmpty() && held().isEmpty();
	}

	private Map<Bounty, Integer> readHunts()
	{
		Map<Bounty, Integer> now = new LinkedHashMap<>();
		for (int i = 0; i < SLOTS.length; i++)
		{
			int id = client.getVarbitValue(SLOTS[i][0]);
			int got = client.getVarbitValue(HUNTED[i]);
			bounties.stream().filter(b -> id != 0 && b.getId() == id).findFirst().ifPresent(b -> now.put(b, Math.max(0, b.getAmount() - got)));
		}
		return now;
	}

	private void follow()
	{
		WorldPoint here = where();
		if (here == null || road == null)
		{
			return;
		}
		if (level() >= config.sailingGoal())
		{
			stop();
			return;
		}
		if (looked != null && distance(here, looked.getX(), looked.getY()) > LEFT_PORT)
		{
			looked = null;
		}
		tools = List.of();
		holdTools = List.of();
		todo = List.of();
		at = null;
		if (isAtShipyard())
		{
			inside(here);
			return;
		}
		Chart job = job();
		List<Stop> chore = errand.isEmpty() || isRacing() || carrying || job != null || isBoatless() ? null : errands.stops(errand, here);
		if (chore == null && view != null && !errand.isEmpty() && errands.isDone(errand))
		{
			setErrand("");
		}
		// Any boat will do for an errand.
		Method method = job != null ? Method.CHARTING : chore != null ? Method.COURIERS : doing();
		List<Stop> stops = method == null || isRacing() || isBoatless() ? List.of() : job != null ? List.of(spot(job, here)) : chore != null ? chore : stops(method, here);
		int level = level();
		stops.stream().filter(s -> method == Method.COURIERS && chore == null && s.dock == null).forEach(s -> s.dock = Dock.closest(s.x, s.y, -1, level));
		Stop passing = method == Method.COURIERS && chore == null && isAboard() && !carrying ? passing(stops, here) : null;
		stops = passing == null ? stops : List.of(passing);
		if (!isAboard() && !stops.isEmpty())
		{
			// Whatever can be done on foot first, and then to the boat.
			List<Stop> walk = stops.stream().filter(s -> !s.sail).collect(Collectors.toList());
			stops = walk.isEmpty() ? boarding(method, here) : walk;
			Dock next = stops.size() == 1 && (stops.get(0).boarding || stops.get(0).shipwright) ? stops.get(0).dock : null;
			Supply ride = next == null || !isAtBank(here) ? null : ride(next, here, false);
			if (ride != null)
			{
				stops = fetch(List.of(ride), "Take out your " + ride.getName() + ". It goes near " + next.getName() + ".");
			}
		}
		String question = method + "|" + isAboard() + stops.stream().map(s -> s.title + s.x + s.y).collect(Collectors.joining("|"));
		if (!question.equals(asked))
		{
			asked = question;
			stop = null;
			way = null;
			if (stops.isEmpty())
			{
				finder.clear();
				refresh();
				return;
			}
			wanted = stops;
			// Aboard, only sailing counts, so the boat comes along.
			ask(isAboard());
		}
		else if (stop != null && !stops.isEmpty())
		{
			// Same place, but what's left to do there may have changed.
			Stop now = stops.stream().filter(s -> s.title.equals(stop.title) && s.x == stop.x).findFirst().orElse(stop);
			if (!now.todo.equals(stop.todo) || !now.shopping.equals(stop.shopping) || countHops(here))
			{
				stop = now;
				refresh();
			}
		}
	}

	/** The Shipyard isn't on the map, so there's no way to ask for. */
	private void inside(WorldPoint here)
	{
		if (!errand.isEmpty() && view != null && errands.isDone(errand))
		{
			setErrand("");
		}
		Stop next = errands.yard(errand, here);
		if (stop == null || !asked.isEmpty() || !next.title.equals(stop.title) || !next.todo.equals(stop.todo) || next.x != stop.x)
		{
			asked = "";
			stop = next;
			way = null;
			wanted = List.of();
			options = Map.of();
			finder.clear();
			refresh();
		}
	}

	private void ask(boolean boatOnly)
	{
		byBoat = boatOnly;
		options = new LinkedHashMap<>();
		// To the water by the dock, because the tile on land would do for docking somewhere else and walking from there too.
		wanted.forEach(s -> options.put(boatOnly && s.dock != null ? slot(s, s.dock.getWaterX(), s.dock.getWaterY()) : slot(s, s.x, s.y), s));
		Map<String, Object> settings = boatOnly || !config.packTeleports() ? new HashMap<>() : WayFinder.itemSettings(config.minigameTeleports(), false);
		settings.put("useSailingMoves", true);
		if (boatOnly)
		{
			OTHER_WAYS.forEach(w -> settings.put(w, false));
		}
		finder.adjust(settings);
		finder.ask(options.keySet());
	}

	private static Slot slot(Stop stop, int x, int y)
	{
		return new Slot("sail." + stop.title + "." + stop.x, stop.title, "SAILING", 1, x, y);
	}

	/** Called when Shortest Path answers, or when it doesn't. */
	private void go(WayFinder.Way next)
	{
		if (!guiding || !options.containsKey(next.slot))
		{
			return;
		}
		if (!next.found && !next.late && byBoat)
		{
			// The boat must be somewhere else.
			ask(false);
			return;
		}
		Slot target = next.slot;
		WorldPoint here = where();
		if (!next.found)
		{
			target = options.keySet().stream().min(Comparator.comparingDouble(s -> distance(here, s.getX(), s.getY()))).get();
		}
		way = next;
		hopsDone = 0;
		stop = options.get(target);
		if (config.drawPath())
		{
			finder.draw(target);
		}
		refresh();
	}

	private boolean countHops(WorldPoint here)
	{
		int before = hopsDone;
		for (int i = hopsDone; way != null && i < way.travel.size(); i++)
		{
			WorldPoint landing = way.travel.get(i).to;
			if (landing != null && distance(here, landing.getX(), landing.getY()) <= AT_STOP)
			{
				hopsDone = i + 1;
			}
		}
		return hopsDone != before;
	}

	private List<Stop> stops(Method method, WorldPoint here)
	{
		switch (method)
		{
			case CHARTING:
				return charts(here);
			case COURIERS:
				return deliveries(here);
			case SALVAGING:
			case TRAWLING:
			case BOUNTIES:
				return atSea(method, here);
			default:
				if (isAboard() && distance(here, method.getX(), method.getY()) <= NEAR_TRIAL)
				{
					return List.of();
				}
				Stop start = new Stop(method.getLabel(), List.of("Talk to " + master(method) + " to start. Dismiss your crew first.", method.getNeeds()), method.getX(), method.getY(), -1);
				start.sail = true;
				return List.of(start);
		}
	}

	private static Refit.Part toolFor(Method method)
	{
		return method == Method.SALVAGING ? Refit.Part.HOOK : method == Method.TRAWLING ? Refit.Part.NET : Refit.Part.CANNON;
	}

	/** The boats the player can use now: the one they're on, or any of them ashore. */
	private List<Boat> atHand()
	{
		int last = client.getVarbitValue(VarbitID.SAILING_LAST_PERSONAL_BOAT_BOARDED);
		List<Boat> all = boats();
		List<Boat> here = isAboard() ? all.stream().filter(b -> b.getSlot() == last).collect(Collectors.toList()) : all;
		return here.isEmpty() ? all : here;
	}

	/** The biggest boat with something on it, or just the biggest. */
	private Boat bestFor(Method method)
	{
		int tool = toolFor(method).ordinal();
		return atHand().stream().max(Comparator.comparingInt((Boat b) -> parts(b)[tool] > 0 ? 1 : 0).thenComparingInt(Boat::getType)).orElse(null);
	}

	/** To the wrecks, the shoals or what there is to hunt. Once there, what to do is up to what's in sight. */
	private List<Stop> atSea(Method method, WorldPoint here)
	{
		Boat boat = bestFor(method);
		int[] parts = boat == null ? null : parts(boat);
		if (parts == null || parts[toolFor(method).ordinal()] == 0)
		{
			todo = List.of("Your boat needs a " + (method == Method.SALVAGING ? "salvaging hook" : method == Method.TRAWLING ? "trawling net" : "cannon") + " for this.");
			return List.of();
		}
		List<Stop> stops = new ArrayList<>();
		if (method == Method.SALVAGING)
		{
			if (sort(parts))
			{
				return Place.stations().stream().map(p -> stationAt(p, here)).collect(Collectors.toList());
			}
			int kind = Place.bestWreck(level(), parts);
			String name = Method.wreckName(kind);
			Place.wrecks(kind, parts).forEach(p -> stops.add(site(Character.toUpperCase(name.charAt(0)) + name.substring(1) + " shipwrecks", "Sail to the wrecks. They're the biggest you can do.", p)));
		}
		else if (method == Method.TRAWLING)
		{
			Shoal.best(client.getRealSkillLevel(Skill.FISHING), parts).forEach(s -> stops.add(site(s.getFish() + " shoal",
				"Sail to where the shoal stops and wait for it there.", s.closest(here.getX(), here.getY()))));
		}
		else
		{
			hunts.forEach((bounty, left) ->
			{
				if (left > 0)
				{
					Place.grounds(bounty.getAlive(), parts).forEach(p -> stops.add(site(bounty.getName(), "Sail to where you can find them. Bring cannonballs and food.", p)));
					return;
				}
				Port port = bounty.getPort();
				Stop stop = new Stop(port.getLabel(), List.of("Hand in your bounty: " + bounty.getName()), port.getX(), port.getY(), port.getLedger());
				stop.dock = Dock.closest(stop.x, stop.y, -1, level());
				stop.sail = port != portHere(here);
				stops.add(stop);
			});
		}
		ToDoubleFunction<Stop> far = s -> distance(here, s.x, s.y);
		if (isAboard() && stops.stream().anyMatch(s -> s.dock == null && far.applyAsDouble(s) <= AT_SITE))
		{
			todo = atSite(method, parts);
			return List.of();
		}
		todo = stops.isEmpty() ? List.of("Your boat can't get to any yet. The water there takes better parts.") : List.of();
		return stops.stream().sorted(Comparator.comparingDouble(far)).limit(SITES).collect(Collectors.toList());
	}

	private static Stop site(String title, String todo, Place place)
	{
		Stop stop = new Stop(title, List.of(todo), place.getX(), place.getY(), -1);
		stop.sail = true;
		return stop;
	}

	/** What to do among the wrecks, by a shoal, or with something to hunt around. */
	private List<String> atSite(Method method, int[] parts)
	{
		if (method == Method.TRAWLING)
		{
			return List.of("Keep your boat next to the shoal. The sign on it says what to do with your net.");
		}
		if (method == Method.BOUNTIES)
		{
			return hunts.entrySet().stream().filter(h -> h.getValue() > 0).map(h -> h.getKey().getName() + ": " + h.getValue() + " to go").collect(Collectors.toList());
		}
		boolean station = parts[Refit.Part.STATION.ordinal()] > 0;
		if (station ? hold.isBagFull() || hold.isFull() : hold.isBagFull())
		{
			at = station ? Refit.Part.STATION : Refit.Part.HOLD;
			return List.of(!station ? "Put your salvage in the cargo hold." : hold.isBagFull() ? "Sort your salvage at the salvaging station." : "Your cargo hold is full. Take salvage out and sort it at the salvaging station.");
		}
		return List.of("Stop next to an outlined wreck and use your hook. Once it sinks, go on to the next one.");
	}

	/** Without a salvaging station on board, a boat that's full has to go back to port until all of it is sorted. */
	private boolean sort(int[] parts)
	{
		sorting = parts[Refit.Part.STATION.ordinal()] <= 0 && (sorting ? hold.countSalvage() > 0 || hold.getCount() > 0 : hold.isFull() && hold.isBagFull());
		return sorting;
	}

	private Stop stationAt(Place place, WorldPoint here)
	{
		Dock dock = Dock.closest(place.getX(), place.getY(), -1, level());
		Stop stop = new Stop("Salvaging station, " + dock.getName(), List.of("Sort your salvage here, then get more out of your cargo hold until it's empty."), place.getX(), place.getY(), ObjectID.SAILING_PORT_SALVAGING_STATION);
		stop.dock = dock;
		// Back aboard for more once what's in hand is sorted.
		stop.sail = hold.countSalvage() == 0 || distance(here, place.getX(), place.getY()) > IN_PORT;
		return stop;
	}

	/** Whether the player has never had a boat, so there's nothing to do here until they've done the quest for it. */
	private boolean isBoatless()
	{
		return !isAboard() && boats().isEmpty();
	}

	List<Boat> boats()
	{
		List<Boat> boats = new ArrayList<>();
		for (int i = 0; i < BOATS; i++)
		{
			int offset = i * NEXT_BOAT;
			if (client.getVarbitValue(VarbitID.SAILING_BOAT_1_OWNED + offset) != 0)
			{
				int port = client.getVarbitValue(VarbitID.SAILING_BOAT_1_PORT + offset);
				boats.add(new Boat(i + 1, client.getVarbitValue(VarbitID.SAILING_BOAT_1_TYPE + offset),
					Dock.of(port), client.getVarbitValue(VarbitID.SAILING_BOAT_1_TELEPORT_FOCUS + offset) != 0, port == CAPSIZED));
			}
		}
		return boats;
	}

	/** Where to get aboard. */
	private List<Stop> boarding(Method method, WorldPoint here)
	{
		List<Stop> kits = kits();
		if (kits != null)
		{
			return kits;
		}
		List<Boat> boats = boats();
		boolean loaded = isLoaded();
		int last = client.getVarbitValue(VarbitID.SAILING_LAST_PERSONAL_BOAT_BOARDED);
		// Crates stay on the boat they were put on, and the trials only take a skiff.
		List<Boat> right = boats.stream().filter(b -> method.isTrial() ? b.getType() == Boat.SKIFF : !loaded || b.getSlot() == last).collect(Collectors.toList());
		if (method == Method.SALVAGING || method == Method.TRAWLING || method == Method.BOUNTIES)
		{
			Boat best = bestFor(method);
			right = best == null ? right : List.of(best);
		}
		if (method == Method.CHARTING)
		{
			right = boats.stream().filter(b -> chartsLeft.stream().anyMatch(c -> c.getSea().equals(sea) && c.isFor(parts(b)))).collect(Collectors.toList());
		}
		if (right.isEmpty() && !method.isTrial())
		{
			right = boats;
		}
		if (right.isEmpty() && method.isTrial())
		{
			List<Stop> bank = coins(SKIFF_PRICE, SKIFF_PRICE);
			return bank != null ? bank : docks().stream().filter(Dock::hasShipwright)
				.map(d -> new Stop("Shipwright, " + d.getName(), List.of("Buy a skiff for 15,000 coins. The trials don't allow any other boat."), d.getX(), d.getY(), -1))
				.peek(s ->
				{
					s.shipwright = true;
					s.action = "Buy-boat";
				}).collect(Collectors.toList());
		}
		boolean summon = !loaded && client.getRealSkillLevel(Skill.MAGIC) >= SUMMON_LEVEL;
		List<Stop> stops = new ArrayList<>();
		List<Boat.Way> ways = Boat.ways(right, docks(), loaded, here.getX(), here.getY());
		int fee = ways.stream().filter(Boat.Way::isRecovery).mapToInt(w -> w.getBoat().getRecoveryCost()).min().orElse(0);
		if (fee > 0)
		{
			// Better hulls cost more, so bring some to spare.
			List<Stop> bank = coins(fee, fee * 2);
			if (bank != null && ways.stream().allMatch(Boat.Way::isRecovery))
			{
				return bank;
			}
			if (bank != null)
			{
				tools = List.of();
				ways = ways.stream().filter(w -> !w.isRecovery()).collect(Collectors.toList());
			}
		}
		for (Boat.Way way : ways)
		{
			Boat boat = way.getBoat();
			List<String> todo = new ArrayList<>();
			if (way.isRecovery())
			{
				stops.add(recovery(boat, way.getDock()));
				continue;
			}
			todo.add(getHoldTools() != null ? "Board it and take a " + getHoldTools() + " from the cargo hold."
				: sorting ? "Board it and take more salvage out of the cargo hold."
				: isStowing() ? "Board it and put the crate in the cargo hold."
				: !carrying && isUnloading(portHere(here)) ? hands() + "Board it and take a crate out of the cargo hold." : "Board it and take the helm.");
			if (health.isHurt() && boat.getSlot() == last)
			{
				todo.add("Its health is " + health.getLabel() + ". " + (health.getKit() != null ? "Mend it with your " + health.getKit().getName() + " once you're aboard."
					: "Get a few repair kits before you go far."));
			}
			if (summon && boat.isSummonable() && boat.getDock() != null)
			{
				todo.add("Or cast Summon Boat at any dock you're closer to.");
			}
			Stop stop = new Stop("Your " + boat.getKind() + ", " + way.getDock().getName(), todo, way.getDock().getX(), way.getDock().getY(), -1);
			stop.dock = way.getDock();
			stop.boarding = true;
			stop.action = boat.getSlot() == last ? "Board-previous" : null;
			stops.add(stop);
		}
		return stops;
	}

	/** Having a boat brought over by a shipwright. */
	Stop recovery(Boat boat, Dock dock)
	{
		Stop stop = new Stop("Shipwright, " + dock.getName(), List.of((boat.isCapsized() ? "Your " + boat.getKind() + " capsized. Ask the shipwright to recover it."
			: "Ask the shipwright to bring your " + boat.getKind() + " here.") + " It costs about " + Format.number(boat.getRecoveryCost()) + " coins or a bit more.",
			"Anything left in its cargo hold is lost."), dock.getX(), dock.getY(), -1);
		stop.shipwright = true;
		stop.action = "Recover-boat";
		stop.boat = boat;
		return stop;
	}

	/** Whether the player is on this boat. */
	boolean isOn(Boat boat)
	{
		return isAboard() && client.getVarbitValue(VarbitID.SAILING_LAST_PERSONAL_BOAT_BOARDED) == boat.getSlot();
	}

	/** Whether there are crates for a task on a boat, which would be lost if it was brought over. */
	boolean isLoaded()
	{
		return held().stream().anyMatch(Delivery::isStarted);
	}

	/** Whether the player is at the Shipyard, which is a place of its own where boats are built. */
	boolean isAtShipyard()
	{
		WorldPoint here = where();
		return client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_SHIPYARD_MODE) != 0 || here != null && Scenery.findAny(client, here, IN_PORT, ObjectID.SAILING_SHIPYARD_SCHEMATICS) != null;
	}

	/** "Daylight Chaser", or nothing if it can't be told. */
	String getName(Boat boat)
	{
		int offset = (boat.getSlot() - 1) * NEXT_BOAT;
		return IntStream.range(0, NAMES.length).mapToObj(i ->
		{
			int pick = client.getVarbitValue(VarbitID.SAILING_BOAT_1_NAME_1 + i + offset) - 1;
			Object[] words = pick <= 0 ? new Object[0] : client.getDBTableField(NAMES[i], DBTableID.SailingBoatNameOptions.COL_OPTION, 0);
			return pick < words.length && pick > 0 ? String.valueOf(words[pick]) : "";
		}).filter(w -> !w.isEmpty()).collect(Collectors.joining(" "));
	}

	static String master(Method trial)
	{
		return trial == Method.TEMPOR ? "Rum-dashed Ralph" : trial == Method.JUBBLY ? "Gurtob" : "Gwyna";
	}

	/** Keeps to one sea until it's done, so the player isn't sent back and forth. */
	private List<Stop> charts(WorldPoint here)
	{
		int level = level();
		List<Chart> open = chartsLeft.stream().filter(c -> c.getSea().equals(sea) && c.isOpen(level) && client.getVarbitValue(c.getVarbit()) == 0)
			.collect(Collectors.toList());
		if (open.isEmpty())
		{
			readCharts();
			// Ashore, what counts is where the voyage starts and not where the player happens to be.
			Dock dock = isAboard() ? null : boats().stream().map(Boat::getDock).filter(d -> d != null)
				.min(Comparator.comparingDouble(d -> distance(here, d.getX(), d.getY()))).orElse(null);
			open = Chart.bestSea(chartsLeft, level, dock == null ? here.getX() : dock.getX(), dock == null ? here.getY() : dock.getY());
			setSea(open.isEmpty() ? "" : open.get(0).getSea());
		}
		// A bottle can be drunk anywhere, so there's no going back for one that was kept for later, unless it's all that's left.
		List<Chart> opened = open.stream().filter(this::hasBottle).collect(Collectors.toList());
		List<Chart> atHand = opened.stream().filter(c -> isAboard() && distance(here, c.getStopX(), c.getStopY()) <= AT_CRATE).collect(Collectors.toList());
		if (!atHand.isEmpty())
		{
			open = atHand;
		}
		else if (opened.size() < open.size())
		{
			open = open.stream().filter(c -> !opened.contains(c)).collect(Collectors.toList());
		}
		// The cargo hold only gives out a tool that isn't in the bank, so the bank comes first.
		List<Supply> fetch = open.stream().flatMap(c -> missing(c).stream()).filter(t -> !bankRead || isBanked(t)).distinct().collect(Collectors.toList());
		if (!fetch.isEmpty() && !isAboard())
		{
			tools = fetch;
			String names = fetch.stream().map(Supply::getName).collect(Collectors.joining(" and "));
			String todo = bankRead ? "Take out your " + names + ". You need it for charting." : "Open your bank and take out your " + names + ", if it's in there.";
			return banks(todo);
		}
		if (open.stream().anyMatch(c -> !lacks(c) || !isBanked(c)))
		{
			// Already at sea: leave what needs something from the bank for later.
			open.removeIf(c -> lacks(c) && isBanked(c));
		}
		holdTools = open.stream().flatMap(c -> missing(c).stream()).filter(t -> !isBanked(t)).distinct().collect(Collectors.toList());
		return open.stream().map(c -> spot(c, here)).collect(Collectors.toList());
	}

	/** Something to chart on the way to the next port, if that's worth it, or null. @param stops the ports to go to */
	private Stop passing(List<Stop> stops, WorldPoint here)
	{
		Stop port = stops.stream().min(Comparator.comparingDouble(s -> Math.hypot(s.x - here.getX(), s.y - here.getY()))).orElse(null);
		if (port == null || view == null || !config.sailCharting())
		{
			return null;
		}
		double straight = Math.hypot(port.x - here.getX(), port.y - here.getY());
		ToDoubleFunction<Chart> after = c -> Math.hypot(c.getStopX() - port.x, c.getStopY() - port.y);
		ToDoubleFunction<Chart> detour = c -> Math.hypot(c.getStopX() - here.getX(), c.getStopY() - here.getY()) + after.applyAsDouble(c) - straight;
		// Only what's ahead. There's no going back for what was passed by.
		Chart best = getOpenCharts().stream()
			.filter(c -> c.isQuick() && after.applyAsDouble(c) < straight && distance(here, c.getStopX(), c.getStopY()) <= IN_PASSING && !lacks(c))
			.min(Comparator.comparingDouble(detour)).orElse(null);
		if (best == null || !planner.isWorthIt(detour.applyAsDouble(best), view.suggested))
		{
			return null;
		}
		Stop spot = spot(best, here);
		spot.todo.add("It's on your way to " + port.title + ".");
		return spot;
	}

	/** A charting spot as somewhere to go. */
	private Stop spot(Chart c, WorldPoint here)
	{
		List<String> todo = new ArrayList<>();
		for (Supply tool : missing(c))
		{
			todo.add(isBanked(tool) ? "Your " + tool.getName() + " is in your bank, and you need it here." : "Take a " + tool.getName() + " from your boat's cargo hold.");
		}
		if (c.isDive())
		{
			todo.add("Wear your diving gear.");
		}
		todo.add(c == troll ? "Give the weather station back to the troll you got it from." : c.getTodo());
		Stop spot = new Stop(c.getKind() + ", " + c.getSea(), todo, c.getStopX(), c.getStopY(), -1);
		spot.spotX = c.getX();
		spot.spotY = c.getY();
		spot.chart = c;
		spot.dock = c.getLand() < 0 ? null : Dock.closest(c.getStopX(), Chart.surface(c.getStopY()), c.getLand(), level());
		// An island can be walked once the player is on it. Without the tool, the boat comes first even for something on land.
		spot.sail = !(c.isAshore() || (c.getLand() >= 0 && c.getLand() == landHere(here))) || lacks(c);
		return spot;
	}

	/** The stretch of land the player is on, going by the closest dock. */
	static int landHere(WorldPoint here)
	{
		return Dock.closest(here.getX(), Chart.surface(here.getY()), -1, Experience.MAX_REAL_LEVEL).getLand();
	}

	/** Any bank will do, so Shortest Path picks the quickest. */
	/** To the bank for something. */
	List<Stop> fetch(List<Supply> items, String todo)
	{
		tools = items;
		return banks(todo);
	}

	/** A teleport to bring for a dock that's far off, or null without one or if there's no need. @param buying whether the player is buying things anyway */
	Supply ride(Dock dock, WorldPoint here, boolean buying)
	{
		if (!config.packTeleports() || carrying || distance(here, dock.getX(), dock.getY()) <= FAR_OFF)
		{
			return null;
		}
		int item = Teleport.toDock(dock.getName(), getCarried().keySet(), stock.total(NaspPlugin.BANK).keySet(), buying);
		return item == -1 ? null : new Supply(item, itemManager.getItemComposition(item).getName(), 1);
	}

	/** Whether the player is by a bank, so a look in there is no detour. */
	boolean isAtBank(WorldPoint here)
	{
		return Banks.forSailors(client).stream().anyMatch(b -> distance(here, b.getX(), b.getY()) <= BY_BANK);
	}

	private List<Stop> banks(String todo)
	{
		return Banks.forSailors(client).stream().map(b -> new Stop(b.getPlace(), List.of(todo), b.getX(), b.getY(), -1)).peek(s -> s.bank = true).collect(Collectors.toList());
	}

	/** A trip to the bank for coins, or null if the player has enough or has none to fetch. @param spare how many to bring if they have them */
	List<Stop> coins(int needed, int spare)
	{
		if (!stock.hasSeen(NaspPlugin.BAG) || stock.total(NaspPlugin.BAG).getOrDefault(ItemID.COINS, 0) >= needed
			|| (stock.hasSeen(NaspPlugin.BANK) && stock.total(NaspPlugin.BANK).getOrDefault(ItemID.COINS, 0) < needed))
		{
			return null;
		}
		tools = List.of(new Supply(ItemID.COINS, "coins", spare));
		return banks("Take out " + Format.number(spare) + " coins for the shipwright.");
	}

	/** Looks whether a dock that was shut has opened. */
	private void readDocks()
	{
		if (shut.removeIf(d -> d.getQuest() != null ? d.getQuest().getState(client) == QuestState.FINISHED : client.getVarbitValue(d.getVisited()) > 0))
		{
			replan();
		}
	}

	/** Plans with the tasks between ports the player can dock at. */
	private void replan()
	{
		planner = new CourierPlanner(speed, couriers.stream().filter(this::isOpen).collect(Collectors.toList()));
	}

	private boolean isOpen(Courier task)
	{
		return Stream.of(task.getBoard(), task.getFrom(), task.getTo()).noneMatch(p -> shut.contains(Dock.at(p.getX(), p.getY())));
	}

	/** Where the player can dock now. */
	List<Dock> docks()
	{
		int level = level();
		return Dock.all().stream().filter(d -> d.getLevel() <= level && !shut.contains(d)).collect(Collectors.toList());
	}

	private void readCharts()
	{
		// The diving gear comes partway through its quest.
		Set<Quest> done = Stream.of(Quest.PRYING_TIMES, Quest.CURRENT_AFFAIRS, Quest.RECIPE_FOR_DISASTER__PIRATE_PETE)
			.filter(q -> q.getState(client) == QuestState.FINISHED || (q == Quest.RECIPE_FOR_DISASTER__PIRATE_PETE && q.getState(client) == QuestState.IN_PROGRESS))
			.collect(Collectors.toSet());
		Set<Integer> reached = Dock.all().stream().filter(d -> !shut.contains(d)).map(Dock::getLand).collect(Collectors.toSet());
		List<int[]> boats = atHand().stream().map(this::parts).collect(Collectors.toList());
		chartsLeft = Chart.all().stream().filter(c -> client.getVarbitValue(c.getVarbit()) == 0)
			.map(c -> c.open((c.getQuest() == null || done.contains(c.getQuest())) && (c.getLand() < 0 || c.isAshore() || reached.contains(c.getLand()))
				&& (boats.isEmpty() ? c.isFor(null) : boats.stream().anyMatch(c::isFor))))
			.collect(Collectors.toList());
	}

	/** Whether a spot takes something that isn't in the inventory. */
	boolean lacks(Chart chart)
	{
		return !missing(chart).isEmpty();
	}

	/** Whether the player has already opened the crate here and only has to drink what was in it. */
	boolean hasBottle(Chart chart)
	{
		return chart.getBottle() != null && stock.total(NaspPlugin.BAG).containsKey(chart.getBottle().getItemId());
	}

	/** Whether a click on a spot did what it was for, even if it takes more to have it charted. */
	boolean isDone(Chart chart)
	{
		return client.getVarbitValue(chart.getVarbit()) != 0 || hasBottle(chart) || (chart.isReading() && isCarried(Chart.FULL_STATION));
	}

	private boolean isCarried(Supply item)
	{
		return stock.total(NaspPlugin.BAG).containsKey(item.getItemId());
	}

	/** The rest of a charting job the player has started, or null. That comes before anything else. */
	private Chart job()
	{
		return duck != null ? duck : troll == null ? null : isCarried(Chart.FULL_STATION) ? troll : reading;
	}

	/** Uncharted spots the player can do at this level, wherever they are. */
	List<Chart> getOpenCharts()
	{
		int level = level();
		return chartsLeft.stream().filter(c -> c.isOpen(level) && client.getVarbitValue(c.getVarbit()) == 0).collect(Collectors.toList());
	}

	Map<Integer, Set<Port>> getCargo()
	{
		return cargo;
	}

	/** What to take out of the cargo hold here. */
	Set<Integer> getUnload()
	{
		return unload;
	}

	/** Letting go of a duck is only told in the chat. */
	void onChat(ChatMessage event)
	{
		WorldPoint here = where();
		if (event.getType() != ChatMessageType.GAMEMESSAGE || here == null)
		{
			return;
		}
		if (event.getMessage().contains(DUCK_OFF))
		{
			Chart from = started(Chart::isDuck, here);
			duck = from == null ? null : from.next();
			duckAt = ticks;
			duckUntil = ticks + DUCK_TRIP;
		}
		else if (event.getMessage().contains(DUCK_STOPS))
		{
			duckUntil = ticks + DUCK_STAYS;
		}
	}

	private Chart started(Predicate<Chart> kind, WorldPoint here)
	{
		return Chart.all().stream().filter(c -> kind.test(c) && client.getVarbitValue(c.getVarbit()) == 0 && distance(here, c.getX(), c.getY()) <= AT_START)
			.min(Comparator.comparingDouble(c -> distance(here, c.getX(), c.getY()))).orElse(null);
	}

	/** Keeps up with a duck that's on its way and a weather station that's in the inventory. */
	private void readJobs()
	{
		if (duck != null && (client.getVarbitValue(duck.getVarbit()) != 0 || ticks > duckUntil
			|| (ticks - duckAt > DUCK_GONE && isCarried(Chart.DUCK_TOOL))))
		{
			duck = null;
		}
		boolean carried = isCarried(Chart.FULL_STATION) || isCarried(Chart.EMPTY_STATION);
		if (troll != null)
		{
			if (!carried && stock.hasSeen(NaspPlugin.BAG))
			{
				troll = null;
				reading = null;
				configManager.unsetRSProfileConfiguration(NaspConfig.GROUP, TROLL);
			}
			return;
		}
		WorldPoint here = where();
		if (here == null || !carried)
		{
			return;
		}
		// After a restart, the one that was saved.
		Integer saved = configManager.getRSProfileConfiguration(NaspConfig.GROUP, TROLL, Integer.class);
		troll = saved == null ? started(Chart::isWeather, here) : Chart.all().stream().filter(c -> c.isWeather() && c.getVarbit() == saved).findFirst().orElse(null);
		if (troll != null)
		{
			reading = troll.next();
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, TROLL, troll.getVarbit());
		}
	}

	private void readCargo()
	{
		Map<Integer, Set<Port>> found = new HashMap<>();
		held().forEach(d -> found.computeIfAbsent(d.getTask().getItem(), i -> EnumSet.noneOf(Port.class)).add(d.getTask().getTo()));
		cargo = found;
		WorldPoint here = where();
		Port port = here == null ? null : portHere(here);
		unload = held().stream().filter(d -> d.isAboard() && d.getTask().getTo() == port).map(d -> d.getTask().getItem()).collect(Collectors.toSet());
	}

	/** What a spot takes that the player doesn't have on them. */
	private List<Supply> missing(Chart chart)
	{
		if (chart.getTools().isEmpty() || !stock.hasSeen(NaspPlugin.BAG) || hasBottle(chart))
		{
			return List.of();
		}
		if (chart.getBottle() != null && isBanked(chart.getBottle()))
		{
			// The crate won't give another one.
			return List.of(chart.getBottle());
		}
		Set<Integer> carried = stock.total(NaspPlugin.BAG, NaspPlugin.WORN).keySet();
		if (chart.isDive() && carried.contains(Chart.MEDALLION.getItemId()))
		{
			return List.of();
		}
		List<Supply> missing = chart.getTools().stream().filter(t -> !carried.contains(t.getItemId())).collect(Collectors.toList());
		return chart.isDive() && !missing.isEmpty() && isBanked(Chart.MEDALLION) ? List.of(Chart.MEDALLION) : missing;
	}

	private boolean isBanked(Chart chart)
	{
		return missing(chart).stream().anyMatch(this::isBanked);
	}

	private boolean isBanked(Supply tool)
	{
		return stock.total(NaspPlugin.BANK).containsKey(tool.getItemId());
	}

	private List<Stop> deliveries(WorldPoint here)
	{
		List<Delivery> held = held();
		Port port = portHere(here);
		boolean room = CourierPlanner.slots(level()) > usedSlots();
		// Only once ashore, so passing a port on the way somewhere doesn't mean stopping there.
		// Handing in comes first too, since that makes room for more.
		if (room && !isFinishing() && !carrying && !isUnloading(port) && !isAboard() && port != null && port.hasBoard() && port != looked)
		{
			return List.of(board(port));
		}
		if (held.isEmpty())
		{
			Port best = planner.bestBoard(level(), here.getX(), here.getY());
			if (best == null)
			{
				return List.of();
			}
			// The boat has to be at the board too, or there's nothing to put the crates on.
			Stop board = board(best);
			board.sail = best != port && boats().stream().noneMatch(b -> b.getDock() != null && isAt(b.getDock(), best));
			return List.of(board);
		}
		Map<Port, List<String>> ports = new LinkedHashMap<>();
		for (Delivery delivery : held)
		{
			String crates = Format.count(delivery.getLeft(), "crate") + ": " + delivery.getTask().getName();
			ports.computeIfAbsent(delivery.getNextPort(), p -> new ArrayList<>())
				.add(delivery.isFetched() ? "Hand in " + crates : "Fetch " + crates + ". Then put it in your cargo hold.");
		}
		return ports.entrySet().stream().map(e ->
		{
			Stop stop = new Stop(e.getKey().getLabel(), e.getValue(), e.getKey().getX(), e.getKey().getY(), e.getKey().getLedger());
			boolean fetching = held.stream().anyMatch(d -> !d.isFetched() && d.getNextPort() == e.getKey());
			// Crates go through the cargo hold, one at a time: on the boat after fetching one, and to get one to hand in.
			if (fetching && !carrying && !hands().isEmpty())
			{
				stop.todo.add(0, hands().trim());
			}
			stop.sail = e.getKey() != port || (carrying ? isStowing() : !fetching);
			return stop;
		}).collect(Collectors.toList());
	}

	private static boolean isAt(Dock dock, Port port)
	{
		return Math.abs(dock.getX() - port.getX()) <= AT_STOP && Math.abs(dock.getY() - port.getY()) <= AT_STOP;
	}

	private static Stop board(Port port)
	{
		return new Stop(port.getLabel() + " notice board", List.of("Open the board. The best tasks to take are outlined."), port.getX(), port.getY(), port.getBoard());
	}

	private List<Delivery> held()
	{
		List<Delivery> held = new ArrayList<>();
		for (int[] slot : SLOTS)
		{
			Courier task = byId.get(client.getVarbitValue(slot[0]));
			Delivery delivery = task == null ? null : new Delivery(task, client.getVarbitValue(slot[1]), client.getVarbitValue(slot[2]));
			if (delivery != null && delivery.getLeft() > 0)
			{
				held.add(delivery);
			}
		}
		return held;
	}

	/** Bounties take up a slot too. */
	private int usedSlots()
	{
		return (int) Arrays.stream(SLOTS).filter(s -> client.getVarbitValue(s[0]) != 0).count();
	}

	/** Works out what to take from the notice board that's open. */
	private void readBoard()
	{
		Widget board = client.getWidget(InterfaceID.PortTaskBoard.CONTAINER);
		Widget[] notes = board == null || board.isHidden() ? null : board.getDynamicChildren();
		if (notes == null)
		{
			offers = Map.of();
			picks = Set.of();
			boardRead = "";
			return;
		}
		Map<Integer, Courier> found = new HashMap<>();
		Map<Integer, Bounty> prey = new HashMap<>();
		for (Widget note : notes)
		{
			int row = rowOf(note);
			bounties.stream().filter(b -> b.getRow() == row).findFirst().ifPresent(b -> prey.put(row, b));
			couriers.stream().filter(c -> c.getRow() == row).findFirst().ifPresent(c -> found.put(row, c));
		}
		WorldPoint here = where();
		if ((found.isEmpty() && prey.isEmpty()) || here == null)
		{
			return;
		}
		Port port = closestPort(here);
		looked = port;
		String now = found.keySet() + "|" + usedSlots();
		if (now.equals(boardRead))
		{
			return;
		}
		boardRead = now;
		int level = level();
		List<Delivery> held = held();
		Set<Integer> heldRows = held.stream().map(d -> d.getTask().getRow()).collect(Collectors.toSet());
		List<Courier> open = found.values().stream().filter(c -> c.getLevel() <= level && isOpen(c) && !heldRows.contains(c.getRow())).collect(Collectors.toList());
		picks = planner.pick(open, held, CourierPlanner.slots(level) - usedSlots(), port).stream().map(Courier::getRow).collect(Collectors.toSet());
		if (config.sailBounties() && usedSlots() < CourierPlanner.slots(level))
		{
			Boat boat = bestFor(Method.BOUNTIES);
			int[] parts = boat == null ? null : parts(boat);
			prey.values().stream().filter(b -> parts != null && parts[Refit.Part.CANNON.ordinal()] != 0 && b.getLevel() <= level && !hunts.containsKey(b) && !Place.grounds(b.getAlive(), parts).isEmpty())
				.max(Comparator.comparingInt(Bounty::getXp)).ifPresent(b -> picks = Stream.concat(picks.stream(), Stream.of(b.getRow())).collect(Collectors.toSet()));
		}
		Map<Integer, Integer> xp = new HashMap<>();
		found.forEach((row, task) -> xp.put(row, task.getXp()));
		prey.forEach((row, bounty) -> xp.put(row, bounty.getXp()));
		offers = xp;
	}

	/** The table row a note on the board is for, or -1. */
	static int rowOf(Widget note)
	{
		Object[] action = note == null ? null : note.getOnOpListener();
		return action != null && action.length > 3 && action[3] instanceof Integer ? (Integer) action[3] : -1;
	}

	private Set<Method> switchedOn()
	{
		Set<Method> on = EnumSet.noneOf(Method.class);
		if (config.sailCharting())
		{
			on.add(Method.CHARTING);
		}
		if (config.sailCouriers())
		{
			on.add(Method.COURIERS);
		}
		if (config.sailTrials())
		{
			on.addAll(EnumSet.of(Method.TEMPOR, Method.JUBBLY, Method.GWENITH));
		}
		if (config.sailSalvaging())
		{
			on.add(Method.SALVAGING);
		}
		if (config.sailTrawling())
		{
			on.add(Method.TRAWLING);
		}
		if (config.sailBounties())
		{
			on.add(Method.BOUNTIES);
		}
		return on;
	}

	private int rank(Method trial)
	{
		int first = trial == Method.TEMPOR ? VarbitID.SAILING_BT_TEMPOR_TANTRUM_SWORDFISH_FIRST : trial == Method.JUBBLY ? VarbitID.SAILING_BT_JUBBLY_JIVE_SWORDFISH_FIRST
			: VarbitID.SAILING_BT_GWENITH_GLIDE_SWORDFISH_FIRST;
		int rank = 0;
		while (rank < 3 && client.getVarbitValue(first + rank) != 0)
		{
			rank++;
		}
		return rank;
	}

	/** What the best raft, skiff and sloop have, in the order of {@link Refit.Part}, or null without one. */
	private int[][] parts()
	{
		int[][] best = new int[Boat.SLOOP + 1][];
		for (int type = 0; type < best.length; type++)
		{
			Boat boat = best(type);
			int[] parts = boat == null ? null : parts(boat);
			if (parts != null && !chartsLeft.isEmpty())
			{
				// The ale it's for takes having charted everything, so until then there's nothing missing.
				parts[Refit.Part.KEG.ordinal()] = 1;
			}
			best[type] = parts;
		}
		return best;
	}

	/** The one of this kind with the most on it, or null. */
	private Boat best(int type)
	{
		return boats().stream().filter(b -> b.getType() == type).max(Comparator.comparingInt(b -> Arrays.stream(parts(b)).sum())).orElse(null);
	}

	/** What one boat has, in the order of {@link Refit.Part}. */
	private int[] parts(Boat boat)
	{
		int offset = (boat.getSlot() - 1) * NEXT_BOAT;
		int[] parts = fittings.read(boat.getSlot());
		parts[Refit.Part.BOAT.ordinal()] = boat.getType();
		parts[Refit.Part.HULL.ordinal()] = client.getVarbitValue(VarbitID.SAILING_BOAT_1_HULL + offset);
		parts[Refit.Part.SAILS.ordinal()] = client.getVarbitValue(VarbitID.SAILING_BOAT_1_SAIL + offset);
		parts[Refit.Part.HELM.ordinal()] = client.getVarbitValue(VarbitID.SAILING_BOAT_1_STEERING + offset);
		parts[Refit.Part.KEEL.ordinal()] = client.getVarbitValue(VarbitID.SAILING_BOAT_1_KEEL + offset);
		parts[Refit.Part.FOCUS.ordinal()] = boat.isSummonable() ? 1 : 0;
		return parts;
	}

	/** The next crewmate the player can hire, or null. */
	private Crewmate nextCrew(int level)
	{
		return Crewmate.all().stream().filter(c -> c.getLevel() <= level && client.getVarbitValue(c.getHired()) == 0
			&& (c.getQuest() == null || c.getQuest().getState(client) == QuestState.FINISHED)).findFirst().orElse(null);
	}

	/** Reads everything on the client thread, then works out the road off it. */
	void refresh()
	{
		int level = level();
		int xp = client.getSkillExperience(Skill.SAILING);
		if (xp <= 0 && level <= 0)
		{
			return;
		}
		lastXp = lastXp < 0 ? xp : lastXp;
		readDocks();
		readCharts();
		int goal = config.sailingGoal();
		int raw = client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_BASESPEED);
		double now = raw > 0 && raw <= SPEED_UNIT * 8 ? raw / SPEED_UNIT : speed;
		if (now != speed)
		{
			speed = now;
			replan();
		}

		Set<Method> on = switchedOn();
		Map<Method, Integer> ranks = new EnumMap<>(Method.class);
		Map<Method, Double> actual = new EnumMap<>(Method.class);
		Set<Method> closed = EnumSet.noneOf(Method.class);
		for (Method method : Method.values())
		{
			ranks.put(method, method.isTrial() ? rank(method) : 0);
			actual.put(method, meters.containsKey(method) ? meters.get(method).getRate() : 0);
			if (method.getQuest() != null && level >= method.getLevel() && method.getQuest().getState(client) != QuestState.FINISHED)
			{
				closed.add(method);
			}
		}
		if (client.getRealSkillLevel(Skill.FISHING) < Shoal.FISHING)
		{
			closed.add(Method.TRAWLING);
		}

		SailingView next = new SailingView();
		next.level = level;
		next.goal = goal;
		next.progress = Math.min(1, xp / (double) Experience.getXpForLevel(goal));
		next.xpLeft = Math.max(0, Experience.getXpForLevel(goal) - xp);
		next.on.addAll(on);
		next.guiding = guiding;
		next.racing = isRacing();
		next.todo = todo;
		next.errand = errand;
		next.crew = nextCrew(level);
		next.untilNew = TASKS_TO_NEW - client.getVarbitValue(VarbitID.PORT_TASKS_COMPLETED_TODAY) % TASKS_TO_NEW;
		next.boats = new LinkedHashMap<>();
		boats().forEach(b -> next.boats.put(b.getSlot() + ". " + b.getKind(), b.isCapsized() ? "capsized" : b.getDock() == null ? "at sea" : b.getDock().getName()));
		next.boatless = isBoatless();
		next.clicks = config.leftClickTeleports() && config.sailClicks();
		next.quests = Arrays.stream(SeaQuest.values()).filter(q -> q.getLevel() <= level && q.getQuest().getState(client) != QuestState.FINISHED).collect(Collectors.toList());
		boolean holding = on.contains(Method.COURIERS) && !held().isEmpty();
		boolean hunting = isHunting();
		next.stop = stop;
		WorldPoint here = where();
		next.arrived = stop != null && distance(here, stop.x, stop.y) <= AT_STOP;
		if (way != null)
		{
			next.travel = way.travel.subList(Math.min(hopsDone, way.travel.size()), way.travel.size()).stream().map(h -> h.label).collect(Collectors.toList());
			next.next = hopsDone < way.travel.size() ? way.travel.get(hopsDone) : null;
			next.pathFound = way.found;
		}
		next.health = health.isHurt() ? health.getLabel() : null;
		List<Chart> charts = chartsLeft;
		CourierPlanner mine = planner;
		int[][] boats = parts();
		int construction = client.getRealSkillLevel(Skill.CONSTRUCTION);
		double fast = boats[Boat.SKIFF] == null ? speed : Math.max(speed, Refit.speed(boats[Boat.SKIFF]));
		int number = ++request;
		executor.submit(() ->
		{
			ToDoubleBiFunction<Method, Integer> expected = (m, l) -> closed.contains(m) ? 0 : m == Method.COURIERS ? mine.bestRate(l) : m.rate(l, ranks.get(m));
			// The usual rates are for the usual boat. Someone faster or slower than expected stays that way as the level goes up.
			Map<Method, Double> skill = new EnumMap<>(Method.class);
			for (Method method : Method.values())
			{
				double usual = Refit.rate(method, level, expected.applyAsDouble(method, level), boats, fast);
				skill.put(method, actual.get(method) > 0 && usual > 0 ? actual.get(method) / usual : 1);
			}
			// What's fastest goes by the usual rates, so one bad hour doesn't change the plan. How long it takes goes by the real ones.
			BiFunction<int[][], IntPredicate, Voyage> plan = (with, when) -> new Voyage(xp, goal, on, expected,
				(m, l) -> Refit.rate(m, l, expected.applyAsDouble(m, l), when.test(l) ? with : boats, fast) * skill.get(m), charts);
			next.road = plan.apply(boats, l -> true);
			ToDoubleFunction<Refit> saves = r -> next.road.getHours() - plan.apply(r.fit(boats), l -> l >= r.getSailing() && l < r.getUntil(construction)).getHours();
			Set<Method> open = EnumSet.copyOf(on);
			open.removeAll(closed);
			next.refit = Refit.next(boats, level, construction, goal, open, next.road.getHours(), saves);
			next.saves = next.refit == null ? 0 : saves.applyAsDouble(next.refit);
			Method fastest = next.road.getLegs().isEmpty() ? null : next.road.getLegs().get(0).getMethod();
			next.finishing = holding && fastest != Method.COURIERS;
			next.method = next.finishing ? Method.COURIERS : hunting ? Method.BOUNTIES : fastest;
			next.suggested = next.method == null ? 0 : expected.applyAsDouble(next.method, level);
			next.actual = next.method == null ? 0 : actual.get(next.method);
			describe(next, expected, charts);
			clientThread.invokeLater(() ->
			{
				if (number == request)
				{
					price(next);
					if (view != null && view.level < next.level)
					{
						next.ready.stream().filter(r -> r.getSailing() > view.level && next.prices.get(next.ready.indexOf(r)) == 0).findFirst().ifPresent(r -> news = r.getName().toLowerCase(Locale.ENGLISH));
					}
					road = next.road;
					view = next;
					changed.run();
				}
			});
		});
	}

	/** How much of what the next part takes the player has, and what the rest costs. */
	private void price(SailingView next)
	{
		next.construction = client.getRealSkillLevel(Skill.CONSTRUCTION);
		if (next.refit != null && !next.refit.isBoat())
		{
			next.boat = best(next.refit.getBoat(parts(), next.on));
		}
		readyUp(next);
		if (next.refit == null)
		{
			return;
		}
		Map<Integer, Integer> owned = stock.total();
		next.have = new LinkedHashMap<>();
		for (Supply material : next.refit.getMaterials())
		{
			int have = Math.min(material.getQuantity(), owned.getOrDefault(material.getItemId(), 0));
			next.have.put(material, have);
			next.cost += client.getVarbitValue(VarbitID.IRONMAN) != 0 ? 0 : (long) (material.getQuantity() - have) * itemManager.getItemPrice(material.getItemId());
		}
		next.planless = next.refit.getFound() > 0 && client.getVarbitValue(next.refit.getFound()) == 0;
		next.blocker = errands.getBlocker(next.refit);
	}

	/** What else could be built on the same boat in one go, and what that costs on top of what the player has. */
	private void readyUp(SailingView next)
	{
		int[][] boats = parts();
		next.readyBoat = next.boat != null ? next.boat : boats().stream().max(Comparator.comparingInt(Boat::getType)).map(b -> best(b.getType())).orElse(null);
		if (next.readyBoat == null)
		{
			return;
		}
		int type = next.readyBoat.getType();
		next.ready = open(Refit.ready(boats, type, next.level, next.construction, next.goal, next.on));
		next.later = open(Refit.later(boats, type, next.level, next.construction, next.goal, next.on, next.ready));
		Map<Integer, Integer> spare = new HashMap<>(stock.total());
		next.prices = prices(next.ready, spare);
		next.laterPrices = prices(next.later, spare);
	}

	/** The ones that don't wait for plans or something that can't be bought. */
	private List<Refit> open(List<Refit> parts)
	{
		return parts.stream().filter(r -> (r.getFound() == 0 || client.getVarbitValue(r.getFound()) != 0) && errands.getBlocker(r) == null).collect(Collectors.toList());
	}

	/** What each of these costs on top of what the player has. @param spare what they have, which each of them uses some of */
	private List<Long> prices(List<Refit> parts, Map<Integer, Integer> spare)
	{
		List<Long> prices = new ArrayList<>();
		for (Refit refit : parts)
		{
			long price = 0;
			for (Supply material : refit.getMaterials())
			{
				int have = Math.min(material.getQuantity(), spare.getOrDefault(material.getItemId(), 0));
				spare.merge(material.getItemId(), -have, Integer::sum);
				price += (long) (material.getQuantity() - have) * itemManager.getItemPrice(material.getItemId());
			}
			prices.add(price);
		}
		return prices;
	}

	private static void describe(SailingView view, ToDoubleBiFunction<Method, Integer> expected, List<Chart> charts)
	{
		for (Method method : Method.values())
		{
			if (view.level < method.getLevel())
			{
				view.locked.add(method);
				view.notes.put(method, "Opens at level " + method.getLevel());
				continue;
			}
			String rate = "About " + Format.xp(expected.applyAsDouble(method, view.level)) + " xp/h";
			if (method == Method.CHARTING)
			{
				long open = charts.stream().filter(c -> c.isOpen(view.level)).count();
				rate = open == 0 ? "All done for your level" : rate + ", " + open + " left";
			}
			if (method == Method.BOUNTIES)
			{
				rate = "Takes you hunting for bounties you've taken";
			}
			if (method == Method.TRAWLING && expected.applyAsDouble(method, view.level) == 0)
			{
				rate = "Takes " + Shoal.FISHING + " Fishing";
			}
			view.notes.put(method, rate);
		}
	}
}
