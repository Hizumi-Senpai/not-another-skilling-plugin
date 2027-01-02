package com.keida.nasp;

import com.keida.nasp.core.Account;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.SpendStyle;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.Spells;
import com.keida.nasp.farming.Teleport;
import com.keida.nasp.making.Boost;
import com.keida.nasp.making.Craft;
import com.keida.nasp.making.MakePlan;
import com.keida.nasp.making.Recipe;
import com.keida.nasp.making.Room;
import com.keida.nasp.making.Upgrade;
import com.keida.nasp.sailing.RateMeter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.LongFunction;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.runelite.api.Client;
import net.runelite.api.Experience;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.TileObject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.Text;

/** Takes the player through making things: buy what's missing, take out an inventory, go to where it's done, and back again. */
class MakeGuide
{
	private static final int NEAR = 12;
	private static final String TO_WEAR = " to wear";
	/** How far to look for furniture from where the player stands in their house. */
	private static final int HOUSE_TILES = 30;
	private static final int DADDYS_HOME_LEVEL = 8;
	private static final int REPLAN_TICKS = 10;
	/** Ticks a new room can take to show up. The coins for it are gone before that. */
	private static final int SETTLING = 5;
	/** What's usual for building something for training and taking it out, in ticks, and what's too long to be that. */
	private static final double USUAL_PACE = 6;
	private static final int SLOWEST = 20;
	/** How much longer than usual a servant can take to get here. */
	private static final int LATE = 10;
	/** Where a bed can go, and every kind of bed, by their numbers. */
	private static final String BED_SPACE = "15260";
	private static final Set<String> BEDS = IntStream.rangeClosed(13148, 13154).mapToObj(Integer::toString).collect(Collectors.toUnmodifiableSet());
	private static final int DEFAULT_GOAL = 99;
	/** To fill a watering can with. */
	private static final Supply WATER = new Supply(ItemID.BUCKET_WATER, "Bucket of water", 1);
	/** The Farming level for planting one. */
	private static final int SPIRIT_TREE_LEVEL = 83;
	private static final String SAVED = "making";
	private static final String PORTAL = "Portal";
	/** What the player wants in their house, and what's there already, by account. */
	private static final String WISHES = "houseWishes";
	static final String BUILT = "houseBuilt";
	/** What the player has paid for in their nexus. */
	static final String IN_NEXUS = "nexusTeleports";
	private static final String HIRED = "servantHired";
	/** Whether the player has put coins in the bag that pays the servant, as far as we know, and how many fit. */
	private static final String FILLED = "servantBagFilled";
	private static final int BAG_FITS = 3_000_000;
	/** How long to say that something is done. */
	private static final int DONE_TICKS = 25;
	private static final String BOOSTS = "houseBoosts";
	/** One of the choices while a new room is placed. */
	private static final String TURNING = "Rotate clockwise";
	private static final String ROOMS = "roomsAtHome";
	/** A room to train in is only worth it for who has this many times what it costs. */
	private static final int SPARE = 4;
	/** And a servant for who has this many levels to go with one. */
	private static final int WORTH_HIRING = 5;

	private final Client client;
	private final ConfigManager configManager;
	private final ItemManager itemManager;
	private final NaspConfig config;
	private final BankTab bankTab;
	private final Stock stock;
	private final BiConsumer<Craft, MakeView> show;
	private final WayFinder wayFinder;
	/** What the player can cast in place of a tab. */
	private final Supplier<Spells> spells;
	private final Contracts contracts;
	/** How farm runs can pay for something, in words, by how much it is. */
	private final LongFunction<String> earning;
	private final Map<Craft, RateMeter> meters = new HashMap<>();
	/** What the player is being shown, or null. */
	private Craft on;
	private MakeView view;
	/** What's being built for the house right now, or null. */
	private Upgrade building;
	private Packing packing;
	private WayFinder.Way way;
	private int hopsDone;
	private String asked = "";
	private boolean drawn;
	private TileObject station;
	private NPC person;
	private int ticks;
	private int looked = SETTLING;
	/** How many ticks in a row something in the house hasn't been there. */
	private int gone;
	/** Whether the servant has asked for their pay and hasn't had it yet. */
	private boolean owing;
	/** What the player last asked to remove, by number, and whether that's something they want to keep. */
	private int removing;
	private boolean keeping;
	/** What was just built for the house, and when. */
	private String done;
	private int doneAt;
	/** Counts ticks, with when the servant was last there to be asked, and when something was last built with enough left for another. 0 for never. */
	private int clock;
	private int servantAt;
	/** How many planks the servant was sent for and hasn't handed over yet. */
	private int ordered;
	private int builtAt;
	/** How many ticks the player takes to build something and take it out again. */
	private double pace = USUAL_PACE;
	/** What in the kitchen to go to for the tea, or null. */
	private String brewing;
	/** What can be built for the house now and paid for, for one trip, and then only what fits. */
	private List<Upgrade> trip = List.of();
	/** The stock, bank and place the page was last worked out for, in one number. */
	private int seen;
	private int lastXp;
	/** What's in the inventory and can be used, so without notes, and how many slots are free. */
	private Map<Integer, Integer> carried = Map.of();
	private int empty = Packing.INVENTORY;
	private boolean hasCape;

	MakeGuide(Client client, ConfigManager configManager, ItemManager itemManager, NaspConfig config, BankTab bankTab, Stock stock, EventBus eventBus, BiConsumer<Craft, MakeView> show, LongFunction<String> earning, Supplier<Spells> spells)
	{
		this.spells = spells;
		this.earning = earning;
		contracts = new Contracts(client, configManager);
		this.client = client;
		this.configManager = configManager;
		this.itemManager = itemManager;
		this.config = config;
		this.bankTab = bankTab;
		this.stock = stock;
		this.show = show;
		wayFinder = new WayFinder("making", eventBus::post, w ->
		{
			way = w;
			hopsDone = 0;
			// So the line shows right away.
			ticks = 0;
		});
	}

	boolean isGuiding()
	{
		return on != null;
	}

	/** The page being followed, or null. */
	MakeView getView()
	{
		return on == null ? null : view;
	}

	Packing getPacking()
	{
		return packing;
	}

	boolean isFetching()
	{
		return view != null && view.step == MakeView.Step.TAKE;
	}

	/** Whether it's time to go to the Grand Exchange. */
	boolean isBuying()
	{
		return on != null && view != null && view.step == MakeView.Step.BUY && !view.ironman;
	}

	/** Whether the player has what it takes and is where it's made. */
	boolean isMaking()
	{
		return on != null && view != null && view.step == MakeView.Step.MAKE && view.now() != null;
	}

	/** Whether the player is building in their house, whatever it is. */
	boolean isBuilding()
	{
		return on == Craft.CONSTRUCTION && client.getVarbitValue(VarbitID.POH_BUILDING_MODE) != 0;
	}

	/** The way the player is going, or null when they're there. */
	WayFinder.Way getWay()
	{
		return on == null || view == null || view.here ? null : way;
	}

	/** What to click once there, or null. */
	TileObject getStation()
	{
		return station;
	}

	/** Who to talk to once there, or null. */
	NPC getPerson()
	{
		return person;
	}

	void onChat(String message)
	{
		contracts.onChat(message);
	}

	/** Which option to pick in a conversation or a question, going by what's being done now. */
	Set<Integer> answer(List<String> options)
	{
		Recipe recipe = view.now().recipe;
		if (recipe.isContract())
		{
			return mentions(options, Contracts.getTier(recipe).replaceFirst("\\w+ ", "") + " contract");
		}
		if (recipe.isHiring())
		{
			return mentions(options, servant() == null ? "hired" : "dismiss my servant");
		}
		int build = options.indexOf(buildingAnswer(options, recipe.isForHouse()));
		if (build > 0)
		{
			return Set.of(build);
		}
		if (isRemoving(options))
		{
			return keeping ? disagree(options) : isInTheWay(removing) ? DestinationOverlay.agree(options) : Set.of();
		}
		Supply planks = recipe.getInputs().get(0);
		return view.fetching ? Servant.answer(options, planks.getItemId(), toAskFor(planks)) : Set.of();
	}

	private static Set<Integer> mentions(List<String> options, String words)
	{
		return IntStream.range(0, options.size()).filter(i -> options.get(i).toLowerCase(Locale.ENGLISH).contains(words)).limit(1).boxed().collect(Collectors.toSet());
	}

	/** What to answer while placing a room, or when the game asks whether to upgrade or remove something. What's for the house is built on top of the last one, and what's for training goes. */
	static String buildingAnswer(List<String> options, boolean forHouse)
	{
		return options.stream().anyMatch(o -> o.contains(TURNING)) ? "Build" : !options.contains("Upgrade") ? "" : forHouse ? "Upgrade" : "Remove";
	}

	private static boolean isRemoving(List<String> options)
	{
		return !options.isEmpty() && options.get(0).contains("Really remove it");
	}

	private static Set<Integer> disagree(List<String> options)
	{
		return IntStream.range(1, options.size()).filter(i -> Text.removeTags(options.get(i)).trim().startsWith("No")).limit(1).boxed().collect(Collectors.toSet());
	}

	/** Whether something has to go to build what's next, which for training is the last one. */
	private boolean isInTheWay(int object)
	{
		Recipe recipe = view.now().recipe;
		return recipe.getOthers().contains(object) || !recipe.isForHouse() && recipe.getSpots().contains(object);
	}

	/** Call when the player asks to remove something. @param object its number @param name what it's called */
	void onRemove(int object, String name)
	{
		removing = object;
		keeping = on != null && view != null && view.now() != null && !isInTheWay(object)
			&& (BEDS.contains(Integer.toString(object)) || !Upgrade.builtIn(Set.of(name.toLowerCase(Locale.ENGLISH), Integer.toString(object))).isEmpty());
	}

	/** Something to know right now about what's in the house, or null. */
	String getNotice()
	{
		return keeping && isRemoving(optionsOf(client.getWidget(InterfaceID.Chatmenu.OPTIONS))) ? "Keep this one! It's for your house"
			: done != null && clock - doneAt < DONE_TICKS ? done + " is done. Leave it there" : null;
	}

	/** What to click in the inventory now. Building goes by the spot and a menu, so for that it's only what goes before it: a cup of tea, or water for the can. */
	Set<Integer> getUse()
	{
		Recipe recipe = view.now().recipe;
		if (recipe.getCraft() != Craft.CONSTRUCTION)
		{
			return recipe.getInputs().stream().map(Supply::getItemId).collect(Collectors.toSet());
		}
		String early = Scenery.isAtHome(client) && !isTooSoon(missingRoom(recipe)) ? early(recipe) : "";
		return early.startsWith("Use a bucket") ? Set.of(ItemID.BUCKET_WATER, ItemID.WATERING_CAN_0) : Tea.use(early);
	}

	/** The word to put on that, or null. Most crafts go by the station, so clicking what's in the inventory isn't the point. */
	String getWord()
	{
		Recipe recipe = view.now().recipe;
		return recipe.getCraft() != Craft.CONSTRUCTION ? null : Tea.isReady(early(recipe)) ? "Drink" : "Use";
	}

	/** What to do with it, in a few words. */
	String getSign()
	{
		Recipe recipe = view.now().recipe;
		if (recipe.isContract())
		{
			return contracts.getSign();
		}
		if (view.filling)
		{
			return "Put your coins in here";
		}
		if (station == null)
		{
			return recipe.isHiring() ? servant() == null ? "Hire him" : "Let your servant go here" : owing ? "Pay him" : "Ask for planks";
		}
		int id = station.getId();
		ObjectComposition shape = recipe.getCraft().isAtHome() ? client.getObjectDefinition(id) : null;
		String name = shape == null || shape.getName() == null ? "" : shape.getName();
		if (recipe.isTeleport() && recipe.getSpots().contains(id))
		{
			return "Pick Configuration";
		}
		if (brewing != null)
		{
			return "Your " + brewing;
		}
		if (recipe.getOthers().contains(id))
		{
			return "Remove the " + name.toLowerCase(Locale.ENGLISH) + " first";
		}
		if (Room.DOORS.contains(id))
		{
			return "Add " + Room.of(recipe.getRoom()).getWithArticle() + " here";
		}
		if (name.equals(PORTAL))
		{
			return recipe.getRoom() != null ? "Enter in building mode" : "Enter your house";
		}
		if (recipe.getRoom() == null)
		{
			return recipe.getName();
		}
		boolean open = name.endsWith(" space") || recipe.isForHouse() && !recipe.getRoom().equals(Room.KITCHEN.getLabel());
		return open ? "Build: " + recipe.getName() : "Remove the " + recipe.getName().toLowerCase(Locale.ENGLISH);
	}

	Hop getNextHop()
	{
		return on == null || view == null || view.here || view.travel.isEmpty() ? null : view.travel.get(0);
	}

	/** @param carried what's in the inventory, without notes @param empty how many slots are free */
	void setCarried(Map<Integer, Integer> carried, int empty)
	{
		// So that the next step shows right away.
		ticks = carried.equals(this.carried) ? ticks : 0;
		// It takes a few ticks until what was just built is there, and what it took is gone before that.
		looked = building != null && !building.isTeleport() && Scenery.isAtHome(client) && hasAll(this.carried) && !hasAll(carried) ? 0 : looked;
		int paid = this.carried.getOrDefault(ItemID.COINS, 0) - carried.getOrDefault(ItemID.COINS, 0);
		if (isFilling())
		{
			Map<Integer, Integer> spent = new HashMap<>(this.carried);
			carried.forEach((id, n) -> spent.merge(id, -n, Integer::sum));
			spent.values().removeIf(n -> n <= 0);
			// Some take all that another does and more, so what fits exactly comes first.
			addToNexus(view.wanted.stream().filter(u -> u.isTeleport() && view.canDo(u)).sorted(Comparator.comparing(u -> !isAllOf(u, spent))).filter(u -> take(u, spent)).collect(Collectors.toList()));
		}
		// Someone who wasn't paid doesn't bring anything either.
		if (paid > 0 && !owing && view != null && view.filling)
		{
			setFilled(true);
		}
		owing &= !Scenery.isAtHome(client) || Servant.paid(paid) == null && carried.keySet().stream().noneMatch(i -> Servant.isFetching(i) && carried.get(i) > this.carried.getOrDefault(i, 0));
		keepPace(carried);
		this.carried = carried;
		this.empty = empty;
		if (paid > 0 && isNear(Craft.SERVANTS_GUILD.x, Craft.SERVANTS_GUILD.y))
		{
			remember(Servant.paid(paid));
		}
	}

	/** Times how long it takes from one thing that's built for training to the next. */
	private void keepPace(Map<Integer, Integer> now)
	{
		Recipe recipe = on == Craft.CONSTRUCTION && view != null && view.now() != null ? view.now().recipe : null;
		if (recipe == null || recipe.getRoom() == null || recipe.isForHouse() || !Scenery.isAtHome(client))
		{
			builtAt = 0;
			ordered = 0;
			return;
		}
		Supply planks = recipe.getInputs().get(0);
		int left = now.getOrDefault(planks.getItemId(), 0);
		int used = carried.getOrDefault(planks.getItemId(), 0) - left;
		ordered = Math.max(0, ordered + Math.min(used, 0));
		if (used != planks.getQuantity())
		{
			return;
		}
		if (builtAt > 0 && clock - builtAt <= SLOWEST)
		{
			pace = (pace * 2 + clock - builtAt) / 3;
		}
		builtAt = left >= planks.getQuantity() ? clock : 0;
	}

	/** Whether the player's servant was sent off a moment ago. */
	private boolean isServantOut()
	{
		return servantAt > 0 && servant() != null && Scenery.isAtHome(client) && Servant.find(client) == null && clock - servantAt <= servant().getTrip() + LATE;
	}

	/** Whether the player is home to put teleports in their nexus. */
	private boolean isFilling()
	{
		return on != null && view != null && view.now() != null && view.now().recipe.isTeleport() && Scenery.isAtHome(client);
	}

	private static boolean isAllOf(Upgrade teleport, Map<Integer, Integer> runes)
	{
		return teleport.getMaterials().size() == runes.size() && teleport.getMaterials().stream().allMatch(m -> runes.getOrDefault(m.getItemId(), 0) == m.getQuantity());
	}

	/** Takes the runes for a teleport out of these, if they're all there. */
	private static boolean take(Upgrade teleport, Map<Integer, Integer> runes)
	{
		boolean enough = teleport.getMaterials().stream().allMatch(m -> runes.getOrDefault(m.getItemId(), 0) >= m.getQuantity());
		teleport.getMaterials().stream().filter(m -> enough).forEach(m -> runes.merge(m.getItemId(), -m.getQuantity(), Integer::sum));
		return enough;
	}

	private void addToNexus(List<Upgrade> teleports)
	{
		Set<String> there = new LinkedHashSet<>(read(configManager.getRSProfileConfiguration(NaspConfig.GROUP, IN_NEXUS)));
		if (there.addAll(teleports.stream().map(Upgrade::getName).collect(Collectors.toList())))
		{
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, IN_NEXUS, String.join(",", there));
			ticks = 0;
		}
	}

	/** Notices teleports that were in the nexus before, when the player opens its list: "1 : Varrock". */
	private void readNexus()
	{
		Widget list = client.getWidget(InterfaceID.TelenexusTeleport.TEXT1);
		Widget[] lines = list == null || list.isHidden() ? null : list.getDynamicChildren();
		if (lines != null)
		{
			Set<String> places = Arrays.stream(lines).filter(l -> l != null && l.getText() != null).map(l -> Text.removeTags(l.getText()).replaceFirst("^\\w+\\s*:\\s*", "")).collect(Collectors.toSet());
			addToNexus(Upgrade.teleports().stream().filter(t -> places.contains(t.getDestination())).collect(Collectors.toList()));
		}
	}

	/** Everything in the player's house that's been seen or paid for, by name. */
	private List<String> built()
	{
		return Stream.of(BUILT, IN_NEXUS).flatMap(k -> read(configManager.getRSProfileConfiguration(NaspConfig.GROUP, k)).stream()).collect(Collectors.toList());
	}

	/** Whether the player has the bag that pays the servant, and whether there should be coins in it. */
	private boolean hasPurse()
	{
		return Upgrade.left(Upgrade.PURSE, built()).isEmpty();
	}

	private boolean isFilled()
	{
		return hasPurse() && Boolean.parseBoolean(configManager.getRSProfileConfiguration(NaspConfig.GROUP, FILLED));
	}

	private void setFilled(boolean filled)
	{
		configManager.setRSProfileConfiguration(NaspConfig.GROUP, FILLED, filled);
		ticks = 0;
	}

	private Servant servant()
	{
		return Servant.hired(client, configManager.getRSProfileConfiguration(NaspConfig.GROUP, HIRED));
	}

	/** @param servant who works for the player now, or null for no news */
	private void remember(Servant servant)
	{
		if (servant != null && !servant.name().equals(configManager.getRSProfileConfiguration(NaspConfig.GROUP, HIRED)))
		{
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, HIRED, servant.name());
			refresh(Craft.CONSTRUCTION);
		}
	}

	private boolean hasAll(Map<Integer, Integer> bag)
	{
		return building.getMaterials().stream().allMatch(m -> bag.getOrDefault(m.getItemId(), 0) >= m.getQuantity());
	}

	/** Whether the player is making tea, to build something early. */
	boolean isBrewing()
	{
		return brewing != null;
	}

	/** What the player was making when something else came first, or null. */
	Craft getSaved()
	{
		String saved = configManager.getRSProfileConfiguration(NaspConfig.GROUP, SAVED);
		return Arrays.stream(Craft.values()).filter(c -> c.name().equals(saved)).findFirst().orElse(null);
	}

	void start(Craft craft)
	{
		on = craft;
		configManager.setRSProfileConfiguration(NaspConfig.GROUP, SAVED, craft.name());
		asked = "";
		lastXp = client.getSkillExperience(craft.getSkill());
		meters.computeIfAbsent(craft, c -> new RateMeter()).start(System.currentTimeMillis() / 1000);
		ticks = 0;
	}

	/** Stops until the player starts it again. */
	void stop()
	{
		configManager.unsetRSProfileConfiguration(NaspConfig.GROUP, SAVED);
		pause();
	}

	/** Makes way for something else. */
	void pause()
	{
		Craft was = on;
		on = null;
		clear();
		if (was != null && client.getLocalPlayer() != null)
		{
			refresh(was);
		}
	}

	private void clear()
	{
		packing = null;
		station = null;
		way = null;
		wayFinder.clear();
	}

	/** Asks for the way again. Call when Shortest Path may have forgotten it. */
	void askAgain()
	{
		asked = "";
	}

	/** Forgets what it knew about the player, for another account. */
	void reset()
	{
		pause();
		owing = false;
		hasCape = false;
		keeping = false;
		done = null;
		building = null;
		trip = List.of();
		carried = Map.of();
		empty = Packing.INVENTORY;
		pace = USUAL_PACE;
		servantAt = 0;
		ordered = 0;
		builtAt = 0;
		meters.clear();
	}

	void onMessage(PluginMessage message)
	{
		wayFinder.onMessage(message);
	}

	void setGoal(Craft craft, int goal)
	{
		configManager.setConfiguration(NaspConfig.GROUP, "goal" + craft.getLabel(), goal);
		refresh(craft);
	}

	void pick(Craft craft, String name)
	{
		configManager.setConfiguration(NaspConfig.GROUP, "make" + craft.getLabel(), name == null ? "" : name);
		refresh(craft);
	}

	/** What's missing for the whole way to the goal with a word that starts like this, while the player is being guided. */
	List<Integer> search(String typed)
	{
		return on == null || view == null ? List.of() : view.all.entrySet().stream().map(Map.Entry::getKey)
			.filter(s -> view.all.get(s) < s.getQuantity() && s.getItemId() != ItemID.COINS && view.prices.getOrDefault(s.getItemId(), 0L) > 0 && Packing.isFound(s.getName(), typed))
			.map(Supply::getItemId).collect(Collectors.toList());
	}

	/** Adds something to the player's house plans or takes it off, and aims for the level that takes. @param part one of {@link Upgrade#parts}, {@link MakePanel#ALL}, {@link MakePanel#SERVANT}, {@link MakePanel#CHEAP}, {@link MakePanel#FARMING}, a teleport or a {@link Boost} */
	void wish(String part, boolean on)
	{
		Boost boost = Arrays.stream(Boost.values()).filter(b -> b.name().equals(part)).findFirst().orElse(null);
		if (boost != null)
		{
			Set<Boost> boosts = boosts();
			boosts.removeIf(b -> b == boost || on && boost.isInsteadOf(b));
			boosts.addAll(on ? Set.of(boost) : Set.of());
			configManager.setConfiguration(NaspConfig.GROUP, BOOSTS, boosts.stream().map(Boost::name).collect(Collectors.joining(",")));
		}
		else
		{
			Set<String> wishes = new LinkedHashSet<>(read(configManager.getConfiguration(NaspConfig.GROUP, WISHES)));
			List<String> parts = part.equals(MakePanel.ALL) ? Upgrade.parts()
				: part.equals(MakePanel.FARMING) ? Upgrade.teleports().stream().filter(t -> t.isForFarming() && isOpen(t)).map(Upgrade::getPart).collect(Collectors.toList()) : List.of(part);
			wishes.removeIf(w -> parts.stream().anyMatch(p -> Upgrade.isFor(w, p)));
			wishes.addAll(on ? parts : List.of());
			configManager.setConfiguration(NaspConfig.GROUP, WISHES, String.join(",", wishes));
		}
		Set<Boost> boosts = boosts();
		// A butler, another route or a teleport doesn't change what it's for.
		int goal = boost == null && !part.equals(MakePanel.ALL) && Upgrade.parts().stream().noneMatch(p -> Upgrade.isFor(part, p)) ? 0 : wanted().stream().filter(u -> !Upgrade.isForServant(u.getPart())).mapToInt(u -> u.getLevel(boosts)).max().orElse(0);
		if (goal > 0)
		{
			configManager.setConfiguration(NaspConfig.GROUP, "goal" + Craft.CONSTRUCTION.getLabel(), goal);
		}
		refresh(Craft.CONSTRUCTION);
	}

	/** What the player builds things early with. Until they've picked, that's the crystal saw if they have one. */
	private Set<Boost> boosts()
	{
		String saved = configManager.getConfiguration(NaspConfig.GROUP, BOOSTS);
		return saved == null ? hasCrystalSaw() ? EnumSet.of(Boost.SAW) : EnumSet.noneOf(Boost.class)
			: Arrays.stream(Boost.values()).filter(b -> read(saved).contains(b.name())).collect(Collectors.toCollection(() -> EnumSet.noneOf(Boost.class)));
	}

	private boolean hasCrystalSaw()
	{
		return stock.total(NaspPlugin.BAG, NaspPlugin.BANK).containsKey(ItemID.EYEGLO_CRYSTAL_SAW);
	}

	/** A crystal saw does all that a plain one does, and a full watering can is one too. */
	private static void countTools(Map<Integer, Integer> items)
	{
		if (Upgrade.FILLED_CANS.stream().anyMatch(items::containsKey))
		{
			items.putIfAbsent(ItemID.WATERING_CAN_0, 1);
		}
		if (items.containsKey(ItemID.EYEGLO_CRYSTAL_SAW))
		{
			items.putIfAbsent(ItemID.POH_SAW, 1);
		}
	}

	private static List<String> read(String saved)
	{
		return saved == null || saved.isEmpty() ? List.of() : Arrays.asList(saved.split(","));
	}

	private boolean isWished(String wish)
	{
		return read(configManager.getConfiguration(NaspConfig.GROUP, WISHES)).contains(wish);
	}

	/** Everything that's still to be built of what the player wants. */
	private List<Upgrade> wanted()
	{
		List<String> built = built();
		List<Upgrade> wished = read(configManager.getConfiguration(NaspConfig.GROUP, WISHES)).stream().flatMap(p -> Upgrade.left(p, built).stream()).collect(Collectors.toList());
		List<Upgrade> wanted = wished.stream().filter(u -> !u.isTeleport()).collect(Collectors.toList());
		wished.stream().filter(Upgrade::isTeleport).limit(Math.max(0, fits(built, wanted) - inNexus(built))).forEach(wanted::add);
		if (isWished(MakePanel.SERVANT) && servant() == null)
		{
			wanted.addAll(Upgrade.left(Upgrade.BED, built));
		}
		// Without a bell there's no calling them, and they don't come on their own.
		wanted.addAll(isWished(MakePanel.SERVANT) || servant() != null ? Upgrade.left(Upgrade.BELL, built) : List.of());
		Set<Boost> dry = boosts();
		dry.remove(Boost.TEA);
		// Not for what can be built without it by now.
		if (boosts().contains(Boost.TEA) && wanted.stream().anyMatch(u -> u.getLevel(dry) > client.getRealSkillLevel(Skill.CONSTRUCTION)))
		{
			wanted.addAll(Upgrade.leftForTea(built, wanted.stream().mapToInt(u -> u.getLevel(Set.of())).max().orElse(0)));
		}
		return wanted;
	}

	/** How many teleports the player's nexus is going to have room for. */
	private static int fits(List<String> built, List<Upgrade> wanted)
	{
		return Upgrade.fits(Stream.concat(built.stream(), wanted.stream().map(Upgrade::getName)).collect(Collectors.toList()));
	}

	private static long inNexus(List<String> built)
	{
		return Upgrade.teleports().stream().filter(t -> built.contains(t.getName())).count();
	}

	/** Whether the player can cast what this takes. */
	private boolean isOpen(Upgrade teleport)
	{
		return client.getRealSkillLevel(Skill.MAGIC) >= teleport.getMagic() && (teleport.getQuest() == null || teleport.getQuest().getState(client) == QuestState.FINISHED);
	}

	/** Ticks off what's in the player's house already. Only in building mode, since that can't be anyone else's. */
	private void lookAround()
	{
		if (!Scenery.isAtHome(client) || client.getVarbitValue(VarbitID.POH_BUILDING_MODE) == 0 || isPlacing())
		{
			return;
		}
		remember(Servant.seen(client));
		Set<String> seen = Scenery.seen(client);
		List<String> before = read(configManager.getRSProfileConfiguration(NaspConfig.GROUP, BUILT));
		List<String> roomsBefore = read(configManager.getRSProfileConfiguration(NaspConfig.GROUP, ROOMS));
		int beds = seen.stream().noneMatch(BEDS::contains) ? 0 : Scenery.count(client, BEDS);
		int bedrooms = beds + (seen.contains(BED_SPACE) ? Scenery.count(client, Set.of(BED_SPACE)) : 0);
		IntStream.rangeClosed(1, beds).forEach(i -> seen.add("bed " + i));
		Stream.of(Room.BEDROOM, Room.SECOND_BEDROOM).limit(bedrooms).forEach(r -> seen.add(r.getLabel()));
		Set<String> built = new LinkedHashSet<>(Upgrade.builtIn(seen));
		Set<String> rooms = Arrays.stream(Room.values()).filter(r -> r.isIn(seen)).map(Room::getLabel).collect(Collectors.toCollection(LinkedHashSet::new));
		rooms.addAll(seen.contains(Upgrade.TREE_SPACE) ? Set.of(Upgrade.TREE_SPACE) : Set.of());
		// The house comes in bit by bit after it loads, so something is only gone once it has been for a while.
		gone = built.containsAll(before) && rooms.containsAll(roomsBefore) ? 0 : gone + 1;
		if (gone > 0 && gone < SETTLING)
		{
			built.addAll(before);
			rooms.addAll(roomsBefore);
		}
		if (configManager.getRSProfileConfiguration(NaspConfig.GROUP, ROOMS) == null || !built.equals(new HashSet<>(before)) || !rooms.equals(new HashSet<>(roomsBefore)))
		{
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, BUILT, String.join(",", built));
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, ROOMS, String.join(",", rooms));
			// Only what it was about, and not everything there is the first time.
			if (building != null && built.contains(building.getName()) && !before.contains(building.getName()))
			{
				done = building.getName();
				doneAt = clock;
			}
			looked = SETTLING;
			refresh(Craft.CONSTRUCTION);
		}
	}

	/** Whether the player is looking at where a new room goes. It looks like it's there already. */
	private boolean isPlacing()
	{
		return optionsOf(client.getWidget(InterfaceID.Chatmenu.OPTIONS)).stream().anyMatch(o -> o.contains(TURNING));
	}

	/** The room that has to be added for this first, or null. Until the house has been seen in building mode that's any but the parlour it came with, so the coins come along to be sure. */
	private Room missingRoom(Recipe recipe)
	{
		String rooms = configManager.getRSProfileConfiguration(NaspConfig.GROUP, ROOMS);
		Room room = Room.of(recipe.getRoom());
		if (room == Room.SUPERIOR_GARDEN && recipe.getSpots().contains(Integer.parseInt(Upgrade.TREE_SPACE)) && read(rooms).contains(room.getLabel()) && !read(rooms).contains(Upgrade.TREE_SPACE))
		{
			return Room.SECOND_GARDEN;
		}
		return room == null || rooms == null && room == Room.PARLOUR || read(rooms).contains(room.getLabel()) ? null : room;
	}

	/** Whether there's no starting on this now: the player is in their house already, without the coins for the room it takes. */
	private boolean isForLater(Room room)
	{
		return room != null && carried.getOrDefault(ItemID.COINS, 0) < room.getCost() && Scenery.isAtHome(client);
	}

	/** The fastest thing to build with what the player brought, in the rooms they have. Null if there's nothing. */
	private Recipe meanwhile(MakeView now)
	{
		Map<Integer, Integer> bag = new HashMap<>(carried);
		countTools(bag);
		return Recipe.of(now.craft).stream().filter(r -> r.getRoom() != null && !r.isContract() && !now.closed.containsKey(r.getName()) && missingRoom(r) == null && r.getLevel() <= now.level
			&& r.countFrom(bag) > 0 && r.getTools().stream().allMatch(t -> bag.containsKey(t.getItemId()))).max(Comparator.comparingDouble(Recipe::getRate)).orElse(null);
	}

	/** Each thing the player can have in their house, with what's next for it. What can be built first is on top, and what's done at the end. */
	private List<MakeView.Wish> house(MakeView now)
	{
		List<String> built = built();
		List<String> wishes = read(configManager.getConfiguration(NaspConfig.GROUP, WISHES));
		Comparator<String> byLevel = Comparator.comparingInt(p -> Upgrade.left(p, built).stream().mapToInt(u -> u.getLevel(now.boosts)).min().orElse(Integer.MAX_VALUE));
		return Upgrade.parts().stream().sorted(byLevel.thenComparingInt(p -> Upgrade.best(p).getLevel(now.boosts))).map(p ->
		{
			String wish = wishes.stream().filter(w -> Upgrade.isFor(w, p)).findFirst().orElse(null);
			List<Upgrade> left = Upgrade.left(wish == null ? p : wish, built);
			Upgrade best = Upgrade.best(wish == null ? p : wish);
			Upgrade next = left.isEmpty() ? null : left.get(0);
			boolean ready = next != null && now.level >= next.getLevel(now.boosts);
			long cost = left.stream().mapToLong(u -> u.cost(now.prices)).sum();
			String about = next == null ? "Built" : (ready ? "Ready: " + next.getName() : left.size() > 1 ? "Levels " + next.getLevel(now.boosts) + " to " + best.getLevel(now.boosts) : "Level " + best.getLevel(now.boosts))
				+ (best.getAlso().isEmpty() ? "" : ", takes " + best.getAlso()) + (now.ironman || cost == 0 ? "" : ", " + Format.gp(cost));
			MakeView.Wish row = new MakeView.Wish(p, best.getName(), best.getIcon(), wish != null, about, next == null || ready);
			if (wish != null)
			{
				int steps = Upgrade.steps(wish).size();
				row.less = left.size() > 1 ? Upgrade.stopAt(p, steps - 1) : null;
				row.more = Upgrade.stopAt(p, steps + 1);
			}
			return row;
		}).collect(Collectors.toList());
	}

	/** What can go in the nexus. Only for who has one or wants one. */
	private void nexus(MakeView now)
	{
		List<String> built = built();
		now.inNexus = inNexus(built);
		now.nexusFits = Upgrade.fits(built);
		if (fits(built, now.wanted) == 0)
		{
			return;
		}
		List<String> wishes = read(configManager.getConfiguration(NaspConfig.GROUP, WISHES));
		List<Upgrade> open = Upgrade.teleports().stream().filter(t -> built.contains(t.getName()) || isOpen(t)).collect(Collectors.toList());
		now.closedTeleports = Upgrade.teleports().size() - open.size();
		// Only what the player has the Magic level for, so the quest is all that's left.
		now.quests = Upgrade.teleports().stream().filter(t -> !open.contains(t) && client.getRealSkillLevel(Skill.MAGIC) >= t.getMagic())
			.collect(Collectors.groupingBy(t -> t.getQuest().getName(), LinkedHashMap::new, Collectors.mapping(Upgrade::getDestination, Collectors.joining(", "))));
		now.farming = open.stream().filter(Upgrade::isForFarming).allMatch(t -> built.contains(t.getName()) || wishes.contains(t.getPart()));
		now.teleports = open.stream().map(t ->
		{
			boolean there = built.contains(t.getName());
			boolean on = wishes.contains(t.getPart());
			long cost = t.cost(now.prices);
			return new MakeView.Wish(t.getPart(), t.getDestination(), t.getIcon(), on, there ? "In your nexus" : on && !now.wanted.contains(t) ? "Doesn't fit in the nexus you picked" : now.ironman || cost == 0 ? "Magic " + t.getMagic() : Format.gp(cost) + " in runes", there);
		}).collect(Collectors.toList());
	}

	/** Works a page out again, for when it's opened or something changed. */
	void refresh(Craft craft)
	{
		int xp = client.getSkillExperience(craft.getSkill());
		int level = Experience.getLevelForXp(xp);
		String goal = configManager.getConfiguration(NaspConfig.GROUP, "goal" + craft.getLabel());
		MakeView now = new MakeView();
		now.craft = craft;
		now.level = level;
		int aim = GoalPicker.parse(goal == null ? "" : goal, DEFAULT_GOAL);
		// Done is done. Another level can cost millions.
		now.goal = level >= aim ? level : GoalPicker.clamp(aim, level);
		if (craft == Craft.CONSTRUCTION)
		{
			now.boosts = boosts();
			now.wanted = wanted();
			now.goal = now.wanted.stream().mapToInt(u -> u.getLevel(now.boosts)).reduce(now.goal, Math::max);
		}
		now.progress = Math.min(1, xp / (double) Experience.getXpForLevel(now.goal));
		now.prices = prices(craft);
		now.ironman = client.getVarbitValue(VarbitID.IRONMAN) != 0;
		Map<Integer, Integer> owned = new HashMap<>(stock.total(NaspPlugin.BAG, NaspPlugin.NOTES, NaspPlugin.WORN, NaspPlugin.BANK));
		hangCape(owned);
		countTools(owned);
		now.closed = closed(craft, owned);
		// Cheap but slow, so only for who wants that.
		String picked = configManager.getConfiguration(NaspConfig.GROUP, "make" + craft.getLabel());
		boolean building = craft == Craft.CONSTRUCTION;
		now.cheap = building && isWished(MakePanel.CHEAP);
		List<Recipe> open = Recipe.of(craft).stream().filter(r -> !now.closed.containsKey(r.getName()) && (!r.isContract() || config.spendStyle() == SpendStyle.THRIFTY || r.getName().equals(picked))).collect(Collectors.toList());
		MakePlan usual = new MakePlan(open, xp, now.goal, config.spendStyle(), now.prices, picked);
		MakePlan cheaper = building && config.spendStyle() == SpendStyle.FASTEST ? new MakePlan(open, xp, now.goal, SpendStyle.BALANCED, now.prices, picked) : usual;
		now.unserved = building && servant() == null && now.goal - Math.max(level, Servant.BUTLER.getLevel()) >= WORTH_HIRING;
		now.hiring = isWished(MakePanel.SERVANT);
		now.promoting = isWished(MakePanel.DEMON);
		now.better = building && servant() != Servant.DEMON && (servant() != null || now.promoting || now.unserved && now.hiring) && now.goal - Math.max(level, Servant.DEMON.getLevel()) >= WORTH_HIRING;
		now.pay = payFor(now.cheap ? cheaper : usual, now);
		now.purse = servant() == null || hasPurse() ? 0 : Upgrade.best(Upgrade.PURSE).cost(now.prices);
		now.saving = isWished(Upgrade.PURSE);
		long saved = usual.getCost() + payFor(usual, now) - cheaper.getCost() - payFor(cheaper, now);
		now.plan = now.cheap ? cheaper : usual;
		now.morePay = now.better ? payFor(now.plan, servantUntil(now), Servant.DEMON) - payFor(now.plan, servantUntil(now), servantUntil(now)) : 0;
		now.cheaper = saved <= 0 || now.ironman ? null : "Saves about " + Format.gp(saved) + " to level " + now.goal + ", for " + Format.number(cheaper.getLoads() - usual.getLoads()) + " more inventories";
		RateMeter meter = meters.get(craft);
		now.actual = meter == null ? 0 : meter.getRate();
		List<Supply> extra = new ArrayList<>();
		if (craft == Craft.CONSTRUCTION)
		{
			now.house = house(now);
			nexus(now);
			now.wanted.stream().filter(u -> u.getUnsold(owned) != null).forEach(u -> now.unsold.put(u, u.getUnsold(owned)));
			now.wanted.forEach(u -> extra.addAll(u.getMaterials()));
			now.coins = owned.getOrDefault(ItemID.COINS, 0);
			now.rooms = Stream.concat(now.plan.getLegs().stream().map(l -> missingRoom(l.recipe)), now.wanted.stream().map(u -> missingRoom(u.getRecipe()))).filter(Objects::nonNull).collect(Collectors.toCollection(TreeSet::new));
			// A fairy ring and a spirit tree each take a garden, so they don't take a higher level together.
			boolean two = Stream.of("RING", "TREE").allMatch(p -> now.wanted.stream().anyMatch(u -> u.getPart().equals(p)));
			int cost = now.rooms.stream().mapToInt(Room::getCost).sum() + (two ? Room.SUPERIOR_GARDEN.getCost() : 0);
			extra.addAll(cost == 0 ? List.of() : List.of(new Supply(ItemID.COINS, "Coins for rooms", cost)));
		}
		now.plan.shopping(extra).forEach(s -> now.all.put(s, owned.getOrDefault(s.getItemId(), 0)));
		now.cost = now.all.entrySet().stream().mapToLong(e -> e.getKey().getItemId() == ItemID.COINS ? e.getKey().getQuantity() : Math.max(0, e.getKey().getQuantity() - e.getValue()) * now.prices.getOrDefault(e.getKey().getItemId(), 0L)).sum();
		now.cost += now.pay;
		now.earn = craft != Craft.CONSTRUCTION || now.ironman || now.cost <= now.coins ? null : earning.apply(now.cost - now.coins);
		Upgrade ready = now.wanted.stream().filter(u -> isReady(u, now, owned)).min(Comparator.<Upgrade, Boolean>comparing(u -> Scenery.isAtHome(client) && !isCarried(u)).thenComparingInt(now::levelFor)).orElse(null);
		Servant next = now.better && now.promoting && level >= Servant.DEMON.getLevel() ? Servant.DEMON : now.unserved && now.hiring ? Servant.BUTLER : null;
		// Whoever has planks at home uses those first.
		boolean busy = next == Servant.DEMON && Scenery.isAtHome(client) && now.now() != null && now.now().recipe.countFrom(carried) > 0;
		boolean hire = ready == null && next != null && !busy && level >= next.getLevel() && now.coins >= next.getPay() && now.wanted.stream().noneMatch(u -> u.getPart().equals(Upgrade.BED));
		if (ready != null || hire)
		{
			now.plan.buildFirst(hire ? Recipe.hire(next.getLabel(), next.getLevel(), next.getPay()) : ready.getRecipe(), level, 1);
		}
		Room later = ready != null || hire || now.now() == null ? null : missingRoom(now.now().recipe);
		Recipe meanwhile = isForLater(later) ? meanwhile(now) : null;
		if (meanwhile != null)
		{
			now.plan.buildFirst(meanwhile, level, meanwhile.countFrom(carried));
		}
		this.building = building ? ready : this.building;
		MakePlan.Leg leg = now.now();
		if (leg != null)
		{
			trip = ready == null ? List.of() : trip(ready, now, owned);
			Map<Integer, Supply> needs = new LinkedHashMap<>();
			MakePlan.shopping(leg).forEach(s -> s.addTo(needs));
			trip.stream().filter(u -> u != ready).forEach(u ->
			{
				u.getMaterials().forEach(s -> s.addTo(needs));
				u.getRecipe().getTools().forEach(t -> needs.putIfAbsent(t.getItemId(), t));
			});
			if (isDry(needs.values(), owned))
			{
				WATER.addTo(needs);
			}
			needs.values().forEach(s -> now.have.put(s, owned.getOrDefault(s.getItemId(), 0)));
			now.ready = Math.min(leg.count, leg.recipe.countFrom(owned));
			now.left = leg.count;
			now.tip = meanwhile != null ? "Bring " + Format.number(later.getCost()) + " coins next time, to add " + later.getWithArticle() + "."
				: now.better && !now.promoting && level >= Servant.DEMON.getLevel() && Upgrade.left(Upgrade.BELL, built()).isEmpty() ? "You can have a demon butler now. He brings more planks, and faster. Switch him on under What's next." : tip(craft, leg.recipe, owned);
			if (craft == on)
			{
				guide(now, leg, owned);
			}
		}
		else if (craft == on)
		{
			clear();
		}
		view = craft == on ? now : view;
		show.accept(craft, now);
	}

	/** What whoever brings the planks costs for all of this. */
	private long payFor(MakePlan plan, MakeView now)
	{
		Servant who = servantUntil(now);
		return payFor(plan, who, now.better && now.promoting ? Servant.DEMON : who);
	}

	/** Who brings the planks, at least until there's someone better, or null. */
	private Servant servantUntil(MakeView now)
	{
		return servant() != null ? servant() : now.better && now.promoting && now.level >= Servant.DEMON.getLevel() ? Servant.DEMON : now.unserved && now.hiring ? Servant.BUTLER : null;
	}

	/** @param first who brings them now @param then who does from the level they can be hired at, or the same one */
	private static long payFor(MakePlan plan, Servant first, Servant then)
	{
		if (first == null)
		{
			return 0;
		}
		double early = 0;
		double late = 0;
		for (MakePlan.Leg leg : plan.getLegs())
		{
			if (leg.recipe.getRoom() != null && leg.to > first.getLevel())
			{
				double planks = leg.count * (double) leg.recipe.getInputs().get(0).getQuantity();
				int from = Math.min(leg.to, Math.max(leg.from, then.getLevel()));
				double share = (Experience.getXpForLevel(leg.to) - Experience.getXpForLevel(from)) / (double) (Experience.getXpForLevel(leg.to) - Experience.getXpForLevel(leg.from));
				late += planks * share;
				early += planks * (1 - share);
			}
		}
		return (long) (early / first.getCarries()) / Servant.TRIPS_PER_PAY * first.getPay() + (long) (late / then.getCarries()) / Servant.TRIPS_PER_PAY * then.getPay();
	}

	/** Whether the player has what this takes on them, and the coins for the room. */
	private boolean isCarried(Upgrade upgrade)
	{
		return !isForLater(missingRoom(upgrade.getRecipe())) && upgrade.getMaterials().stream().allMatch(m -> carried.getOrDefault(m.getItemId(), 0) >= m.getQuantity());
	}

	/** Whether something for the house can be built now. Until it can be paid for, training goes on. What can't be bought has to be there already. */
	private boolean isReady(Upgrade upgrade, MakeView now, Map<Integer, Integer> owned)
	{
		long cost = costOf(upgrade, now, owned);
		// The best shelves come later than the rest, and there's tea without those.
		boolean brewing = now.wanted.stream().noneMatch(u -> u.getRoom() == Room.KITCHEN && now.canDo(u));
		Set<Boost> boosts = now.boosts.stream().filter(b -> b != Boost.TEA || brewing).collect(Collectors.toSet());
		// What the player brought comes first. Once that's used up it's worth leaving for, also with a servant.
		boolean here = !Scenery.isAtHome(client) || isCarried(upgrade) || meanwhile(now) == null;
		return cost >= 0 && now.canDo(upgrade) && now.level >= upgrade.getLevel(boosts) && here && (now.plan.getLegs().isEmpty() || cost <= now.coins);
	}

	/** This and whatever else for the house can be built by now, as far as there are coins for it. */
	private List<Upgrade> trip(Upgrade first, MakeView now, Map<Integer, Integer> owned)
	{
		List<Upgrade> trip = new ArrayList<>(List.of(first));
		long coins = now.coins - costOf(first, now, owned);
		for (Upgrade other : now.wanted.stream().filter(u -> u != first && now.canDo(u)).sorted(Comparator.comparingInt(now::levelFor)).collect(Collectors.toList()))
		{
			long cost = costOf(other, now, owned);
			if (cost >= 0 && cost <= coins && !Scenery.isAtHome(client))
			{
				coins -= cost;
				trip.add(other);
			}
		}
		return trip;
	}

	/** What it takes in coins: the room for it and what the player doesn't have yet. Less than nothing if some of that can't be bought, or the player can't plant it yet. */
	private long costOf(Upgrade upgrade, MakeView now, Map<Integer, Integer> owned)
	{
		if (upgrade.getPart().equals("TREE") && client.getRealSkillLevel(Skill.FARMING) < SPIRIT_TREE_LEVEL)
		{
			return -1;
		}
		Room room = missingRoom(upgrade.getRecipe());
		long cost = room == null ? 0 : room.getCost();
		for (Supply part : upgrade.getMaterials())
		{
			long missing = Math.max(0, part.getQuantity() - owned.getOrDefault(part.getItemId(), 0));
			long price = now.prices.getOrDefault(part.getItemId(), 0L);
			if (missing > 0 && price == 0)
			{
				return -1;
			}
			cost += missing * price;
		}
		return cost;
	}

	/** A Mythical cape on the wall is still the player's, and it comes back when it's taken down. */
	private void hangCape(Map<Integer, Integer> items)
	{
		hasCape = carried.containsKey(ItemID.MYTHICAL_CAPE) || (hasCape && Scenery.isAtHome(client));
		if (hasCape)
		{
			items.putIfAbsent(ItemID.MYTHICAL_CAPE, 1);
		}
	}

	/** What the player can't make at any level yet, and why. */
	private Map<String, String> closed(Craft craft, Map<Integer, Integer> owned)
	{
		Map<Quest, Boolean> quests = new EnumMap<>(Quest.class);
		boolean homeless = craft == Craft.CONSTRUCTION && client.getVarbitValue(VarbitID.POH_HOUSE_LOCATION) == 0;
		Map<String, String> closed = new LinkedHashMap<>();
		List<String> built = built();
		for (Recipe recipe : Recipe.of(craft))
		{
			Quest quest = recipe.getQuest();
			Supply missing = recipe.getMissing(owned);
			Room room = missingRoom(recipe);
			if (homeless)
			{
				closed.put(recipe.getName(), "You need a house first. The Daddy's Home miniquest gives you one and gets you to level " + DADDYS_HOME_LEVEL + ". It starts with Marlo in Varrock.");
			}
			else if (quest != null && !quests.computeIfAbsent(quest, this::isFarEnough))
			{
				closed.put(recipe.getName(), (quest == Quest.THE_GIANT_DWARF ? "Start " : "Finish ") + quest.getName() + " first");
			}
			else if (recipe.getTools().stream().anyMatch(t -> t.getItemId() == ItemID.MYTHICAL_CAPE) && built.contains(Upgrade.best("GLORY").getName()))
			{
				closed.put(recipe.getName(), "Your mounted glory hangs there");
			}
			else if (missing != null)
			{
				closed.put(recipe.getName(), "Needs " + missing.getName().toLowerCase(Locale.ENGLISH));
			}
			else if (room != null && owned.getOrDefault(ItemID.COINS, 0) < SPARE * room.getCost())
			{
				closed.put(recipe.getName(), "Needs " + room.getWithArticle() + ", and adding one costs " + Format.number(room.getCost()) + " coins"
					+ (configManager.getRSProfileConfiguration(NaspConfig.GROUP, ROOMS) == null ? ". If you have one, go into your house in building mode once" : ""));
			}
		}
		return closed;
	}

	private boolean isFarEnough(Quest quest)
	{
		QuestState state = quest.getState(client);
		return state == QuestState.FINISHED || (quest == Quest.THE_GIANT_DWARF && state == QuestState.IN_PROGRESS);
	}

	private Map<Integer, Long> prices(Craft craft)
	{
		Map<Integer, Long> prices = new HashMap<>();
		Recipe.of(craft).forEach(r ->
		{
			prices.put(r.getMade(), (long) itemManager.getItemPrice(r.getMade()));
			r.getInputs().forEach(i -> prices.put(i.getItemId(), (long) itemManager.getItemPrice(i.getItemId())));
		});
		if (craft == Craft.CONSTRUCTION)
		{
			Upgrade.items().forEach(i -> prices.put(i, (long) itemManager.getItemPrice(i)));
			prices.put(ItemID.COINS, 1L);
		}
		return prices;
	}

	/** What's worth knowing that the plan doesn't say. */
	private String tip(Craft craft, Recipe recipe, Map<Integer, Integer> owned)
	{
		if (craft == Craft.HERBLORE)
		{
			int herbs = CropPack.options().stream().filter(o -> o.getKind().equals(CropPack.HERB)).mapToInt(o -> owned.getOrDefault(CropPack.produceOf(o), 0)).sum();
			return herbs == 0 ? null : "You have " + herbs + " herbs from your farm runs. Clean them and add vials of water to use those first.";
		}
		if (craft == Craft.COOKING && recipe.getPlace() != null && owned.containsKey(ItemID.GAUNTLETS_OF_COOKING))
		{
			return "Wear your cooking gauntlets, so you burn less.";
		}
		if (craft == Craft.PRAYER)
		{
			return "No altar of your own? Use someone's house in world 330, by the portal in Rimmington. Bring the bones as notes, Phials there swaps them.";
		}
		if (craft == Craft.CONSTRUCTION)
		{
			int level = client.getRealSkillLevel(craft.getSkill());
			return servant() != null ? Upgrade.left(Upgrade.BELL, built()).isEmpty() ? "Your servant can fetch planks from the bank, so you don't have to leave." : "Your servant only comes when you call him, and that takes a bell-pull."
				: level < DADDYS_HOME_LEVEL && Quest.DADDYS_HOME.getState(client) != QuestState.FINISHED ? "The Daddy's Home miniquest gets you to level " + DADDYS_HOME_LEVEL + " for free. It starts with Marlo in Varrock."
				: level >= Servant.BUTLER.getLevel() && !isWished(MakePanel.SERVANT) ? "Without a servant you walk to the bank for every inventory, which is a lot slower. Switch on the butler above to get one." : null;
		}
		return recipe.getPlace() == Craft.BLAST_FURNACE ? "The Blast Furnace costs coins to use below 60 Smithing, and to have the dwarves run it." : null;
	}

	private void guide(MakeView now, MakePlan.Leg leg, Map<Integer, Integer> owned)
	{
		Recipe recipe = leg.recipe;
		Map<Integer, Integer> bag = new HashMap<>(stock.total(NaspPlugin.WORN));
		carried.forEach((id, n) -> bag.merge(id, n, Integer::sum));
		hangCape(bag);
		countTools(bag);
		long ready = recipe.countFrom(bag);
		Room room = missingRoom(recipe);
		boolean house = building != null && building.getRecipe() == recipe;
		Craft.Place place = placeFor(recipe);
		boolean near = recipe.isContract() ? contracts.isThere() : place == null || isAt(recipe);
		// Notes can't be used, and they come out of the bank as the real thing.
		Map<Integer, Integer> notes = new HashMap<>(stock.total(NaspPlugin.BAG));
		notes.replaceAll((id, n) -> n - carried.getOrDefault(id, 0));
		// Also when it's for the house, since there's training to do with them after that.
		Servant servant = recipe.getRoom() == null ? null : servant();
		boolean unpaid = owing && servant != null && !recipe.isForHouse() && Scenery.isAtHome(client) && bag.getOrDefault(ItemID.COINS, 0) < servant.getPay();
		List<Supply> along = teleports(recipe, bag, owned, servant == null || recipe.isForHouse() ? leg.count : 1);
		if (servant != null)
		{
			// Only takes coins out of the inventory, and not before he has worked for them.
			long trips = recipe.isForHouse() ? 0 : leg.count * recipe.getInputs().get(0).getQuantity() / servant.getCarries();
			// For the whole way if that's no trouble, so another route doesn't leave the player short.
			long whole = now.coins >= now.cost ? now.pay : 0;
			int pay = (int) Math.min(Math.min(owned.getOrDefault(ItemID.COINS, 0), BAG_FITS), Math.max(whole, servant.getPay() * (1 + trips / Servant.TRIPS_PER_PAY)));
			along.addAll(pay < servant.getPay() || isFilled() || Scenery.isAtHome(client) && !unpaid ? List.of() : List.of(Supply.stacking(ItemID.COINS, "Coins for your " + servant.getLabel().toLowerCase(Locale.ENGLISH), pay)));
		}
		boolean stranded = along.stream().anyMatch(t -> bag.getOrDefault(t.getItemId(), 0) < (t.getItemId() == ItemID.COINS ? servant.getPay() : 1) && !t.getName().endsWith(TO_WEAR)) && !asked.startsWith(MakeView.Step.GO + recipe.getName()) && Banks.from(client).stream().anyMatch(b -> isNear(b.getX(), b.getY()));
		if (room != null)
		{
			// On one line with the servant's pay, if that comes along too.
			int pay = along.stream().filter(s -> s.getItemId() == ItemID.COINS).mapToInt(Supply::getQuantity).sum();
			along.removeIf(s -> s.getItemId() == ItemID.COINS);
			along.add(Supply.stacking(ItemID.COINS, "Coins for " + room.getWithArticle() + (pay > 0 ? " and your " + servant.getLabel().toLowerCase(Locale.ENGLISH) : ""), room.getCost() + pay));
		}
		// What's worn doesn't take up a slot.
		along.removeIf(t -> bag.containsKey(t.getItemId()) && !carried.containsKey(t.getItemId()));
		List<Supply> load = MakePlan.load(recipe, Math.max(1, Math.min(leg.count, now.ready)), along);
		if (isDry(load, owned))
		{
			load.add(WATER);
		}
		if (house && !Scenery.isAtHome(client))
		{
			load = withOthers(load, owned);
		}
		// The plain one doesn't do for what's built early.
		boolean crystal = house && hasCrystalSaw() && now.boosts.contains(Boost.SAW) && (Scenery.isAtHome(client) ? Stream.of(building) : trip.stream())
			.anyMatch(u -> u.isSawn() && u.getRecipe().getLevel() > now.level);
		boolean tools = recipe.getTools().stream().allMatch(t -> bag.containsKey(t.getItemId())) && (!crystal || bag.containsKey(ItemID.EYEGLO_CRYSTAL_SAW)) && (room == null || bag.getOrDefault(ItemID.COINS, 0) >= room.getCost());
		boolean stocked = recipe.isContract() && tools && contracts.isStocked(recipe, bag);
		boolean served = isServed(recipe, bag, owned, ready) && leg.count > ready && room == null && tools && !unpaid;
		// With a full inventory they can't hand over the rest of what they brought.
		boolean full = ordered > 0 && empty < Math.min(ordered, recipe.getInputs().get(0).getQuantity()) && ready > 0;
		now.fetching = served && !isServantOut() && !full;
		now.filling = servant != null && hasPurse() && !isFilled() && !owing && !recipe.isForHouse() && room == null && Scenery.isAtHome(client) && bag.getOrDefault(ItemID.COINS, 0) >= servant.getPay();
		now.fetching &= !now.filling;
		now.waiting = served && !now.fetching && !now.filling && ready == 0;
		if (crystal || hasCrystalSaw() && !stock.total(NaspPlugin.BAG, NaspPlugin.BANK).containsKey(ItemID.POH_SAW))
		{
			load.replaceAll(s -> s.getItemId() == ItemID.POH_SAW ? new Supply(ItemID.EYEGLO_CRYSTAL_SAW, "Crystal saw", 1) : s);
		}
		load.replaceAll(s -> s.getItemId() != ItemID.WATERING_CAN_0 ? s : Upgrade.FILLED_CANS.stream().filter(owned::containsKey).findFirst().map(c -> new Supply(c, "Watering can", 1)).orElse(s));
		packing = Packing.gear(load, bag, owned, true).withNotes(notes);
		List<Slot> to;
		boolean missing = house && !Scenery.isAtHome(client) && now.have.entrySet().stream().anyMatch(e -> e.getValue() < e.getKey().getQuantity());
		if (!stocked && now.ready == 0 || missing || recipe.getTools().stream().anyMatch(t -> !owned.containsKey(t.getItemId())))
		{
			now.step = MakeView.Step.BUY;
			now.todo = (now.ironman ? "Get what's missing below." : "Buy what's missing below at the Grand Exchange.") + (recipe.isForHouse() ? "" : " It takes " + Format.number(leg.count) + " to get to level " + leg.to + ".");
			now.have.forEach((s, n) -> now.items.put(s.getName(), s.getQuantity() - n));
			now.items.values().removeIf(n -> n <= 0);
			to = now.ironman ? List.of() : List.of(Banks.EXCHANGE);
		}
		else if (now.filling)
		{
			now.step = MakeView.Step.MAKE;
			now.todo = "Click the moneybag in your bedroom and put your coins in. Then your servant is paid from there.";
			to = List.of();
		}
		else if (now.waiting || now.fetching && (ready == 0 || Servant.find(client) != null))
		{
			// Asking comes before building the last of it, so there's no waiting for the next load.
			now.step = MakeView.Step.MAKE;
			now.todo = now.waiting ? "Your servant is getting your planks. You can take out what you built last until he's back." : askServant(recipe);
			to = List.of();
		}
		else if (!stocked && (ready == 0 || recipe.isContract()) || !tools || stranded || (bankTab.isBankOpen() && !packing.getToTake().isEmpty()))
		{
			now.step = MakeView.Step.TAKE;
			int others = packing.getSlotsToClear(empty);
			now.first = unpaid ? "Your " + servant.getLabel().toLowerCase(Locale.ENGLISH) + " wants " + Format.number(servant.getPay()) + " coins first" : recipe.getInputs().stream().anyMatch(i -> notes.getOrDefault(i.getItemId(), 0) > 0) ? "Put your notes in the bank first" : others > 0 ? "First put " + Format.count(others, "thing") + " in the bank" : null;
			packing.getToTake().forEach(l -> now.items.put(l.need.getName(), l.getTakeNow()));
			now.todo = (now.first == null ? "" : now.first + ". ") + "Take " + now.items.entrySet().stream().map(i -> Format.number(i.getValue()) + " x " + i.getKey().toLowerCase(Locale.ENGLISH)).collect(Collectors.joining(", "));
			to = Banks.from(client);
		}
		else
		{
			now.step = near ? MakeView.Step.MAKE : MakeView.Step.GO;
			now.first = now.fetching ? askServant(recipe) : null;
			now.todo = recipe.isContract() ? contracts.getTodo(recipe) : recipe.isHiring() ? servant() == null ? "Talk to the " + recipe.getName().toLowerCase(Locale.ENGLISH) + " in the Servants' Guild, north of the market in East Ardougne, and hire him."
				: "Talk to the chief servant in the Servants' Guild, north of the market in East Ardougne, and let your servant go. You can only have one." : recipe.getRoom() != null ? build(recipe, now) : recipe.getCraft().describe(recipe) + ".";
			to = recipe.isContract() ? contracts.getStops() : place == null ? List.of() : List.of(new Slot("make." + place.name, place.name, "MAKE", 1, place.x, place.y));
		}
		now.here = to.isEmpty() || (near && now.step == MakeView.Step.MAKE) || (now.step != MakeView.Step.GO || !recipe.isContract()) && to.stream().anyMatch(s -> isNear(s.getX(), s.getY())) || now.step != MakeView.Step.GO && bankTab.isBankOpen();
		String question = now.step + recipe.getName() + now.here + to.size() + (to.isEmpty() ? "" : to.get(0).getPlace());
		if (!question.equals(asked))
		{
			asked = question;
			way = null;
			drawn = false;
			wayFinder.clear();
			if (!now.here)
			{
				if (config.packTeleports())
				{
					wayFinder.adjust(WayFinder.itemSettings(config.minigameTeleports(), spells.get().canCast(Teleport.HOUSE_TAB)));
				}
				wayFinder.ask(to);
			}
		}
		if (way != null && !now.here)
		{
			now.travel = new ArrayList<>(way.travel.subList(hopsDone, way.travel.size()));
			if (config.drawPath() && !drawn)
			{
				drawn = true;
				wayFinder.draw(way.slot);
			}
		}
		else
		{
			drawn = false;
			wayFinder.hide();
		}
	}

	/** Whether a watering can is needed and there's none with water in it. */
	private static boolean isDry(Collection<Supply> needs, Map<Integer, Integer> owned)
	{
		return needs.stream().anyMatch(s -> s.getItemId() == ItemID.WATERING_CAN_0) && Upgrade.FILLED_CANS.stream().noneMatch(owned::containsKey);
	}

	/** Adds what else for the house can be built already, as far as it's there and it fits, so that's all one trip. */
	private List<Supply> withOthers(List<Supply> load, Map<Integer, Integer> owned)
	{
		Set<Room> rooms = new HashSet<>(Collections.singleton(missingRoom(building.getRecipe())));
		List<Upgrade> packed = new ArrayList<>(List.of(building));
		for (Upgrade other : trip.subList(1, trip.size()))
		{
			List<Supply> more = new ArrayList<>(load);
			other.getMaterials().forEach(m -> more.add(MakePlan.pile(m, m.getQuantity())));
			// A teleport takes no tools, but what's built on the same trip can.
			other.getRecipe().getTools().stream().filter(t -> more.stream().noneMatch(s -> s.getItemId() == t.getItemId())).forEach(more::add);
			if (!more.contains(WATER) && isDry(more, owned))
			{
				more.add(WATER);
			}
			Room room = missingRoom(other.getRecipe());
			if (room != null && !rooms.contains(room))
			{
				more.add(Supply.stacking(ItemID.COINS, "Coins for " + room.getWithArticle(), room.getCost()));
			}
			Map<Integer, Supply> needs = new LinkedHashMap<>();
			more.forEach(s -> s.addTo(needs));
			if (needs.values().stream().allMatch(s -> owned.getOrDefault(s.getItemId(), 0) >= s.getQuantity()) && needs.values().stream().mapToInt(s -> s.isStacking() ? 1 : s.getQuantity()).sum() <= MakePlan.SLOTS)
			{
				load = more;
				rooms.add(room);
				packed.add(other);
			}
		}
		trip = packed;
		return load;
	}

	/** What goes to the house, enough for every trip since tabs stack, and the ring that goes back to a bank. */
	private List<Supply> teleports(Recipe recipe, Map<Integer, Integer> bag, Map<Integer, Integer> owned, long count)
	{
		List<Supply> list = new ArrayList<>();
		if (!config.packTeleports() || !recipe.getCraft().isAtHome() || recipe.isContract() || Scenery.isAtHome(client))
		{
			return list;
		}
		if (recipe.isHiring())
		{
			Account account = new Account(Map.of(), Map.of(Quest.PLAGUE_CITY, Quest.PLAGUE_CITY.getState(client)), client.getVarbitValue(VarbitID.IRONMAN) != 0);
			list.addAll(Teleport.pack(List.of(new Slot("hire", "Ardougne", "MAKE", 1, recipe.getPlace().x, recipe.getPlace().y)), account, bag, owned, id -> false));
			return list;
		}
		Supply home = Teleport.home(1, bag, owned, id -> false, spells.get());
		if (home != null)
		{
			int trips = bag.containsKey(home.getItemId()) ? 1 : (int) Math.min(owned.get(home.getItemId()), 1 + count / recipe.getLoad());
			list.add(Teleport.isTab(home.getItemId()) ? Supply.stacking(home.getItemId(), home.getName(), trips) : home);
		}
		// Not one of the rings that go into a jewellery box.
		Map<Integer, Integer> spare = new HashMap<>(owned);
		Map<Integer, Integer> worn = new HashMap<>(bag);
		(recipe.isForHouse() ? trip : List.<Upgrade>of()).stream().flatMap(u -> u.getMaterials().stream()).forEach(m -> Stream.of(spare, worn).forEach(w -> w.computeIfPresent(m.getItemId(), (id, n) -> n > m.getQuantity() ? n - m.getQuantity() : null)));
		Supply back = Teleport.toBank(worn, spare);
		if (back != null)
		{
			list.add(new Supply(back.getItemId(), back.getName() + TO_WEAR, 1));
		}
		return list;
	}

	/** Whether the player is at home with someone to fetch more planks, and will run out of nothing but those before long. */
	private boolean isServed(Recipe recipe, Map<Integer, Integer> bag, Map<Integer, Integer> owned, long ready)
	{
		return recipe.getRoom() != null && !recipe.isForHouse() && Scenery.isAtHome(client) && servant() != null && ready <= servant().getSpare(pace)
			&& (Servant.find(client) != null || Upgrade.left(Upgrade.BELL, built()).isEmpty())
			&& recipe.getInputs().stream().allMatch(i -> Servant.isFetching(i.getItemId()) ? owned.getOrDefault(i.getItemId(), 0) - bag.getOrDefault(i.getItemId(), 0) >= i.getQuantity() : bag.getOrDefault(i.getItemId(), 0) >= i.getQuantity());
	}

	/** Goes by all the room there is, since what's left of the last load is built with before they're back, and only for whole ones. They hold on to what doesn't fit. */
	private int toAskFor(Supply planks)
	{
		int have = carried.getOrDefault(planks.getItemId(), 0);
		int over = have % planks.getQuantity();
		return Math.min(servant() == null ? 0 : servant().getCarries(), (empty + have) / planks.getQuantity() * planks.getQuantity() - over);
	}

	private String askServant(Recipe recipe)
	{
		Supply planks = recipe.getInputs().get(0);
		return Servant.find(client) == null ? "Call your servant: open House Options in your settings tab, and click Call Servant."
			: owing ? "Pay your servant " + Format.number(servant().getPay()) + " coins. Talk to him and pick \"Okay, here's " + Format.number(servant().getPay()) + " coins.\""
			: "Ask your servant for " + Servant.nameOf(planks.getItemId()) + ". When he asks how many, type " + toAskFor(planks) + ".";
	}

	/** Whether the servant has to be called over, with the button for that. */
	boolean isCalling()
	{
		return isMaking() && view.fetching && person == null;
	}

	/** What to do next for a piece of furniture, one step at a time. */
	private String build(Recipe recipe, MakeView now)
	{
		Room room = missingRoom(recipe);
		String early = Scenery.isAtHome(client) ? early(recipe) : "";
		return !Scenery.isAtHome(client) ? "Right-click your portal and pick Build mode."
			: recipe.isTeleport() ? "Right-click your nexus and pick Configuration. Then drag " + carriedTeleports(now) + " into the open slots. That takes the runes."
			: room != null && room.isByPortal() && client.getVarbitValue(VarbitID.POH_BUILDING_MODE) == 0 ? "Turn on building mode, in the house options of your settings."
			: isCrowded(room) ? "The " + room.getLabel() + " goes next to your portal, but there's a room on every side. Pick Viewer in your house options and move your kitchen, or another one that's next to the portal, one spot over. That's free and keeps what's in it. Don't delete it."
			: !early.isEmpty() && !Tea.isReady(early) ? early
			: client.getVarbitValue(VarbitID.POH_BUILDING_MODE) == 0 ? "Turn on building mode, in the house options of your settings."
			: !early.isEmpty() ? early + " Then, before it wears off, " + (room != null ? "click the outlined white door, pick Build and then the " + room.getLabel() + ". It costs " + Format.number(room.getCost()) + " coins."
				: "build the " + recipe.getName().toLowerCase(Locale.ENGLISH) + " at the outlined spot.")
			: room != null ? "Your house has no " + room.getLabel() + " yet. Click the outlined white door, pick Build and then the " + room.getLabel().replace("second ", "") + ". It costs " + Format.number(room.getCost()) + " coins."
			: !recipe.isForHouse() ? recipe.getCraft().describe(recipe) + "."
			: "Build the " + recipe.getName().toLowerCase(Locale.ENGLISH) + " in your " + recipe.getRoom() + ".";
	}

	/** The teleports that the player has the runes for on them, in words. */
	private String carriedTeleports(MakeView now)
	{
		Map<Integer, Integer> runes = new HashMap<>(carried);
		return now.wanted.stream().filter(u -> u.isTeleport() && now.canDo(u) && take(u, runes)).map(Upgrade::getDestination).collect(Collectors.joining(", "));
	}

	/** What to drink or eat first for something that's still too high a level, or nothing. */
	private String early(Recipe recipe)
	{
		if (recipe.getTools().stream().anyMatch(t -> t.getItemId() == ItemID.WATERING_CAN_0) && Upgrade.FILLED_CANS.stream().noneMatch(carried::containsKey))
		{
			return carried.containsKey(ItemID.BUCKET_WATER) ? "Use a bucket of water on your watering can." : "Fill your watering can at a sink, a well or a fountain.";
		}
		Room room = missingRoom(recipe);
		int needed = room != null ? room.getLevel() : recipe.getLevel() - (building != null && building.isSawn() && boosts().contains(Boost.SAW) ? Boost.SAW.getLevels() : 0);
		return !recipe.isForHouse() || client.getBoostedSkillLevel(Skill.CONSTRUCTION) >= needed ? ""
			: boosts().contains(Boost.TEA) ? Tea.next(carried) + "." : "First " + (boosts().contains(Boost.STEW) ? "eat spicy stews" : "wait") + " until your Construction is " + needed + ".";
	}

	/** Whether a room that goes by the portal has nowhere to go. Only building mode shows that, and it comes before any tea. */
	private boolean isCrowded(Room room)
	{
		return room != null && room.isByPortal() && client.getVarbitValue(VarbitID.POH_BUILDING_MODE) != 0 && !isPlacing() && findDoor(room) == null;
	}

	/** Whether tea has to wait until it's clear that the room has somewhere to go. */
	private boolean isTooSoon(Room room)
	{
		return isCrowded(room) || room != null && room.isByPortal() && client.getVarbitValue(VarbitID.POH_BUILDING_MODE) == 0;
	}

	private TileObject findDoor(Room room)
	{
		return Scenery.findDoor(client, Room.DOORS, HOUSE_TILES, room.isByPortal());
	}

	private TileObject findStation(Recipe recipe)
	{
		brewing = recipe.isForHouse() && Scenery.isAtHome(client) && !isTooSoon(missingRoom(recipe)) ? Tea.placeOf(early(recipe)) : null;
		if (brewing != null)
		{
			return Scenery.findAny(client, client.getLocalPlayer().getWorldLocation(), HOUSE_TILES, Upgrade.forTea(brewing));
		}
		if (recipe.isContract())
		{
			return contracts.getThing();
		}
		if (recipe.isHiring())
		{
			return null;
		}
		if (recipe.getCraft().isAtHome() && !Scenery.isAtHome(client))
		{
			return Scenery.find(client, client.getLocalPlayer().getWorldLocation(), NEAR, o -> isNamed(o, PORTAL));
		}
		if (recipe.isTeleport())
		{
			return Scenery.findAny(client, client.getLocalPlayer().getWorldLocation(), HOUSE_TILES, recipe.getSpots());
		}
		if (recipe.getRoom() != null)
		{
			return client.getVarbitValue(VarbitID.POH_BUILDING_MODE) == 0 || !early(recipe).isEmpty() && !Tea.isReady(early(recipe)) ? null
				: missingRoom(recipe) == null ? Stream.of(recipe.getSpots(), recipe.getOthers()).map(s -> Scenery.findAny(client, client.getLocalPlayer().getWorldLocation(), HOUSE_TILES, s)).filter(Objects::nonNull).findFirst().orElse(null)
				: isPlacing() ? null : findDoor(missingRoom(recipe));
		}
		String name = recipe.getPlace() == Craft.BLAST_FURNACE ? "Conveyor belt" : recipe.getCraft().getStation();
		return name == null ? null : Scenery.find(client, client.getLocalPlayer().getWorldLocation(), recipe.getCraft().isAtHome() ? HOUSE_TILES : NEAR, o -> isNamed(o, name));
	}

	private boolean isNamed(GameObject object, String name)
	{
		ObjectComposition shape = client.getObjectDefinition(object.getId());
		return shape != null && shape.getName() != null && shape.getName().endsWith(name);
	}

	/** Where to do it, or null for right at the bank. */
	private Craft.Place placeFor(Recipe recipe)
	{
		return recipe.getCraft().isAtHome() && !recipe.isContract() && !recipe.isHiring() ? Craft.houseIn(client.getVarbitValue(VarbitID.POH_HOUSE_LOCATION)) : recipe.getPlace();
	}

	private boolean isAt(Recipe recipe)
	{
		Craft.Place place = placeFor(recipe);
		return place != null && (isNear(place.x, place.y) || (recipe.getCraft().isAtHome() && !recipe.isHiring() && Scenery.isAtHome(client)));
	}

	private boolean isNear(int x, int y)
	{
		WorldPoint at = client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldLocation();
		return at != null && at.distanceTo2D(new WorldPoint(x, y, 0)) <= NEAR;
	}

	void onTick()
	{
		clock++;
		looked = isPlacing() ? -1 : looked + 1;
		if (on == Craft.CONSTRUCTION || looked % REPLAN_TICKS == 0)
		{
			lookAround();
		}
		if (on == null)
		{
			return;
		}
		int xp = client.getSkillExperience(on.getSkill());
		if (xp > lastXp)
		{
			meters.get(on).gain(xp - lastXp, System.currentTimeMillis() / 1000);
			lastXp = xp;
		}
		if (view != null && view.now() != null && view.now().recipe.isContract())
		{
			contracts.onTick();
		}
		if (isFilling())
		{
			readNexus();
		}
		if (view != null && view.now() != null && view.now().recipe.isHiring() && servant() != null && Servant.isLetGo(textOf(client.getWidget(InterfaceID.ChatLeft.TEXT))))
		{
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, HIRED, Servant.NOBODY);
			owing = false;
			ticks = 0;
		}
		if (!owing && Scenery.isAtHome(client) && Servant.isAskingForPay(textOf(client.getWidget(InterfaceID.ChatLeft.TEXT)), optionsOf(client.getWidget(InterfaceID.Chatmenu.OPTIONS))))
		{
			owing = true;
			// If there was a bag, it's empty.
			setFilled(false);
		}
		wayFinder.onTick();
		int before = hopsDone;
		hopsDone = way == null ? 0 : Scenery.countDone(client, way.travel, before);
		if (looked >= SETTLING && (ticks++ % REPLAN_TICKS == 0 || hopsDone != before || changed()))
		{
			refresh(on);
		}
		if (servantAt > 0 && servantAt == clock - 1 && ordered == 0 && isServantOut())
		{
			ordered = toAskFor(view.now().recipe.getInputs().get(0));
		}
		// Every tick, since furniture is there one moment and gone the next.
		Recipe recipe = isMaking() && looked >= SETTLING ? view.now().recipe : null;
		// Without any planks there's only the servant to go to.
		brewing = null;
		station = recipe == null || view.fetching && view.first == null ? null : view.filling ? Scenery.findAny(client, client.getLocalPlayer().getWorldLocation(), HOUSE_TILES, ObjectID.POH_SERVANT_MONEYBAG) : findStation(recipe);
		person = recipe == null ? null : recipe.isContract() ? contracts.getPerson() : recipe.isHiring() ? servant() != null ? Servant.findChief(client) : Servant.paid(recipe.getInputs().get(0).getQuantity()).inGuild(client) : view.fetching ? Servant.find(client) : null;
		if (recipe != null && view.fetching && person != null)
		{
			servantAt = clock;
			// Talking to him isn't building.
			builtAt = 0;
		}
		else if (recipe != null && view.waiting && station != null && getSign().startsWith("Build: "))
		{
			// An empty spot, and nothing to put there yet.
			station = null;
		}
	}

	private static String textOf(Widget widget)
	{
		return widget == null || widget.isHidden() ? null : widget.getText();
	}

	private static List<String> optionsOf(Widget menu)
	{
		Widget[] options = menu == null || menu.isHidden() ? null : menu.getDynamicChildren();
		return options == null ? List.of() : Arrays.stream(options).filter(o -> o != null && o.getText() != null).map(Widget::getText).collect(Collectors.toList());
	}

	/** Whether the player has something else on them, or has arrived, since the page was worked out. */
	private boolean changed()
	{
		MakePlan.Leg leg = view == null ? null : view.now();
		int now = stock.getVersion() * 16 + client.getVarbitValue(VarbitID.POH_BUILDING_MODE) * 8 + (Scenery.isAtHome(client) ? 4 : 0) + (bankTab.isBankOpen() ? 2 : 0) + (leg != null && isAt(leg.recipe) ? 1 : 0) + (on == Craft.CONSTRUCTION && Scenery.isAtHome(client) && Servant.find(client) != null ? 127 : 0) + (leg != null && leg.recipe.isContract() ? contracts.getProgress() * 31 : 0);
		boolean changed = now != seen;
		seen = now;
		return changed;
	}
}
