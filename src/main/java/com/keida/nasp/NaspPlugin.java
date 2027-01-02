package com.keida.nasp;

import com.google.inject.Provides;
import com.keida.nasp.core.Account;
import com.keida.nasp.core.BuyList;
import com.keida.nasp.core.Growing;
import com.keida.nasp.core.Option;
import com.keida.nasp.core.Picks;
import com.keida.nasp.core.Planner;
import com.keida.nasp.core.RankedUnlock;
import com.keida.nasp.core.SkillPack;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.SpendStyle;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.GardenPie;
import com.keida.nasp.farming.Hespori;
import com.keida.nasp.farming.House;
import com.keida.nasp.farming.PatchReader;
import com.keida.nasp.farming.PatchReading;
import com.keida.nasp.farming.Revival;
import com.keida.nasp.farming.Spells;
import com.keida.nasp.farming.Stamina;
import com.keida.nasp.farming.Teleport;
import com.keida.nasp.hunter.BirdHouses;
import com.keida.nasp.making.Craft;
import com.keida.nasp.making.Recipe;
import com.keida.nasp.making.Room;
import com.keida.nasp.making.Upgrade;
import com.keida.nasp.sailing.Chart;
import com.keida.nasp.sailing.Refit;
import com.keida.nasp.sailing.RepairKit;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.BiPredicate;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Actor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.Experience;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Player;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.TileObject;
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.OverheadTextChanged;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetUtil;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStats;
import net.runelite.client.game.SkillIconManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.banktags.BankTagsPlugin;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;

/** Watches the account, plans on a background thread, and hands the result to the panel and overlays. */
@PluginDependency(BankTagsPlugin.class)
@PluginDescriptor(
	name = "Not Another Skilling Plugin",
	description = "What to do next, where to go, what to buy and how long it takes, for Farming and Sailing",
	tags = {"farming", "tree", "run", "99", "planner", "goal", "shopping", "quest", "guide", "skilling", "herb", "birdhouse", "contract", "sailing", "courier", "charting"}
)
public class NaspPlugin extends Plugin
{
	private static final String TIME_TRACKING = "timetracking";
	static final String BANK = "bank";
	private static final String VAULT = "vault";
	static final String WORN = "worn";
	static final String BAG = "bag";
	/** Saplings in the inventory as notes. Owned, but no use at a patch. */
	static final String NOTES = "notes";
	private static final String SKIPPED = "skipped";
	private static final String PICKS = "picks";
	private static final String TILES = "tiles.";
	private static final String AUTO = "startByItself";
	/** What the player was asked about already, and until when it's snoozed. */
	private static final String ASKED = "asked";
	private static final String RUN = "run";
	private static final String FARMING_PAGE = "Farming";
	/** What a crewmate says when there's no room for more salvage. */
	private static final String SAILING_PAGE = "Sailing";

	/** Ticks between plans at most, and between rereads of the quest log and patch timers. */
	private static final int REPLAN_TICKS = 5;
	private static final int REREAD_TICKS = 100;
	/** How long the bank has to stay the same before it's saved. */
	private static final int SAVE_TICKS = 5;
	/** Close enough to a patch to be working on it. */
	private static final int NEAR_TILES = 15;
	/** How far from a patch still counts as being in its area. */
	private static final int AROUND_TILES = 60;
	/** From Ardougne to Brimhaven and back. */
	private static final int BOAT_FARES = 60;
	private static final int DECK_TILES = 12;
	/** How far from a patch in the Farming Guild its entrance can be. */
	private static final int GUILD_TILES = 45;
	/** Closer than this to the Grand Exchange, walking there is fine. */
	private static final int EXCHANGE_TILES = 100;
	/** The spirit tree there is just as close from here. */
	private static final int SPIRIT_TREE_TILES = 30;
	/** What to do with the portal of the player's house, with an empty spot in it, and with what was just built there. */
	private static final Set<String> BUILDING = Set.of("Build mode", "Build", "Remove");
	/** What to do with things in someone else's house. */
	private static final Set<String> WORKING = Set.of("Repair", "Remove", "Build");
	/** The same for what's there to stay, such as a pool on top of a smaller one. */
	private static final Set<String> KEEPING = Set.of("Build mode", "Build", "Upgrade");
	/** Less than this in the bank isn't worth mentioning. */
	private static final int WORTH_SELLING = 5_000;
	/** What to pick on a clerk for the Grand Exchange. */
	static final String EXCHANGE = "Exchange";
	private static final int DEPOSIT_TICKS = 2;
	/** How long a look in the bank stays good for: five minutes. */
	private static final int BANK_TICKS = 500;
	/** How long to wait at a patch the player has nothing for: about five seconds. */
	private static final int OUT_TICKS = 8;
	/** After this long logged out, a run in progress is started afresh. */
	private static final int AWAY_SECONDS = 30 * 60;
	/** How long it can take before something that was just planted shows. */
	private static final int PLANTED_TICKS = 10;
	/** How long a tree can still be there after the gardener was paid to cut it down. */
	private static final int PAID_TICKS = 3;
	/** Whether the player's house was seen to have a pool for run energy. */
	private static final String POOL = "housePool";
	/** Lets the game settle after logging in before a run starts by itself. */
	private static final int SETTLE_TICKS = 8;
	/** How long the "run ready" message stays up: a minute. */
	private static final int PROMPT_TICKS = 100;
	/** Five minutes, because people log in and look away. */
	private static final int LOGIN_PROMPT_TICKS = 500;
	/** How long after logging in counts as just logged in. */
	private static final int FRESH_TICKS = 100;
	/** From this many kinds of teleports on, going through a house saves room. */
	private static final int MANY_TELEPORTS = 4;
	/** Axes from worst to best, with the Woodcutting level each one takes. */
	private static final int[][] AXES = {{ItemID.BRONZE_AXE, 1}, {ItemID.IRON_AXE, 1}, {ItemID.STEEL_AXE, 6}, {ItemID.BLACK_AXE, 11}, {ItemID.MITHRIL_AXE, 21},
		{ItemID.ADAMANT_AXE, 31}, {ItemID.RUNE_AXE, 41}, {ItemID.DRAGON_AXE, 61}};
	/** Either of these makes fairy rings work. */
	private static final List<Integer> STAVES = List.of(ItemID.DRAMEN_STAFF, ItemID.LUNAR_MOONCLAN_LIMINAL_STAFF);
	/** What grows on fruit trees and calquats. */
	private static final Set<Integer> FRUIT = Set.of(ItemID.COOKING_APPLE, ItemID.BANANA, ItemID.ORANGE, ItemID.CURRY_LEAF, ItemID.PINEAPPLE, ItemID.PAPAYA,
		ItemID.COCONUT, ItemID.DRAGONFRUIT, ItemID.CALQUAT_FRUIT, ItemID.CELASTRUS_WOOD);
	private static final List<Integer> SEED_BOXES = List.of(ItemID.SEED_BOX, ItemID.SEED_BOX_OPEN);
	/** Skills that will get a page of their own later. */
	private static final List<Skill> SOON = List.of(Skill.AGILITY, Skill.FISHING, Skill.HUNTER, Skill.MINING, Skill.RUNECRAFT, Skill.THIEVING, Skill.WOODCUTTING);
	/** How long worked-out trips are good for, in case something at the tool leprechaun changes. */
	private static final int TRIPS_TICKS = 25;
	/** The varbit value for weeds switched off, bought from the Tithe Farm. */
	private static final int AUTOWEED_ON = 2;
	private static final int NEAR_MUSHTREE = 5;
	/** The varbit value for planting seeds without a dibber, learned from Otto. */
	private static final int BARE_HANDED = 3;

	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private ConfigManager configManager;
	@Inject
	private EventBus eventBus;
	@Inject
	private ItemManager itemManager;
	@Inject
	private Notifier notifier;
	@Inject
	private ClientToolbar clientToolbar;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private ScheduledExecutorService executor;
	@Inject
	private NaspConfig config;
	@Inject
	private RunItemOverlay itemOverlay;
	@Inject
	private NextStepBox nextStepBox;
	@Inject
	private DropSign dropSign;
	@Inject
	private GuideOverlay guideOverlay;
	@Inject
	private DestinationOverlay destinationOverlay;
	@Inject
	private RunPrompt runPrompt;
	@Inject
	private SailingGuide sailing;
	@Inject
	private Deck deck;
	@Inject
	private Fittings fittings;
	@Inject
	private SailingOverlay sailingOverlay;
	@Inject
	private Cargo cargo;
	@Inject
	private ShoalOverlay shoal;
	@Inject
	private CourseOverlay course;
	@Inject
	private BoardOverlay boardOverlay;
	@Inject
	private YardOverlay yard;
	@Inject
	private SpotAlert spotAlert;
	@Inject
	private SpeedBoost speedBoost;
	@Inject
	private SeaOverlay sea;
	@Inject
	private CrateLabels crateLabels;
	@Inject
	private RaceLine raceLine;
	@Inject
	private MapMarks map;
	@Inject
	private DeckClicks deckClicks;
	@Inject
	private BoatHealthBox healthBox;
	@Inject
	private SkillIconManager skillIcons;
	@Inject
	private PluginManager pluginManager;
	@Inject
	private MouseManager mouseManager;
	@Inject
	private KeyManager keyManager;
	@Inject
	private BankTab bankTab;
	private PouchGuide pouch;
	private Set<Integer> wear = Set.of();
	/** Jewellery from an earlier trip that made way for that. */
	private final Set<Integer> takenOff = new HashSet<>();
	/** The plan from before the guildmaster asked for something new, while that's being worked out. */
	private View viewBefore;
	@Inject
	private TeleportClick teleportClick;
	@Inject
	private PoolGuide poolGuide;
	/** Whether a spell is what takes the player home for that. */
	private boolean homeSpell;

	private final SkillPack pack = new FarmingPack();
	/** Everything that can grow in a patch, trees first. */
	private final List<Option> crops = Stream.of(pack.options(), CropPack.options(), List.of(Hespori.SEED)).flatMap(List::stream).collect(Collectors.toList());
	private final PatchReader reader = new PatchReader(crops);
	private final Stock stock = new Stock(itemIds());
	private final Set<Integer> saplings = pack.options().stream().map(o -> o.getPlant().getItemId()).collect(Collectors.toSet());
	private final Map<Quest, QuestState> quests = new EnumMap<>(Quest.class);

	private NaspPanel panel;
	private SailingPanel sailingPanel;
	/** Skills that come down to buying things and using them up. */
	private final Map<Craft, MakePanel> makePanels = new EnumMap<>(Craft.class);
	private MakeGuide making;
	private Pages pages;
	private NavigationButton button;
	private boolean dirty;
	/** The trips worked out last, and what they were based on. */
	private List<List<Slot>> split = List.of();
	private View tripsView;
	private int tripsStock;
	private int tripsAt;
	private int ticks;
	private int plannedAt;
	/** Counts plans asked for, so a slow old one can't overwrite a newer one. */
	private volatile int request;
	private volatile View view;

	private final RunGuide guide = new RunGuide();
	private WayFinder wayFinder;
	private Mushtrees mushtrees;
	private WayFinder.Way way;
	/** How many of the jumps on the way have been made. */
	private int hopsDone;
	private volatile RunView run;
	/** Whether the last question was only about the stops around here. */
	private boolean onlyNearby;
	/** Whether that was only about what the spirit tree by the Grand Exchange goes to. */
	private boolean bySpiritTree;
	/** Whether the line goes to the seed shop in the Farming Guild. */
	private boolean toShop;
	/** Whether the line is hidden because the player is on the deck of the boat to take. */
	private boolean onDeck;
	/** Whether a pie has got the player into this part of the guild. */
	private boolean letIn;
	/** Where something died that has been brought back once already, so that's it. */
	private Slot resurrected;
	/** Whether the run is still at the bank and Grand Exchange stage, and which stop it's on. */
	private boolean packing;
	private Packing.Step packingStep;
	/** What the way to the bank was worked out with. */
	private Set<Integer> packedTeleports = Set.of();
	private boolean bankChecked;
	/** Patches that didn't fit in this trip. */
	private List<Slot> later = List.of();
	private int trip;
	private int trips;
	/** What to take out of the bank: for the run in progress, or the one that would start now. */
	private Packing packingList;
	/** What to take out for the run in progress, and when that was worked out. */
	private Packing packed;
	private int packedAt;
	/** What the player has on them to plant here, and when that was last so. */
	private Option inHand;
	private int inHandAt;
	/** When the player last had enough for the gardener to cut a tree down. */
	private int feeAt = -PAID_TICKS;
	private final BankClicks bankClicks = new BankClicks();
	private final BankClicks storeClicks = new BankClicks();
	/** How much compost to have at this stop, or -1 when it doesn't matter. */
	private int compostWanted = -1;
	private List<Visit.Step> visit = List.of();
	/** How many steps this visit had at the most. */
	private int visitTotal;
	/** With up to this many slots to spare, taking all of something is fine. */
	private static final int LEFT_OVER = 3;
	private int emptySlots = Packing.INVENTORY;
	/** How many ticks in a row there was nothing to plant here. */
	private int outFor;
	private int depositedAt = -DEPOSIT_TICKS - 1;
	/** Slots that come free by having every herb in the inventory noted, and all the fruit. */
	private int notable;
	private int notableFruit;
	private int notableCrops;
	/** Whether the line goes to the mushtree in the meadow first, and not through the swamp. */
	private boolean detour;
	/** Empty pots, buckets, vials, pie dishes and weeds in the inventory. */
	private Map<Integer, Integer> junk = Map.of();
	/** Where the player was last seen picking. */
	private Slot pickingAt;
	/** Whether the inventory was already full then. */
	private boolean pickedFull;
	/** Whether the player is on their way to use a herb on the tool leprechaun. It no longer looks picked by then. */
	private boolean handing;
	private String packingShown;
	private int bankSeenAt = -BANK_TICKS;
	/** Places that have changed since they were saved. */
	private final Set<String> unsaved = new HashSet<>();
	private int unsavedSince;
	/** The Farming XP and time when this run started, or 0 if it was put aside or the player was away. */
	private int startXp;
	private long startedAt;
	/** How the last run went, to show until the next one. */
	private String lastRun = "";
	private final ReadyWatch readyWatch = new ReadyWatch();
	private final ReadyWatch hesporiWatch = new ReadyWatch();
	private final AutoRun autoRun = new AutoRun();
	private volatile String prompt;
	private int promptUntil;
	/** Whether the message asks to start a run, as opposed to saying that one has started. */
	private volatile boolean offering;
	private String askedShown = "";
	/** Whether to go on with what the player was doing when they last played. */
	private boolean comeBack;
	private boolean wasSailing;
	/** The run as last saved, and when. */
	private String savedRun = "";
	private int savedAt;
	/** Every patch the run was started for, all trips together. */
	private Set<Slot> planned = new HashSet<>();
	/** The ones of those that are done. */
	private final Set<Slot> finished = new HashSet<>();
	/** Which account everything here is about, or null before the first login. */
	private String account;
	/** When the player logged out, in seconds, or 0 while playing. */
	private long loggedOutAt;
	private int loggedInAt;
	/** Whether the way has to be asked for again after logging back in. */
	private boolean resume;
	/** Whether Shortest Path is on. Kept, because it's drawn every frame and there are hundreds of plugins to go through. */
	private volatile boolean hasPath;

	@Provides
	NaspConfig provideConfig(ConfigManager manager)
	{
		return manager.getConfig(NaspConfig.class);
	}

	@Override
	protected void startUp()
	{
		panel = new NaspPanel((label, id) -> itemManager.getImage(id).addTo(label),
			this::showTheWay, this::setSkipped, this::setExtra, this::startRun, this::nextStop, this::snooze, this::turnOff, this::setGoal, this::pick);
		panel.setHespori(this::startHespori);
		wayFinder = new WayFinder("farming", eventBus::post, this::go);
		mushtrees = new Mushtrees(client, configManager);
		pouch = new PouchGuide(client);
		sailingPanel = new SailingPanel((label, id) -> itemManager.getImage(id).addTo(label),
			(setting, on) -> changeSailing(setting, on), this::startSailing, () -> clientThread.invokeLater(sailing::stop),
			name -> clientThread.invokeLater(() -> errand(name)), level -> changeSailing("sailingGoal", level));
		pages = new Pages(name ->
		{
			configManager.setConfiguration(NaspConfig.GROUP, "page", name);
			clientThread.invokeLater(() -> swapTo(name));
		});
		pages.add(FARMING_PAGE, panel, skillIcons.getSkillImage(Skill.FARMING));
		pages.add(SAILING_PAGE, sailingPanel, skillIcons.getSkillImage(Skill.SAILING));
		making = new MakeGuide(client, configManager, itemManager, config, bankTab, stock, eventBus, this::showMaking, this::earning, this::spells);
		for (Craft craft : Craft.values())
		{
			MakePanel page = new MakePanel((label, id) -> itemManager.getImage(id).addTo(label), craft, () -> startMaking(craft), () -> clientThread.invokeLater(making::stop),
				name -> clientThread.invokeLater(() -> making.pick(craft, name)), level -> clientThread.invokeLater(() -> making.setGoal(craft, level)), (part, on) -> clientThread.invokeLater(() -> making.wish(part, on)));
			makePanels.put(craft, page);
			pages.addEarly(craft.getLabel(), page, skillIcons.getSkillImage(craft.getSkill()));
		}
		SOON.forEach(s -> pages.addSoon(s.getName(), skillIcons.getSkillImage(s)));
		pages.open(config.page());
		sailing.begin(stock, this::showSailing);
		button = NavigationButton.builder()
			.tooltip("Not Another Skilling Plugin")
			.icon(ImageUtil.loadImageResource(getClass(), "icon.png"))
			.priority(7)
			.panel(pages)
			.build();
		clientToolbar.addNavigation(button);
		overlays().forEach(overlayManager::add);
		mouseManager.registerMouseListener(runPrompt.clicks);
		keyManager.registerKeyListener(destinationOverlay.buildKey);
		hasPath = stateOf(Helpers.SHORTEST_PATH) == Helpers.State.ON;
		clientThread.invokeLater(bankTab::start);
		clientThread.invokeLater(this::startOver);
	}

	@Override
	protected void shutDown()
	{
		request++;
		view = null;
		overlays().forEach(overlayManager::remove);
		mouseManager.unregisterMouseListener(runPrompt.clicks);
		keyManager.unregisterKeyListener(destinationOverlay.buildKey);
		clientThread.invokeLater(this::endGuide);
		clientThread.invokeLater(() ->
		{
			sailing.pause();
			making.pause();
			sailingOverlay.refresh();
			speedBoost.stop();
			raceLine.stop();
			map.stop();
		});
		clientThread.invokeLater(bankTab::stop);
		clientToolbar.removeNavigation(button);
		clientThread.invokeLater(() ->
		{
			if (account != null && account.equals(configManager.getRSProfileKey()))
			{
				saveStock();
			}
			unsaved.clear();
			stock.clear();
			quests.clear();
		});
	}

	private List<Overlay> overlays()
	{
		return Arrays.asList(itemOverlay, nextStepBox, dropSign, guideOverlay, destinationOverlay, runPrompt, sailingOverlay, boardOverlay, yard,
			spotAlert, sea, crateLabels, raceLine, shoal, course, healthBox);
	}

	View getView()
	{
		return view;
	}

	/** The run in progress, or null if there isn't one or the next stop is still being worked out. */
	RunView getRun()
	{
		return run;
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			request++;
			view = null;
			loggedOutAt = loggedOutAt == 0 ? now() : loggedOutAt;
			sailing.onLogout();
			raceLine.stop();
			showPanel();
		}
		else if (event.getGameState() == GameState.LOGGED_IN)
		{
			dirty = true;
			// This also comes after every loading screen.
			if (loggedOutAt != 0)
			{
				boolean away = now() - loggedOutAt >= AWAY_SECONDS;
				loggedOutAt = 0;
				loggedInAt = ticks;
				startedAt = 0;
				if (away)
				{
					endGuide();
					autoRun.newSession();
					bankSeenAt = ticks - BANK_TICKS;
				}
				resume = guide.isActive();
				sailing.askAgain();
				making.askAgain();
			}
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		clientThread.invokeLater(() ->
		{
			// Logging out clears this and logging back in sets it again. Only a different account starts over.
			String now = configManager.getRSProfileKey();
			if (now != null && !now.equals(account))
			{
				startOver();
			}
		});
	}

	@Subscribe
	public void onPluginChanged(PluginChanged event)
	{
		String name = event.getPlugin().getName();
		if (name.equals(Helpers.SHORTEST_PATH))
		{
			hasPath = stateOf(name) == Helpers.State.ON;
		}
		if (name.equals(Helpers.SHORTEST_PATH) || name.equals(Helpers.TIME_TRACKING))
		{
			clientThread.invokeLater(() ->
			{
				// Asks for the way again, now that there's someone to answer.
				resume |= event.isLoaded() && guide.isActive();
				sailing.askAgain();
				making.askAgain();
				showPanel();
			});
		}
	}

	private Helpers.State stateOf(String name)
	{
		for (Plugin plugin : pluginManager.getPlugins())
		{
			if (name.equals(plugin.getName()))
			{
				return pluginManager.isPluginActive(plugin) ? Helpers.State.ON : Helpers.State.OFF;
			}
		}
		return Helpers.State.MISSING;
	}

	/** Whether there's anyone to work out and draw the way. */
	boolean hasShortestPath()
	{
		return hasPath;
	}

	@Subscribe
	public void onPluginMessage(PluginMessage message)
	{
		wayFinder.onMessage(message);
		sailing.onMessage(message);
		making.onMessage(message);
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		if (event.getSkill() == Skill.SAILING)
		{
			sailing.onXp(client.getSkillExperience(Skill.SAILING));
			cargo.onXp();
		}
		if (event.getSkill() == pack.skill() || event.getSkill() == Skill.SAILING || event.getSkill() == Skill.HUNTER)
		{
			dirty = true;
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		// What's saved for an account is our own bookkeeping, and nothing the player changed.
		boolean setting = event.getGroup().equals(NaspConfig.GROUP) && event.getProfile() == null;
		if (setting && event.getKey().startsWith("sail"))
		{
			clientThread.invokeLater(sailing::refresh);
		}
		// Those are about which page is open and about Sailing, so the farming plan stays the same.
		boolean ours = setting && !event.getKey().equals("page") && !event.getKey().startsWith("sail");
		if (ours || event.getGroup().equals(TIME_TRACKING))
		{
			clientThread.invokeLater(() ->
			{
				dirty = true;
				if (ours && "false".equals(event.getNewValue()))
				{
					drop(event.getKey());
				}
			});
		}
	}

	/** Takes what was just switched off out of the run that's going on, apart from what a contract needs. */
	private void drop(String switchedOff)
	{
		List<Slot> gone = new ArrayList<>(switchedOff.equals(Extra.TREES.key) ? pack.slots()
			: switchedOff.equals(Extra.HERBS.key) ? CropPack.herbPatches() : switchedOff.equals(Extra.BIRD_HOUSES.key) ? BirdHouses.slots() : List.of());
		gone.remove(view == null ? null : view.contract);
		drop(gone);
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		read(event.getContainerId(), event.getItemContainer().getItems());
		cargo.read(event.getContainerId(), event.getItemContainer().getItems(), sailing.getCargo());
	}

	private void read(int id, Item[] all)
	{
		String place = id == InventoryID.BANK ? BANK : id == InventoryID.SEED_VAULT ? VAULT : id == InventoryID.INV ? BAG
			: id == InventoryID.WORN ? WORN : null;
		if (place == null)
		{
			return;
		}
		Map<Integer, Integer> items = new HashMap<>();
		Map<Integer, Integer> notes = new HashMap<>();
		int used = 0;
		for (Item item : all)
		{
			// What's left behind in a bank for an item that's gone counts as one of it, but it isn't.
			if (item.getId() > 0 && item.getQuantity() > 0 && itemManager.getItemComposition(item.getId()).getPlaceholderTemplateId() <= 0)
			{
				used++;
				int real = itemManager.canonicalize(item.getId());
				boolean uselessNote = place.equals(BAG) && isUselessNote(item.getId());
				(uselessNote || place.equals(BAG) && isNotedCompost(item.getId()) ? notes : items).merge(real, item.getQuantity(), Integer::sum);
			}
		}
		boolean onPlayer = place.equals(BAG) || place.equals(WORN);
		if (items.isEmpty() && !onPlayer && !(place.equals(VAULT) && stock.total(VAULT).size() == 1 && client.getWidget(InterfaceID.SeedVault.UNIVERSE) != null))
		{
			// Closing the bank can report it as empty for a moment. Taking the last seeds out of the vault leaves that empty for real.
			return;
		}
		if (place.equals(BANK))
		{
			bankSeenAt = ticks;
			sailing.sawBank();
		}
		boolean changed = onPlayer ? stock.set(place, items) : stock.setAll(place, items);
		if (place.equals(BAG))
		{
			changed |= stock.set(NOTES, notes);
			emptySlots = Packing.INVENTORY - used;
			notable = notable(all, this::isGrimy);
			notableFruit = notable(all, FRUIT::contains);
			notableCrops = notable(all, CropPack::isPickedCrop);
			Map<Integer, Integer> plain = Arrays.stream(all).filter(i -> i.getId() > 0 && itemManager.canonicalize(i.getId()) == i.getId())
				.collect(Collectors.toMap(Item::getId, Item::getQuantity, Integer::sum));
			making.setCarried(plain, emptySlots);
			sailing.setBag(plain);
			// Notes of them have another number.
			junk = Arrays.stream(all).map(Item::getId).filter(Errand.JUNK::contains).collect(Collectors.toMap(i -> i, i -> 1, Integer::sum));
		}
		if (changed)
		{
			dirty = true;
			if (!onPlayer)
			{
				unsaved.add(place);
				unsavedSince = ticks;
			}
		}
	}

	/** Herbs or fruit of a kind go in one slot as notes, and in none if there's a pile of them already. */
	private int notable(Item[] items, IntPredicate kind)
	{
		Map<Integer, Integer> herbs = new HashMap<>();
		Set<Integer> piles = new HashSet<>();
		for (Item item : items)
		{
			int real = item.getId() > 0 ? itemManager.canonicalize(item.getId()) : -1;
			if (real > 0 && real != item.getId())
			{
				piles.add(real);
			}
			else if (real > 0 && kind.test(real))
			{
				herbs.merge(real, 1, Integer::sum);
			}
		}
		return herbs.entrySet().stream().mapToInt(e -> e.getValue() - (piles.contains(e.getKey()) ? 0 : 1)).sum();
	}

	/** Whether this was picked and can be used on the tool leprechaun. Notes of it already have been. */
	boolean isNotable(int item)
	{
		RunView now = run;
		boolean crops = now != null && now.errand != null && (now.errand.what.equals(Errand.CROPS) || now.errand.what.equals(Errand.BERRIES));
		return item > 0 && itemManager.canonicalize(item) == item && (crops ? CropPack.isPickedCrop(item) : FRUIT.contains(item) || isGrimy(item));
	}

	boolean isGrimy(int item)
	{
		String name = itemManager.getItemComposition(item).getName();
		return name != null && name.startsWith("Grimy ");
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		ticks++;
		if ((quests.isEmpty() && client.getGameState() == GameState.LOGGED_IN) || ticks % REREAD_TICKS == 0)
		{
			readQuests();
			dirty = true;
		}
		if (ticks - unsavedSince >= SAVE_TICKS)
		{
			saveStock();
		}
		if (dirty && ticks - plannedAt >= REPLAN_TICKS)
		{
			dirty = false;
			plannedAt = ticks;
			replan();
		}
		if (resume && view != null)
		{
			resume();
		}
		if (guide.isActive())
		{
			wayFinder.onTick();
			if (mushtrees.look())
			{
				findOtherWay();
			}
			followPool();
			followRun();
		}
		saveRun(false);
		comeBack();
		if (wasSailing && !sailing.isOn())
		{
			// Done sailing, so whatever was waiting can go ahead.
			autoRun.newSession();
		}
		wasSailing = sailing.isOn();
		offerRun();
		if (account != null && !autoRun.getState().equals(askedShown))
		{
			askedShown = autoRun.getState();
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, ASKED, autoRun.save(now()));
		}
		if (client.getGameState() == GameState.LOGGED_IN)
		{
			making.onTick();
			if (!guide.isActive())
			{
				guideOverlay.refresh();
			}
			if (fittings.refresh())
			{
				sailing.refresh();
			}
			cargo.onTick();
			String part = sailing.takeNews();
			if (part != null)
			{
				spotAlert.say("You can build your " + part + " now", "You have everything for it. It's in the side panel");
			}
			sailing.onTick(SAILING_PAGE.equals(config.page()));
			deck.refresh();
			speedBoost.onTick();
			sea.refresh();
			raceLine.refresh();
			shoal.refresh();
			map.refresh();
		}
		refreshBankTab();
		sailingOverlay.refresh();
	}

	/** Saves what's in the bank and seed vault. That's a lot of text, so it waits until the player is done moving things. */
	private void saveStock()
	{
		unsaved.forEach(place -> configManager.setRSProfileConfiguration(NaspConfig.GROUP, place, stock.save(place)));
		unsaved.clear();
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		speedBoost.onChat(event, this);
		sailing.onChat(event);
		if (event.getType() == ChatMessageType.GAMEMESSAGE)
		{
			making.onChat(event.getMessage());
		}
		if ((event.getType() == ChatMessageType.GAMEMESSAGE || event.getType() == ChatMessageType.SPAM) && event.getMessage().contains("already resurrected these crops"))
		{
			resurrected = guide.getCurrent();
		}
		Hop next = guide.isActive() ? getNextHop() : null;
		if (next != null && mushtrees.onChat(event.getMessage(), next.getChoices()))
		{
			findOtherWay();
		}
		raceLine.onChat(event);
	}

	/** Everyone on a boat who isn't a player is crew. */
	@Subscribe
	public void onOverheadTextChanged(OverheadTextChanged event)
	{
		if (!(event.getActor() instanceof NPC) || event.getActor().getWorldView().isTopLevel())
		{
			return;
		}
		if (sailing.isAboard() && event.getActor().getWorldView() == client.getLocalPlayer().getWorldView() && cargo.hear(event.getOverheadText()) && config.sailFinds())
		{
			spotAlert.say("Your cargo hold is full", "Your crew can't store any more salvage");
		}
		if (config.sailQuiet())
		{
			event.getActor().setOverheadText("");
			event.getActor().setOverheadCycle(0);
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		deck.onClick(event);
		if (event.getMenuOption() != null && event.getMenuOption().startsWith("Deposit") && Deck.isHold(event.getId()))
		{
			cargo.onPut();
		}
		NPC person = event.getMenuEntry().getNpc();
		handing = event.getMenuAction() == MenuAction.WIDGET_TARGET_ON_NPC && person != null && GuideOverlay.LEPRECHAUN.equalsIgnoreCase(person.getName());
		Widget spot = event.getWidget();
		Packing.Line line = spot == null || spot.getId() != InterfaceID.Bankmain.ITEMS ? null : lineFor(spot.getItemId());
		if (line != null)
		{
			bankClicks.click(line.need.getItemId(), event.getMenuOption(), line.need.getQuantity() - line.toTake, ticks);
		}
		if ("Remove".equals(event.getMenuOption()) && spot == null)
		{
			making.onRemove(event.getId(), Text.removeTags(event.getMenuTarget()));
		}
		if (event.getMenuOption() != null && event.getMenuOption().startsWith("Deposit"))
		{
			depositedAt = ticks;
		}
		if (isTakingCompost(event.getMenuEntry()))
		{
			storeClicks.click(ItemID.BUCKET_ULTRACOMPOST, event.getMenuOption(), carriedCompost(), ticks);
		}
	}

	/** After the swaps the player set up themselves, so this one ends up on top. */
	@Subscribe(priority = -1)
	public void onPostMenuSort(PostMenuSort event)
	{
		if (config.sailClicks())
		{
			deckClicks.sort();
		}
		if (bankTab.isActive())
		{
			teleportClick.nothing(InterfaceID.Bankmain.ITEMS, this::isLeftAlone);
		}
		else if (bankTab.isBankOpen() && config.leftClickTeleports())
		{
			// Anywhere else in the bank it's only the clicks right after the last one that was needed.
			teleportClick.nothing(InterfaceID.Bankmain.ITEMS, this::isComing);
		}
		if (compostWanted >= 0 && run != null)
		{
			if (config.leftClickTeleports())
			{
				sortStore();
			}
			teleportClick.nothing(e -> isTakingCompost(e) && isTooMuch(e.getOption()));
		}
		if (!config.leftClickTeleports())
		{
			return;
		}
		if (bankTab.isBankOpen())
		{
			Widget spot = topWidget();
			int missing = spot == null || spot.getId() != InterfaceID.Bankmain.ITEMS ? 0 : missing(spot.getItemId());
			teleportClick.take("Withdraw", missing, missing == 0 ? 0 : mostOf(spot, missing));
		}
		// What comes later ends up on top.
		if (sailing.isGuiding())
		{
			deckClicks.next(teleportClick);
		}
		Hop next = getNextHop();
		teleportClick.swap(next);
		if (making.isBuilding())
		{
			teleportClick.build();
		}
		if (making.isMaking())
		{
			sortMaking(making.getView(), making.getStation());
		}
		if (making.isBuilding() && !making.isBrewing())
		{
			teleportClick.noSearching();
		}
		if (pouch.getStep() == PouchGuide.Step.OPEN)
		{
			teleportClick.item(InterfaceID.BANKSIDE, "Configure", Revival.POUCHES::contains);
		}
		String teller = bankTab.isBankOpen() ? null : getTeller();
		if (teller != null)
		{
			teleportClick.swap(n -> true, teller);
			teleportClick.object("booth", teller::equals);
		}
		if (!wear.isEmpty())
		{
			teleportClick.wear(wear::contains);
		}
		RunView now = run;
		if (now != null)
		{
			if (!bankTab.isBankOpen() && now.packing == null)
			{
				teleportClick.item(InterfaceID.INVENTORY, "Drop", i -> getDropping() != null && Errand.JUNK.contains(i));
			}
			sortAtStop(now);
		}
		if (next != null && next.getFairyCode() != null)
		{
			teleportClick.fairyRing(next.getFairyCode());
		}
	}

	/** Left clicks for where things are made: what goes in, the oven or the anvil, and building and removing furniture. */
	private void sortMaking(MakeView now, TileObject station)
	{
		// Grapes would be eaten and bones buried.
		teleportClick.item(InterfaceID.INVENTORY, "Use", i -> now.now().recipe.getInputs().stream().anyMatch(s -> s.getItemId() == i));
		if (station != null && now.craft.getStation() != null)
		{
			teleportClick.object(now.craft.getStation().toLowerCase(Locale.ENGLISH), o -> o.equals("Cook") || o.equals("Smith"));
		}
		NPC person = making.getPerson();
		if (person != null)
		{
			teleportClick.swap(n -> n == person, now.now().recipe.isContract() ? "Contract" : "Talk-to");
		}
		if (now.now().recipe.isContract())
		{
			teleportClick.object(i -> station != null && i == station.getId(), WORKING::contains);
		}
		// Making tea goes by the game's own clicks.
		else if (station != null && now.craft.isAtHome() && !making.isBrewing())
		{
			if (Room.DOORS.contains(station.getId()))
			{
				teleportClick.door(station.getLocalLocation());
				return;
			}
			// Some take up two spots next to each other.
			teleportClick.object(i -> i == station.getId() || now.now().recipe.getSpots().contains(i), now.craft != Craft.CONSTRUCTION ? "Home"::equals : now.now().recipe.isTeleport() && now.now().recipe.getSpots().contains(station.getId()) ? "Configuration"::equals : now.now().recipe.isForHouse() && !now.now().recipe.getOthers().contains(station.getId()) && !now.now().recipe.getRoom().equals(Room.KITCHEN.getLabel()) ? KEEPING::contains : BUILDING::contains);
		}
	}

	/** What the mouse is on in a window, or null. */
	private Widget topWidget()
	{
		MenuEntry top = teleportClick.top();
		return top == null ? null : top.getWidget();
	}

	/** In the tool leprechaun's window, a click puts in everything and takes out just enough, whatever amount is chosen. */
	private void sortStore()
	{
		MenuEntry top = teleportClick.top();
		if (top != null && isTakingCompost(top))
		{
			teleportClick.take("Remove", storeClicks.missing(ItemID.BUCKET_ULTRACOMPOST, compostWanted, carriedCompost(), ticks), storedCompost());
		}
		getVisit().stream().filter(v -> v.spot == InterfaceID.FarmingToolsSide.ULTRACOMPOST || v.spot == InterfaceID.FarmingToolsSide.BUCKET).forEach(v -> teleportClick.window(v.spot, "Store-All"));
	}

	/** Left clicks for whoever or whatever is next at a stop. */
	private void sortAtStop(RunView now)
	{
		NPC person = guideOverlay.getGardener();
		if (now.isAtLeprechaun())
		{
			teleportClick.swap(n -> GuideOverlay.LEPRECHAUN.equalsIgnoreCase(n.getName()), "Exchange");
			if (now.isNoting())
			{
				teleportClick.item(InterfaceID.INVENTORY, "Use", this::isNotable);
			}
		}
		else if (now.isPaying())
		{
			int id = FarmingPack.gardener(now.stop);
			teleportClick.swap(n -> person != null ? n == person : id > 0 && Scenery.isNpc(n, id), "Pay");
		}
		else if (now.seller != null)
		{
			teleportClick.swap(n -> n == person, "Trade");
			teleportClick.buy(now.getWanted());
		}
		else if (now.arrived && now.first == null && now.step == RunGuide.Step.TALK)
		{
			teleportClick.swap(n -> CropPack.JANE_IDS.stream().anyMatch(id -> Scenery.isNpc(n, id)), "Contract");
		}
		else if (now.arrived && now.step == RunGuide.Step.RESET)
		{
			teleportClick.object("birdhouse", "Reset"::equals);
		}
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() == InterfaceID.BANKMAIN)
		{
			bankTab.offerAgain();
		}
	}

	/** Whether an item in the inventory is a note for something that can't be planted like that. */
	boolean isUselessNote(int item)
	{
		int real = itemManager.canonicalize(item);
		return real != item && saplings.contains(real);
	}

	/** What still has to come out of the bank, or null when the bank is closed and there's no packing to do. */
	Packing getPackingList()
	{
		return packingList;
	}

	PoolGuide getPoolGuide()
	{
		return poolGuide;
	}

	/** Works out whether to have a drink at home on the way to the next stop. */
	private void followPool()
	{
		RunView now = run;
		boolean going = stamina(stock.total(BAG, WORN)) == Stamina.POOL && now != null && now.packing == null && !now.arrived;
		boolean home = now != null && Scenery.isAtHome(client);
		Set<Integer> ways = Teleport.itemsFor(PoolGuide.HOME.getWays());
		homeSpell = going && stock.total(BAG, WORN).keySet().stream().noneMatch(ways::contains) && stock.total(BAG).containsKey(runePouch()) && spells().canCast(Teleport.HOUSE_TAB);
		poolGuide.refresh(going ? now.next : null, way == null ? 0 : way.tiles, home,
			homeSpell || stock.total(BAG, WORN).keySet().stream().anyMatch(ways::contains));
		// Sent through it by Shortest Path, so it's the player's own.
		if (home && poolGuide.hasPool() && way != null && way.travel.stream().anyMatch(h -> Scenery.isHouse(h.to)) && configManager.getRSProfileConfiguration(NaspConfig.GROUP, POOL) == null)
		{
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, POOL, true);
		}
	}

	/** What to ask for at a bank or the Exchange right now, whichever skill is being guided, or null when there's nothing to get. */
	String getTeller()
	{
		RunView now = run;
		boolean buying = making.isGuiding() ? making.isBuying() : now != null && now.packing != null && now.packing.getStep() == Packing.Step.BUY;
		boolean fetching = making.isGuiding() ? making.isFetching() : now != null ? now.packing != null || now.fetching : sailing.isGuiding() && sailing.isFetching();
		return buying ? EXCHANGE : fetching ? "Bank" : null;
	}

	/** Whether the player is running low on the way somewhere with a stamina potion in their inventory. */
	boolean shouldDrink()
	{
		RunView stop = run;
		WayFinder.Way road = making.isGuiding() ? making.getWay() : way;
		boolean going = making.isGuiding() ? road != null : stop != null && !stop.arrived;
		return going && (road == null || !road.found || road.tiles >= Stamina.NEARLY_THERE) && client.getEnergy() < Stamina.LOW && client.getVarbitValue(VarbitID.STAMINA_ACTIVE) == 0
			&& stock.total(BAG).keySet().stream().anyMatch(Stamina.allItems()::contains);
	}

	/** Whether the player is on the path to the patch in the Troll Stronghold: trolls throw rocks at whoever runs there from Trollheim. */
	boolean isRocky()
	{
		RunView now = run;
		return now != null && now.packing == null && !now.arrived && now.next == null && now.stop.getPlace().startsWith("Troll Stronghold") && way != null && way.found && way.tiles >= Stamina.NEARLY_THERE;
	}

	/** What to drop while walking to the next stop, in words, or null. */
	String getLitter()
	{
		RunView now = run;
		return now == null || now.packing != null || now.arrived && now.step != RunGuide.Step.CHECK || junk.isEmpty() ? null : Errand.junk(junk.keySet());
	}

	/** What to drop now, on the way or to make room at a patch, in words, or null. */
	String getDropping()
	{
		RunView now = run;
		return now != null && now.isDropping() && !junk.isEmpty() ? Errand.junk(junk.keySet()) : getLitter();
	}

	boolean isBankOpen()
	{
		return bankTab.isBankOpen();
	}

	boolean isBankTabShowing()
	{
		return bankTab.isActive();
	}

	RunItemOverlay getItemOverlay()
	{
		return itemOverlay;
	}

	private void pointOutItems()
	{
		itemOverlay.refresh(stock.total(BAG).keySet(), stock.total(WORN).keySet());
	}

	/** Shows what to take in the bank, but only while the player is being guided. */
	private void refreshBankTab()
	{
		if (making.isGuiding())
		{
			clearPacking();
			packingList = bankTab.isBankOpen() && !making.isBuying() ? making.getPacking() : null;
			pointOutItems();
			bankTab.refresh(packingList, this::isWrongWay, packingList != null && making.isFetching() && config.openBankTab());
			return;
		}
		if (sailing.isGuiding())
		{
			clearPacking();
			boolean open = bankTab.isBankOpen();
			packingList = open ? sailing.getPacking() : null;
			pointOutItems();
			bankTab.refresh(packingList, this::isWrongWay,
				open && sailing.isFetching() && config.openBankTab() && packingList.getStep() == Packing.Step.TAKE);
			return;
		}
		View now = view;
		// One more look right after the bank closes, for what went in just before that.
		if (now != null && guide.isActive() && (packing || bankTab.isBankOpen() || packingList != null))
		{
			checkPacked(now);
		}
		if (now == null || !guide.isActive() || !(packing || bankTab.isBankOpen()))
		{
			clearPacking();
			pointOutItems();
			bankTab.refresh(null, this::isWrongWay, false);
			return;
		}
		List<Slot> patches = guide.getLeft();
		packingList = packed;
		wear = bankTab.isBankOpen() ? toWear(packingList) : Set.of();
		Packing fill = followPouch(now, patches);
		packingList = fill == null ? packingList : fill;
		pointOutItems();
		bankTab.refresh(patches.isEmpty() ? null : packingList, this::isWrongWay,
			(packing || fill != null || run != null && run.fetching) && config.openBankTab() && packingList.isTakingOut());
	}

	/** Works out what to take out, unless that's been done this tick. If something for this trip has gone back in the bank, it's back to packing. */
	private void checkPacked(View now)
	{
		if (packed != null && packedAt == ticks)
		{
			return;
		}
		Packing before = packedAt == ticks - 1 ? packed : null;
		packed = packingFor(now, guide.getLeft(), !packing || bankChecked, true);
		packedAt = ticks;
		if (!packing && before != null && packed.isPutBack(before))
		{
			guide.holdOff();
			packing = true;
			packingStep = null;
			bankChecked = true;
			followPacking();
		}
	}

	/** Forgets what to take out, what to put on and what goes in the rune pouch. */
	private void clearPacking()
	{
		packingList = null;
		wear = Set.of();
		takenOff.clear();
		pouch.stop();
	}

	private List<List<Slot>> dueTrips(View now)
	{
		if (now != tripsView || stock.getVersion() != tripsStock || ticks - tripsAt >= TRIPS_TICKS)
		{
			tripsView = now;
			tripsStock = stock.getVersion();
			tripsAt = ticks;
			split = splitDue(now);
		}
		return split;
	}

	private List<List<Slot>> splitDue(View now)
	{
		return tripsFor(now, now.patches.entrySet().stream().filter(e -> e.getValue().isDue()).map(Map.Entry::getKey).collect(Collectors.toList()));
	}

	/** Splits patches into trips that each fit in one inventory, teleports and all. */
	private List<List<Slot>> tripsFor(View now, List<Slot> patches)
	{
		List<Slot> ordered = Teleport.inOrder(patches);
		if (patches.stream().anyMatch(BirdHouses::isHouse))
		{
			// Last, so if the nests don't fit next to everything else, only this gets a trip of its own.
			ordered.sort(Comparator.comparing(s -> Teleport.areaOf(s).equals(BirdHouses.AREA)));
		}
		// The same patches come by many times.
		Map<List<Slot>, Packing> packed = new HashMap<>();
		BiPredicate<List<Slot>, Integer> fits = (t, spare) -> packed.computeIfAbsent(List.copyOf(t), some -> packingFor(now, some, true)).isFitting(spare);
		List<List<Slot>> trips = Packing.trips(ordered, Teleport::areaOf, t -> fits.test(t, Packing.SPARE));
		// The nests need whatever room there is, so nothing gets moved to that trip.
		List<List<Slot>> nesting = ordered.stream().anyMatch(BirdHouses::isHouse) ? trips.subList(trips.size() - 1, trips.size()) : List.of();
		List<List<Slot>> even = Packing.even(trips.subList(0, trips.size() - nesting.size()), Teleport::areaOf, fits);
		return Stream.concat(even.stream(), nesting.stream()).collect(Collectors.toList());
	}

	/** Buckets only do something at a patch when they aren't notes, but the tool leprechaun takes those too. */
	private boolean isNotedCompost(int item)
	{
		return item != ItemID.BUCKET_ULTRACOMPOST && itemManager.canonicalize(item) == ItemID.BUCKET_ULTRACOMPOST;
	}

	private boolean hasBottomlessBucket()
	{
		return stock.total(BAG, BANK).getOrDefault(ItemID.BOTTOMLESS_COMPOST_BUCKET_FILLED, 0) > 0;
	}

	/** Whether the tool leprechaun keeps a bottomless bucket with some compost in it. */
	private boolean storesBottomlessBucket()
	{
		return client.getVarbitValue(VarbitID.FARMING_TOOLS_BOTTOMLESS_BUCKET_QUANTITY) > 0;
	}

	private int carriedCompost()
	{
		return stock.total(BAG).getOrDefault(ItemID.BUCKET_ULTRACOMPOST, 0);
	}

	/** How much the tool leprechaun keeps. */
	private int storedCompost()
	{
		return client.getVarbitValue(VarbitID.FARMING_TOOLS_ULTRACOMPOST);
	}

	/** Whether this takes ultracompost out of the tool leprechaun's window. */
	private static boolean isTakingCompost(MenuEntry entry)
	{
		return entry.getWidget() != null && WidgetUtil.componentToInterface(entry.getWidget().getId()) == WidgetUtil.componentToInterface(InterfaceID.FarmingTools.FRAME)
			&& entry.getOption() != null && entry.getOption().startsWith("Remove-") && entry.getTarget() != null && Text.removeTags(entry.getTarget()).equals("Ultracompost");
	}

	/** Whether the player has all the compost there's a use or room for, or would get more than that by taking all of it. */
	private boolean isTooMuch(String option)
	{
		int carried = carriedCompost();
		return carried >= compostWanted || storeClicks.isEnough(ItemID.BUCKET_ULTRACOMPOST, compostWanted, ticks)
			|| option.startsWith("Remove-All") && carried + storedCompost() > compostWanted;
	}

	/** What matters for a visit to the tool leprechaun. */
	private Errand.Bag bag()
	{
		Map<Integer, Integer> carried = stock.total(BAG);
		Errand.Bag bag = new Errand.Bag();
		bag.empty = emptySlots;
		bag.notable = isOffTree(guide.getStep()) ? notableFruit : notable;
		bag.junk = junk;
		bag.dropping = run != null && run.isDropping();
		bag.compost = CropPack.COMPOST.stream().mapToInt(c -> carried.getOrDefault(c, 0)).sum();
		bag.notedCompost = stock.total(NOTES).getOrDefault(ItemID.BUCKET_ULTRACOMPOST, 0);
		bag.sack = CropPack.herbSack(carried, Map.of()) != -1;
		bag.stored = storedCompost();
		bag.bottomless = storesBottomlessBucket();
		return bag;
	}

	/** Whether this step gives fruit or bark. */
	private static boolean isOffTree(RunGuide.Step step)
	{
		return step == RunGuide.Step.FRUIT || step == RunGuide.Step.BARK;
	}

	/** What the tool leprechaun is needed for at this stop, or null. */
	private Errand errandAt(Slot stop, String tool)
	{
		Widget window = client.getWidget(InterfaceID.FarmingTools.FRAME);
		boolean open = window != null && !window.isHidden();
		int chosen = open ? chosenAmount() : -1;
		Set<String> swaps = swaps(open);
		visit = tool == null ? List.of() : Visit.steps(List.of(), tool, hasEmptyBuckets(), open, chosen, swaps);
		RunGuide.Step step = guide.getStep();
		if (step == RunGuide.Step.TALK)
		{
			Errand.Bag bag = bag();
			bag.notable = Math.max(notable, notableCrops);
			boolean reward = client.getVarbitValue(VarbitID.FARMGUILD_CONTRACT_COMPLETE) > 0;
			Errand room = !reward || bag.empty > 0 ? null : Errand.forReward(bag, notableCrops >= notable ? Errand.CROPS : "a herb");
			visit = room == null || room.kind != Errand.Kind.NOTE ? List.of() : Visit.steps(List.of(room), null, false, open, chosen, swaps);
			return room;
		}
		boolean herbs = stop.getKind().equals(CropPack.HERB);
		boolean composted = CropPack.isComposted(stop.getKind()) || step == RunGuide.Step.COMPOST;
		Errand.Moment moment = step == RunGuide.Step.DONE || isContractOver(stop) ? Errand.Moment.LEAVING : step == RunGuide.Step.COMPOST ? Errand.Moment.COMPOSTING
			: step == RunGuide.Step.PICK || isOffTree(step) || step == RunGuide.Step.CLEAR && composted && emptySlots == 0 ? Errand.Moment.PICKING : Errand.Moment.PLANTING;
		if (BirdHouses.isHouse(stop) && step == RunGuide.Step.RESET)
		{
			return Errand.clear(bag());
		}
		// The nests need the room that herbs and fruit take up, and there's no leprechaun by the bird houses.
		List<Slot> after = guide.getLeft().stream().filter(s -> !s.equals(stop)).collect(Collectors.toList());
		boolean nesting = step == RunGuide.Step.DONE && !stop.getKind().equals(CropPack.CONTRACT) && after.stream().anyMatch(BirdHouses::isHouse)
			&& after.stream().allMatch(s -> Teleport.areaOf(s).equals(BirdHouses.AREA));
		// So does the next stop, and he's here now.
		nesting |= step == RunGuide.Step.DONE && !composted && !after.isEmpty() && notableFruit > 1 && isNear(stop)
			&& leprechaun(stop) != null;
		boolean bark = stop.getKind().equals(FarmingPack.CELASTRUS);
		if (!isNear(stop) || !(composted || nesting || isOffTree(step)) || (tool != null && emptySlots > 0))
		{
			return null;
		}
		int next = nesting ? 1 : (int) after.stream().filter(s -> CropPack.isComposted(s.getKind())).count();
		// Cabbages and the like fill up the inventory just as well, before the guildmaster and the patches after her.
		boolean crops = !herbs && !nesting && moment == Errand.Moment.LEAVING;
		if (crops && emptySlots == 0 && after.contains(CropPack.JANE))
		{
			next = Math.max(1, next);
		}
		Errand.Bag bag = bag();
		boolean fruit = isOffTree(step) || (nesting && (herbs || !composted) && notableFruit > notable) || bark && step == RunGuide.Step.COMPOST;
		if (nesting)
		{
			bag.notable = Math.max(notable, notableFruit);
			bag.sack &= !fruit;
		}
		if (composted && !herbs && !isOffTree(step))
		{
			bag.notable = bark ? notableFruit : notableCrops;
			bag.sack = false;
		}
		bag.ahead = after.stream().mapToInt(this::gives).max().orElse(0);
		bag.harvest = step == RunGuide.Step.FRUIT ? Errand.FRUIT : herbs && bag.sack ? 1 : Errand.HARVEST;
		NPC leprechaun = leprechaun(stop);
		bag.beside = leprechaun != null && isNear(leprechaun.getWorldLocation(), 2);
		bag.fresh = moment == Errand.Moment.PICKING && !stop.equals(pickingAt);
		pickingAt = moment == Errand.Moment.PICKING ? stop : null;
		// The last herb arrives a tick before the patch looks empty, and that one can wait until there's something planted.
		boolean fullBefore = pickedFull;
		pickedFull = moment == Errand.Moment.PICKING && bag.empty == 0;
		if (pickedFull && !fullBefore)
		{
			return null;
		}
		if (bark && !after.isEmpty())
		{
			next = Math.max(1, next);
		}
		String picked = fruit ? bark ? "the bark" : "the fruit" : herbs || (nesting && !composted) ? "a herb" : stop.getKind().equals(CropPack.BUSH) ? Errand.BERRIES : Errand.CROPS;
		boolean noting = herbs || nesting || crops || bark;
		compostWanted = Errand.wanted(bag, moment, next);
		Errand errand = Errand.next(bag, moment, picked, noting, next, open);
		visit = Visit.steps(Errand.plan(bag, moment, picked, noting, next, open), tool, hasEmptyBuckets(), open, chosen, swaps);
		// He's right here, so what else was picked can go too. Not once the player goes on picking.
		int rest = fruit ? notable : notableFruit;
		if (errand == null && run != null && run.isNoting() && step != RunGuide.Step.DONE && !open && rest > 1 && (fruit ? notableFruit : notable) == 0)
		{
			errand = Errand.also(fruit ? "a herb" : "the fruit");
			visit = Visit.steps(List.of(errand), null, false, false, chosen, swaps);
		}
		return errand;
	}

	private NPC leprechaun(Slot stop)
	{
		return Scenery.findNamed(client, WayFinder.tile(stop), n -> n.equalsIgnoreCase(GuideOverlay.LEPRECHAUN));
	}

	/** Which of the four amounts is chosen in the tool leprechaun's window: the one that looks different from the others. -1 if none does. */
	private int chosenAmount()
	{
		int[] amounts = {InterfaceID.FarmingTools.QUANTITY_1, InterfaceID.FarmingTools.QUANTITY_5, InterfaceID.FarmingTools.QUANTITY_X, InterfaceID.FarmingTools.QUANTITY_ALL};
		List<List<Integer>> looks = IntStream.of(amounts).mapToObj(client::getWidget)
			.map(w -> w == null ? List.<Integer>of() : Stream.concat(Stream.of(w), DestinationOverlay.children(w).stream()).map(Widget::getSpriteId).collect(Collectors.toList()))
			.collect(Collectors.toList());
		return new HashSet<>(looks).size() != 2 ? -1 : IntStream.range(0, amounts.length).filter(i -> Collections.frequency(looks, looks.get(i)) == 1).map(i -> amounts[i]).findFirst().orElse(-1);
	}

	/** What a left click can do in the tool leprechaun's window without setting the amount first. Until that's open, it's assumed to be all of it. */
	private Set<String> swaps(boolean open)
	{
		return !config.leftClickTeleports() ? Set.of() : !open ? Set.of("Store-All", "Remove-1", "Remove-5", "Remove-All")
			: IntStream.of(InterfaceID.FarmingTools.ULTRACOMPOST, InterfaceID.FarmingToolsSide.ULTRACOMPOST).mapToObj(client::getWidget)
				.filter(w -> w != null && w.getActions() != null).flatMap(w -> Arrays.stream(w.getActions())).filter(Objects::nonNull).collect(Collectors.toSet());
	}

	/** What to click at the tool leprechaun, in order. Empty if he isn't needed. */
	List<Visit.Step> getVisit()
	{
		RunView now = run;
		return now != null && now.isAtLeprechaun() ? visit : List.of();
	}

	/** What number the first of those has, so they go on counting while they're done. */
	int getVisitNumber()
	{
		List<Visit.Step> steps = getVisit();
		return !steps.isEmpty() && steps.get(0).text.equals(Visit.OPEN) ? 0 : Math.max(1, visitTotal - steps.size() + 1);
	}

	/** Which of those is next: his own turn comes once a herb has been picked to use on him. */
	int getVisitStep()
	{
		return getVisit().size() == 2 && run.isNoting() && (client.isWidgetSelected() || handing) ? 1 : 0;
	}

	/** Whether a herb has to be clicked before the tool leprechaun, so he shouldn't look like the next thing to click. */
	boolean isHerbFirst()
	{
		return getVisit().size() == 2 && run.isNoting() && getVisitStep() == 0;
	}

	private Packing packingFor(View now, List<Slot> patches, boolean checked)
	{
		return packingFor(now, patches, checked, false);
	}

	private static List<Option> planting(View now, Stream<Slot> patches, Map<Integer, Integer> atHand)
	{
		return patches.map(s -> now.planting.get(s.getKey())).filter(o -> o != null).map(o -> CropPack.orCoins(o, atHand)).collect(Collectors.toList());
	}

	/** @param going whether the player is getting ready right now, and may need a way to the Exchange as well */
	private Packing packingFor(View now, List<Slot> patches, boolean checked, boolean going)
	{
		Map<Integer, Integer> atHand = stock.total(BAG, NOTES, WORN, BANK);
		List<Option> planting = planting(now, patches.stream(), atHand);
		Map<Integer, Integer> carried = new HashMap<>(stock.total(BAG, WORN));
		Map<Integer, Integer> notedSaplings = new HashMap<>(stock.total(NOTES));
		Integer notedCompost = notedSaplings.remove(ItemID.BUCKET_ULTRACOMPOST);
		carried.merge(ItemID.BUCKET_ULTRACOMPOST, notedCompost == null ? 0 : notedCompost, Integer::sum);
		List<Supply> extras = patches.contains(Hespori.SLOT) ? hesporiTools(planting) : extras(patches, atHand);
		String tip = null;
		String area = areaAround();
		boolean there = patches.stream().allMatch(s -> Teleport.areaOf(s).equals(area));
		// Halfway through a run, what's left around here doesn't take a teleport any more.
		List<Slot> away = patches.stream().filter(s -> !going || packing || !Teleport.areaOf(s).equals(area)).collect(Collectors.toList());
		Spells spells = spells();
		IntPredicate canBuy = id -> !now.ironman && itemManager.getItemComposition(id).isGeTradeable();
		if (config.packTeleports() && !there)
		{
			House house = house();
			int tools = extras.size();
			extras.addAll(Teleport.pack(away, new Account(Map.of(), quests, now.ironman), carried, atHand, canBuy, house, spells));
			if (!house.isUsed() && extras.size() - tools >= MANY_TELEPORTS && client.getVarbitValue(VarbitID.POH_HOUSE_LOCATION) != 0)
			{
				tip = "Have portals in your house? Tick them in Shortest Path's settings under Player-Owned House, and I'll pack house teleports instead.";
			}
			String unticked = Upgrade.teleports().stream().filter(t -> t.isForFarming() && inHouse(MakeGuide.IN_NEXUS).contains(t.getName()) && !house.hasPortal(t.getPortal())).map(Upgrade::getDestination)
				.collect(Collectors.joining(", "));
			if (!unticked.isEmpty())
			{
				tip = "In your nexus, but not used yet: " + unticked + ". Tick them in Shortest Path's settings under Player-Owned House.";
			}
		}
		if (patches.contains(Hespori.SLOT))
		{
			if (spells.isUsed())
			{
				extras.add(new Supply(runePouch(), "Rune pouch", 1));
			}
			return Packing.gear(extras, carried, atHand, checked).withNote(Hespori.GEAR);
		}
		String note = null;
		Stamina stamina = stamina(atHand);
		if (stamina == Stamina.EXTENDED && now.ironman && !stamina.isOwned(atHand))
		{
			stamina = Stamina.REGULAR;
		}
		if (stamina != Stamina.NONE)
		{
			List<Integer> legs = Stamina.legs(patches, this::measuredTiles);
			int tiles = legs.stream().mapToInt(Integer::intValue).sum();
			int agility = client.getRealSkillLevel(Skill.AGILITY);
			int doses = stamina.dosesFor(legs, agility, client.getWeight());
			int drinks = stamina == Stamina.POOL ? Stamina.drinksFor(legs, agility, client.getWeight()) : 0;
			Supply home = config.packTeleports() ? Teleport.home(drinks, carried, atHand, canBuy, spells) : null;
			// One cape is enough, however often it's used.
			if (home != null && (home.getItemId() == ItemID.POH_TABLET_TELEPORTTOHOUSE || extras.stream().noneMatch(e -> e.getItemId() == home.getItemId())))
			{
				extras.add(home);
			}
			note = "About " + Format.number(tiles / 10 * 10) + " tiles on foot: " + (drinks > 0 ? "worth a drink at home " + (drinks == 1 ? "once." : drinks + " times.") : doses == 0 ? "no stamina needed."
				: Format.count(doses, "dose") + " of " + stamina.toString().toLowerCase(Locale.ENGLISH) + ".");
			Supply potion = stamina.pack(doses, carried, atHand);
			if (potion != null)
			{
				extras.add(potion);
			}
		}
		if (spells.isUsed())
		{
			extras.add(new Supply(runePouch(), "Rune pouch", 1));
		}
		if (planting.isEmpty())
		{
			// Someone who's there already can go right ahead.
			extras = there ? List.of() : stock.hasSeen(BANK) ? Packing.owned(extras, atHand) : extras;
		}
		Packing list = new Packing(planting, extras, carried, atHand, checked, !now.ironman, now.prices).withNote(note).withNotes(notedSaplings);
		List<Supply> runes = isReviving(now, patches) ? pouch.pack(stock.total(BAG), stock.total(BAG, BANK), stock.total(WORN).keySet()) : List.of();
		if (!runes.isEmpty() && list.isFitting())
		{
			// Nice to have, but not worth a trip of its own.
			List<Supply> more = new ArrayList<>(extras);
			more.addAll(runes);
			Packing full = new Packing(planting, more, carried, atHand, checked, !now.ironman, now.prices).withNote(note).withNotes(notedSaplings);
			list = full.isFitting() ? full : list;
		}
		Supply ring = going && list.getStep() == Packing.Step.BUY && config.packTeleports() && !isNear(WayFinder.tile(Banks.EXCHANGE), EXCHANGE_TILES) ? Teleport.toExchange(carried, atHand) : null;
		if (ring != null)
		{
			list.bring(ring, carried, atHand);
		}
		Map<Integer, Integer> bag = stock.total(BAG);
		list.with(spare(now, list, bag), tip, stock.total(WORN).keySet().stream().filter(id -> !bag.containsKey(id)).collect(Collectors.toSet()));
		List<Slot> full = patches.stream().filter(s -> BirdHouses.isHouse(s) && now.planting.containsKey(s.getKey()) && now.patches.get(s) != null && now.patches.get(s).getState() == PatchReading.State.READY).collect(Collectors.toList());
		if (full.isEmpty())
		{
			return list;
		}
		// Tabs, compost and coins are gone by then, and each house leaves its clockwork behind. What's picked goes along as notes.
		Set<Integer> stays = extras.stream().map(Supply::getItemId).filter(id -> !Teleport.isTab(id) && id != ItemID.BUCKET_ULTRACOMPOST && id != ItemID.COINS).collect(Collectors.toSet());
		Option house = now.planting.get(full.get(0).getKey());
		stays.add(house.getPlant().getItemId());
		// Two kinds of herb are two piles. The game doesn't say what grew, so this goes by what will.
		List<String> picked = List.of(CropPack.HERB, FarmingPack.FRUIT);
		long notes = Math.max(patches.stream().map(Slot::getKind).filter(picked::contains).distinct().count(), planting.stream().filter(o -> picked.contains(o.getKind())).distinct().count());
		return list.withNests(BirdHouses.room(house.getKey(), full.size(), client.getRealSkillLevel(Skill.HUNTER)) + (int) notes, stays::contains, emptySlots);
	}

	/** What to do about run energy. Potions stay behind when the player has a pool that's free to get to. */
	private Stamina stamina(Map<Integer, Integer> atHand)
	{
		Stamina stamina = config.stamina();
		boolean free = stamina != Stamina.NONE && config.packTeleports() && configManager.getRSProfileConfiguration(NaspConfig.GROUP, POOL) != null
			&& (spells().canCast(Teleport.HOUSE_TAB) || atHand.containsKey(ItemID.SKILLCAPE_CONSTRUCTION) || atHand.containsKey(ItemID.SKILLCAPE_CONSTRUCTION_TRIMMED));
		return free ? Stamina.POOL : stamina;
	}

	/** The teleports the player can cast on a run. None if they turned those off in Shortest Path, since it wouldn't use them either. */
	private Spells spells()
	{
		return !config.packTeleports() || runePouch() == -1 || client.getVarbitValue(VarbitID.SPELLBOOK) != Spells.SPELLBOOK
			|| "false".equals(configManager.getConfiguration("shortestpath", "useTeleportationSpells")) ? Spells.none()
			: new Spells(client.getRealSkillLevel(Skill.MAGIC), pouch.contents(), client.getVarpValue(VarPlayerID.ELENAQUEST) >= Spells.KNOWS_ARDOUGNE);
	}

	/** The rune pouch the player has on them or in the bank, or -1. */
	private int runePouch()
	{
		Map<Integer, Integer> owned = stock.total(BAG, BANK);
		return Revival.POUCHES.stream().filter(id -> owned.getOrDefault(id, 0) > 0).findFirst().orElse(-1);
	}

	/** The player's house teleports, as set up in Shortest Path, and with what was built since. */
	private House house()
	{
		Map<String, Object> more = houseSettings();
		return House.read(key -> more.containsKey(key) ? more.get(key).toString() : configManager.getConfiguration("shortestpath", key));
	}

	private Map<String, Object> houseSettings()
	{
		return House.settings(key -> configManager.getConfiguration("shortestpath", key), inHouse(MakeGuide.BUILT));
	}

	/** What the player has in their house, by name. */
	private List<String> inHouse(String key)
	{
		String saved = configManager.getRSProfileConfiguration(NaspConfig.GROUP, key);
		return saved == null ? List.of() : Arrays.asList(saved.split(","));
	}

	/** Saplings for another trip and teleports for nothing on this one, which can stay behind to make room. */
	private static String spare(View now, Packing list, Map<Integer, Integer> bag)
	{
		Map<Integer, Integer> needed = list.getLines().stream().collect(Collectors.toMap(l -> l.need.getItemId(), l -> l.need.getQuantity()));
		List<String> spare = now.planting.values().stream().map(Option::getPlant).filter(p -> !p.isStacking())
			.collect(Collectors.toMap(Supply::getItemId, Supply::getName, (a, b) -> a, LinkedHashMap::new)).entrySet().stream()
			.filter(e -> bag.getOrDefault(e.getKey(), 0) > needed.getOrDefault(e.getKey(), 0))
			.map(e -> bag.get(e.getKey()) - needed.getOrDefault(e.getKey(), 0) + " x " + e.getValue()).collect(Collectors.toList());
		Teleport.allItems().stream().filter(id -> bag.containsKey(id) && !needed.containsKey(id)).map(Teleport::nameOf).distinct().sorted().forEach(spare::add);
		return spare.isEmpty() ? null : String.join(", ", spare);
	}

	/** Tiles on foot the last time Shortest Path worked out the way to this patch, or 0. */
	private int measuredTiles(Slot slot)
	{
		Integer tiles = configManager.getRSProfileConfiguration(NaspConfig.GROUP, TILES + slot.getKey(), Integer.class);
		return tiles == null ? 0 : tiles;
	}

	/** Whether the bank would hand this out as a note where the item is needed, or the other way around. */
	boolean isWrongWay(Packing.Line line)
	{
		return line.isWrongWay(client.getVarbitValue(VarbitID.BANK_WITHDRAWNOTES) == 1, itemManager.getItemComposition(line.need.getItemId()).isStackable());
	}

	/** Whether a stray click on something in the bank would take too many, or a note where the item is needed, or the other way around. */
	private boolean isLeftAlone(int item)
	{
		Packing.Line line = lineFor(item);
		return line != null && (line.isTaken() || isWrongWay(line) || isComing(item));
	}

	/** Whether enough has just been clicked out of the bank. */
	private boolean isComing(int item)
	{
		Packing.Line line = lineFor(item);
		return line != null && bankClicks.isEnough(line.need.getItemId(), line.need.getQuantity(), ticks);
	}

	/** How many of something in the bank still have to come out, or 0 if that's none, or not like this. */
	private int missing(int item)
	{
		Packing.Line line = lineFor(item);
		return line == null || line.isTaken() || isWrongWay(line) ? 0 : bankClicks.missing(line.need.getItemId(), line.need.getQuantity(), line.need.getQuantity() - line.toTake, ticks);
	}

	/** How many taking all of something would be: what's in the bank, or less when what's missing fills the inventory exactly. */
	private int mostOf(Widget item, int missing)
	{
		Packing.Line line = lineFor(item.getItemId());
		boolean piles = line == null || line.noted || itemManager.getItemComposition(item.getItemId()).isStackable();
		// Right after putting something away it isn't known yet how much room there is.
		// A plank or two over saves a lot of clicks, and it's for the next one. On a run those slots are for something else.
		boolean last = making.isGuiding() && packingList.getLines().stream().allMatch(l -> l == line || l.isTaken());
		boolean filling = !piles && emptySlots >= missing && emptySlots <= missing + (last ? LEFT_OVER : 0) && ticks - depositedAt > DEPOSIT_TICKS;
		return filling ? missing : item.getItemQuantity();
	}

	/** What the packing list says about something in the bank, or null if it isn't on there. */
	private Packing.Line lineFor(int item)
	{
		Packing packing = packingList;
		int id = itemManager.canonicalize(item);
		return packing == null ? null : packing.getLines().stream().filter(l -> l.need.getItemId() == id).findFirst().orElse(null);
	}

	/** Whether to have a tool on the list: always, except when the only one is with the tool leprechaun, where it's fetched on the way. */
	private boolean isPacked(int tool, Map<Integer, Integer> owned)
	{
		return owned.getOrDefault(tool, 0) > 0 || !isStored(tool);
	}

	/** Whether the tool leprechaun has one of these. Every one of them has the same things. */
	private boolean isStored(int tool)
	{
		int few = tool == ItemID.SPADE ? VarbitID.FARMING_TOOLS_SPADE : tool == ItemID.RAKE ? VarbitID.FARMING_TOOLS_RAKE : VarbitID.FARMING_TOOLS_DIBBER;
		int many = tool == ItemID.SPADE ? VarbitID.FARMING_TOOLS_EXTRASPADES : tool == ItemID.RAKE ? VarbitID.FARMING_TOOLS_EXTRARAKES : VarbitID.FARMING_TOOLS_EXTRADIBBERS;
		return client.getVarbitValue(few) != 0 || client.getVarbitValue(many) != 0;
	}

	/** "a spade" or whatever else the next thing to do here takes, if the player doesn't have it on them and the leprechaun does, or null. */
	private String missingTool(Slot stop)
	{
		RunGuide.Step step = guide.getStep();
		boolean seeds = CropPack.isComposted(stop.getKind());
		if (guide.isWeedy() && !stock.total(BAG).containsKey(ItemID.RAKE) && isStored(ItemID.RAKE))
		{
			return "a rake";
		}
		if (step == RunGuide.Step.PICK || step == RunGuide.Step.BARK)
		{
			return stock.total(BAG, WORN).containsKey(ItemID.FAIRY_ENCHANTED_SECATEURS) || client.getVarbitValue(VarbitID.FARMING_TOOLS_FAIRYSECATEURS) == 0 ? null : "your magic secateurs";
		}
		if (step == RunGuide.Step.CURE)
		{
			Supply cure = FarmingPack.cure(stop.getKind());
			boolean pruned = cure != null && cure.getItemId() == ItemID.SECATEURS;
			return cure == null || cureAtHand(stop) != null ? null : !pruned ? client.getVarbitValue(VarbitID.FARMING_TOOLS_PLANTCURE) > 0 ? "a plant cure" : null
				: client.getVarbitValue(VarbitID.FARMING_TOOLS_SECATEURS) + client.getVarbitValue(VarbitID.FARMING_TOOLS_FAIRYSECATEURS) > 0 ? "secateurs" : null;
		}
		boolean digging = step == RunGuide.Step.BURY || step == RunGuide.Step.FIGHT || step == RunGuide.Step.LOOT
			|| (step == RunGuide.Step.CLEAR && cuttingFee(stop) == null) || (step == RunGuide.Step.PLANT && !seeds && !stop.equals(Hespori.SLOT));
		if (digging)
		{
			return stock.total(BAG).containsKey(ItemID.SPADE) ? null : "a spade";
		}
		return step == RunGuide.Step.PLANT && !stock.total(BAG).containsKey(ItemID.DIBBER)
			&& client.getVarbitValue(VarbitID.BRUT_FARMING_PLANTING) != BARE_HANDED ? "a seed dibber" : null;
	}

	/** A spade wakes it, and there's a seed to put back if the player has one. */
	private List<Supply> hesporiTools(List<Option> planting)
	{
		List<Supply> tools = new ArrayList<>(List.of(new Supply(ItemID.SPADE, "Spade", 1)));
		if (!planting.isEmpty())
		{
			tools.add(planting.get(0).getPlant());
			tools.add(new Supply(ItemID.RAKE, "Rake", 1));
			if (client.getVarbitValue(VarbitID.BRUT_FARMING_PLANTING) != BARE_HANDED)
			{
				tools.add(new Supply(ItemID.DIBBER, "Seed dibber", 1));
			}
		}
		return tools;
	}

	/** The tools a run needs, and coins to have trees cut down. */
	private List<Supply> extras(List<Slot> patches, Map<Integer, Integer> owned)
	{
		List<Supply> extras = new ArrayList<>();
		int farming = client.getRealSkillLevel(Skill.FARMING);
		if (config.gardenPie())
		{
			patches.stream().filter(s -> GardenPie.isNeeded(s, farming)).mapToInt(s -> GardenPie.count(s, farming)).max()
				.ifPresent(n -> extras.add(new Supply(ItemID.GARDEN_PIE, "Garden pie", n)));
		}
		if (patches.contains(CropPack.JANE) && owned.getOrDefault(ItemID.COINS, 0) >= CropPack.SEED_MONEY)
		{
			// What she asks for next can often be bought right there.
			extras.add(new Supply(ItemID.COINS, "Coins", CropPack.SEED_MONEY));
		}
		if (patches.stream().allMatch(s -> BirdHouses.isHouse(s) || s.getKind().equals(CropPack.CONTRACT)))
		{
			return extras;
		}
		boolean celastrus = patches.stream().anyMatch(s -> s.getKind().equals(FarmingPack.CELASTRUS));
		int seeded = (int) patches.stream().filter(s -> CropPack.isComposted(s.getKind())).count();
		int composted = seeded + (celastrus ? 1 : 0);
		if (composted > 0)
		{
			if (seeded > 0 && isPacked(ItemID.DIBBER, owned) && client.getVarbitValue(VarbitID.BRUT_FARMING_PLANTING) != BARE_HANDED)
			{
				extras.add(new Supply(ItemID.DIBBER, "Seed dibber", 1));
			}
			if (hasBottomlessBucket())
			{
				extras.add(new Supply(ItemID.BOTTOMLESS_COMPOST_BUCKET_FILLED, "Bottomless compost bucket", 1));
			}
			else if (!storesBottomlessBucket() && composted > storedCompost())
			{
				extras.add(new Supply(ItemID.BUCKET_ULTRACOMPOST, "Ultracompost", composted - storedCompost()));
			}
			if (owned.getOrDefault(ItemID.FAIRY_ENCHANTED_SECATEURS, 0) > 0 && client.getVarbitValue(VarbitID.FARMING_TOOLS_FAIRYSECATEURS) == 0)
			{
				extras.add(new Supply(ItemID.FAIRY_ENCHANTED_SECATEURS, "Magic secateurs", 1));
			}
		}
		int sack = patches.stream().anyMatch(s -> s.getKind().equals(CropPack.HERB)) ? CropPack.herbSack(stock.total(BAG), owned) : -1;
		if (sack != -1)
		{
			extras.add(new Supply(sack, "Herb sack", 1));
		}
		if (isPacked(ItemID.SPADE, owned))
		{
			extras.add(new Supply(ItemID.SPADE, "Spade", 1));
		}
		// Weeds can be back within minutes of a patch being picked, so it always comes along.
		long now = now();
		if (isPacked(ItemID.RAKE, owned) && client.getVarbitValue(VarbitID.FARMING_BLOCKWEEDS) != AUTOWEED_ON)
		{
			extras.add(new Supply(ItemID.RAKE, "Rake", 1));
		}
		List<Slot> trees = patches.stream().filter(s -> FarmingPack.gardener(s) > 0 && readPatch(s, now).getState() != PatchReading.State.EMPTY).collect(Collectors.toList());
		boolean boat = patches.stream().map(Teleport::areaOf).anyMatch(a -> a.equals("Brimhaven") || a.equals("Tai Bwo Wannai"));
		int woodcutting = client.getRealSkillLevel(Skill.WOODCUTTING);
		int axe = Arrays.stream(AXES).filter(a -> a[1] <= woodcutting && owned.getOrDefault(a[0], 0) > 0).reduce((worse, better) -> better).map(a -> a[0]).orElse(-1);
		boolean roots = axe != -1 && trees.stream().anyMatch(this::isForRoots);
		trees.removeIf(s -> roots && isForRoots(s));
		int fees = trees.stream().mapToInt(FarmingPack::cuttingFee).sum() + (boat ? BOAT_FARES : 0);
		int coins = Math.min(fees, owned.getOrDefault(ItemID.COINS, 0));
		if (coins > 0)
		{
			extras.add(new Supply(ItemID.COINS, "Coins", coins));
		}
		boolean bark = trees.stream().anyMatch(s -> s.getKind().equals(FarmingPack.CELASTRUS));
		if (coins < fees || bark || roots)
		{
			// Not enough to have every tree cut down, or one that nobody else does, so some of it is up to the player.
			axe = axe == -1 && bark ? ItemID.BRONZE_AXE : axe;
			if (axe != -1)
			{
				extras.add(new Supply(axe, "Axe", 1));
			}
		}
		return extras;
	}

	/** Checks the current stop and moves on once it's finished. */
	private void followRun()
	{
		compostWanted = -1;
		if (packing)
		{
			followPacking();
			return;
		}
		Slot stop = guide.getCurrent();
		if (stop == null)
		{
			return;
		}
		if (detour && !guide.hasArrived() && Mushtrees.TREES.stream().anyMatch(t -> isNear(t, NEAR_MUSHTREE)))
		{
			askWhereNext();
		}
		PatchReading reading = readPatch(stop, now());
		Option plant = plantFor(stop);
		Supply care = careFor(stop, reading, plant);
		if (stop.equals(Hespori.SLOT) && reading.getState() == PatchReading.State.EMPTY && plant == null)
		{
			// Nothing to put back in, so that was it.
			guide.next();
			findNextStop();
			return;
		}
		boolean composted = CropPack.isComposted(stop.getKind());
		// Without any compost at hand there's nothing left to do.
		boolean paid = stop.equals(Hespori.SLOT) || FarmingPack.isInPark(stop) && isParkSafe() || (composted ? care == null || guide.isComposted() || configManager.getRSProfileConfiguration(TIME_TRACKING, stop.getKey() + ".compost") != null
			: Boolean.TRUE.equals(configManager.getRSProfileConfiguration(TIME_TRACKING, stop.getKey() + ".protected", Boolean.class)));
		// A celastrus gives more bark with compost, and still has a gardener to pay after that.
		Supply compost = stop.getKind().equals(FarmingPack.CELASTRUS) ? compostAtHand() : null;
		if (isPuttingAway())
		{
			guide.putAway();
		}
		else if (compost != null && guide.getStep() == RunGuide.Step.COMPOST)
		{
			guide.sawPayment(stock.total(BAG).getOrDefault(compost.getItemId(), 0), 1);
		}
		else
		{
			paid |= care != null && guide.sawPayment(stock.total(BAG).getOrDefault(care.getItemId(), 0), care.getQuantity());
		}
		boolean composting = compost != null && !guide.isComposted() && configManager.getRSProfileConfiguration(TIME_TRACKING, stop.getKey() + ".compost") == null;
		// By hand, a tree can only be cut down once its fruit is off.
		boolean picking = cuttingFee(stop) == null || config.pickFruit();
		guide.setReviving(reading.getState() == PatchReading.State.DEAD && canRevive(stop, reading.getCrop() == null ? plant : reading.getCrop()));
		if (stop.equals(resurrected) && reading.getState() != PatchReading.State.DEAD)
		{
			resurrected = null;
		}
		boolean weedyBefore = guide.isWeedy();
		// Time Tracking saves what the patch looks like by number, and up to 2 is how far it's been raked.
		String seen = configManager.getRSProfileConfiguration(TIME_TRACKING, stop.getKey());
		guide.setWeedy(seen != null && seen.matches("[0-2]:.*"));
		boolean changed = guide.update(reading, paid, isNear(stop), picking, composting) | countHops() | weedyBefore != guide.isWeedy();
		boolean over = isContractOver(stop);
		if (guide.getStep() == RunGuide.Step.DONE && !guide.isDone() && !over)
		{
			guideOverlay.refresh();
			return;
		}
		if (isPlanted(plant) || isJustPaid(stop))
		{
			guideOverlay.refresh();
			return;
		}
		String tool = guide.hasArrived() && !over ? missingTool(stop) : null;
		Errand errand = guide.hasArrived() ? errandAt(stop, tool) : null;
		if ((guide.getStep() == RunGuide.Step.DONE || over) && errand == null)
		{
			if (stop.equals(CropPack.JANE) && guide.hasArrived() && isPlanningContract())
			{
				return;
			}
			if (guide.wasNeeded())
			{
				planned.add(stop);
				finished.add(stop);
			}
			else
			{
				planned.remove(stop);
			}
			guide.next();
			findNextStop();
			return;
		}
		followDeck(stop);
		String tip = guide.hasArrived() ? mushtrees.getTip(stop.getPlace()) : null;
		if (tip != null)
		{
			say(tip);
		}
		Supply first = guide.getStep() == RunGuide.Step.PICK && guide.hasArrived() ? closedSack(stop) : pieFor(stop, plant);
		String fruit = guide.getStep() != RunGuide.Step.FRUIT ? null : emptySlots == 0 ? "No room? Use it on the tool leprechaun to note it" : reading.getFruit() + " left on this tree";
		boolean curing = guide.getStep() == RunGuide.Step.CURE;
		Supply cure = curing ? cureAtHand(stop) : null;
		// Something that wasn't packed, or that ran out. Nobody can tell what's in a seed box, so it could be in there.
		boolean guild = Teleport.areaOf(stop).equals(Teleport.areaOf(CropPack.JANE));
		boolean lacking = !over && guide.getStep() == RunGuide.Step.PLANT && plant != null && tool == null && (guild || guide.hasArrived()) && !has(plant, BAG)
			&& SEED_BOXES.stream().noneMatch(stock.total(BAG)::containsKey);
		// The gardener wants more than what's left, and there's no axe to do it by hand.
		int unpaid = guide.getStep() == RunGuide.Step.CLEAR && guide.hasArrived() && cuttingFee(stop) == null && !hasAxe() ? FarmingPack.cuttingFee(stop) : 0;
		boolean funded = unpaid > 0 && stock.total(BANK).getOrDefault(ItemID.COINS, 0) >= unpaid;
		// With the bank open, the ones for the other patches can come out as well.
		boolean fetching = funded || lacking && has(plant, BANK) || run != null && run.fetching && plant != null && bankTab.isBankOpen() && packingList != null && isToTake(plant);
		boolean sold = lacking && !fetching && CropPack.isSoldInGuild(plant) && stock.total(BAG).getOrDefault(ItemID.COINS, 0) >= CropPack.SEED_MONEY;
		boolean buying = sold && isNear(WayFinder.tile(CropPack.JANE), GUILD_TILES);
		String seller = buying ? "Amelia" : cureSeller(stop, tool);
		followShop(stop, buying);
		boolean vaulted = lacking && !fetching && !sold && errand == null && guild && has(plant, VAULT);
		boolean out = lacking && !fetching && !sold && errand == null && !vaulted && stock.hasSeen(BANK);
		if (vaulted)
		{
			errand = Errand.inVault(RunView.amount(plant.getPlant()).toLowerCase(Locale.ENGLISH));
		}
		if (out)
		{
			errand = Errand.outOf(plant.getPlant().getName().toLowerCase(Locale.ENGLISH));
		}
		// Long enough to read it, and to be sure that the patch is empty and not just planted.
		outFor = out && guide.hasArrived() && !bankTab.isBankOpen() ? outFor + 1 : 0;
		if (outFor > OUT_TICKS)
		{
			outFor = 0;
			say("You have no " + plant.getPlant().getName().toLowerCase(Locale.ENGLISH) + " left, so this patch stays empty for now.");
			guide.next();
			findNextStop();
			return;
		}
		if (unpaid > 0 && !funded && errand == null)
		{
			errand = Errand.unpaid(unpaid);
		}
		boolean away = fetching || vaulted;
		if (away != (run != null && run.isAway()) && config.drawPath())
		{
			wayFinder.draw(!away ? List.of(stop) : guild ? List.of(Banks.GUILD) : Banks.open(client));
		}
		RunView next = new RunView(guide, plant, funded ? new Supply(ItemID.COINS, "Coins", unpaid) : guide.getStep() == RunGuide.Step.CLEAR ? cuttingFee(stop) : curing ? cure : composting ? compost : care,
			way.travel.subList(hopsDone, way.travel.size()), way.found, tool, first, fruit, errand, seller, fetching);
		if (changed || run == null || !next.isLike(run))
		{
			run = next;
			showPanel();
		}
		visitTotal = getVisit().isEmpty() ? 0 : getVisitNumber() == 0 ? getVisit().size() - 1 : Math.max(visitTotal, getVisit().size());
		guideOverlay.refresh();
	}

	/** What to plant here: what's in the inventory if that fits, or else what's in the bank, or else what was planned. Null for nothing. */
	private Option plantFor(Slot stop)
	{
		View now = view;
		Option planned = now == null ? null : now.planting.get(stop.getKey());
		if (planned == null)
		{
			return null;
		}
		// The guildmaster can ask for something the player doesn't have. What they brought for this patch is better than leaving it empty.
		if (stop.equals(now.contract) && (isForContract(stop) || canGet(planned)))
		{
			return planned;
		}
		if (BirdHouses.isHouse(stop))
		{
			// A level on the way can make for a better house, and other seeds can be enough for what's left. These are the ones on the player.
			return BirdHouses.held(planned, stock.total(BAG));
		}
		Option held = carried(planned, crops, stock.total(BAG), now.level);
		return has(held, BAG) ? held : carried(held, crops, stock.total(BANK), now.level);
	}

	/** Whether the player has this on them or can get it without leaving the Farming Guild. */
	private boolean canGet(Option crop)
	{
		return has(crop, BAG, BANK) || has(crop, VAULT) || CropPack.isSoldInGuild(crop) && stock.total(BAG).getOrDefault(ItemID.COINS, 0) >= CropPack.SEED_MONEY;
	}

	/** Takes the line away on the deck of a ship. Shortest Path doesn't know every deck, and suggests teleporting off the ones it doesn't. */
	private void followDeck(Slot stop)
	{
		Hop next = hopsDone < way.travel.size() ? way.travel.get(hopsDone) : null;
		boolean aboard = !guide.hasArrived() && client.getTopLevelWorldView().getPlane() > 0 && next != null && next.id > 0 && isAround(next.from, DECK_TILES);
		if (aboard == onDeck)
		{
			return;
		}
		onDeck = aboard;
		if (aboard)
		{
			wayFinder.hide();
		}
		else if (config.drawPath())
		{
			drawWay(stop);
		}
	}

	private void drawWay(Slot stop)
	{
		if (detour)
		{
			wayFinder.drawTo(Mushtrees.MEADOW);
			return;
		}
		wayFinder.draw(stop);
	}

	/** Draws the line to Amelia's shop while the player has seeds to buy there, and back to the patch after that. */
	private void followShop(Slot stop, boolean buying)
	{
		NPC shop = buying && !toShop ? Scenery.findNpc(client, NpcID.KEBOS_SEED_MERCHANT, null) : null;
		if (shop == null && (buying || !toShop))
		{
			return;
		}
		toShop = buying;
		if (config.drawPath())
		{
			wayFinder.drawTo(buying ? shop.getWorldLocation() : WayFinder.tile(stop));
		}
	}

	/**
	 * Whether what was to go in here has just left the inventory. Time Tracking takes a moment to see that it's in the ground,
	 * and until then it looks like there's none left and more has to come from the bank.
	 */
	private boolean isPlanted(Option plant)
	{
		if (guide.getStep() != RunGuide.Step.PLANT || !guide.hasArrived())
		{
			inHand = null;
			return false;
		}
		if (inHand != null && !has(inHand, BAG))
		{
			return ticks - inHandAt < PLANTED_TICKS;
		}
		inHand = plant != null && has(plant, BAG) ? plant : null;
		inHandAt = ticks;
		return false;
	}

	/** Whether the gardener has just been paid to cut down what's here: the coins are gone, but the tree isn't yet. */
	private boolean isJustPaid(Slot stop)
	{
		if (guide.getStep() != RunGuide.Step.CLEAR || !guide.hasArrived())
		{
			feeAt = -PAID_TICKS;
			return false;
		}
		if (cuttingFee(stop) != null)
		{
			feeAt = ticks;
			return false;
		}
		return ticks - feeAt < PAID_TICKS;
	}

	/** Whether Resurrect Crops can be tried on what died here, and is worth the runes. It only works once on the same crop. */
	private boolean canRevive(Slot stop, Option crop)
	{
		int magic = client.getBoostedSkillLevel(Skill.MAGIC);
		return config.saveCrops() && !stop.equals(resurrected) && !stop.equals(Hespori.SLOT) && magic >= Revival.LEVEL && client.getVarbitValue(VarbitID.SPELLBOOK) == Revival.SPELLBOOK
			&& Revival.hasRunes(runes(), stock.total(WORN).keySet()) && isWorthReviving(crop, magic);
	}

	/** Runes that can be used now: in the inventory, and in the rune pouch if that's there. */
	private Map<Integer, Integer> runes()
	{
		Map<Integer, Integer> bag = stock.total(BAG);
		return Revival.POUCHES.stream().anyMatch(bag::containsKey) ? PouchGuide.plus(bag, pouch.contents()) : bag;
	}

	/** Whether there's anything on this run that would be brought back if it died. */
	private boolean isReviving(View now, List<Slot> patches)
	{
		int magic = client.getRealSkillLevel(Skill.MAGIC);
		return config.saveCrops() && magic >= Revival.LEVEL && client.getVarbitValue(VarbitID.SPELLBOOK) == Revival.SPELLBOOK
			&& patches.stream().filter(s -> CropPack.isComposted(s.getKind()) && now.planting.containsKey(s.getKey())).anyMatch(s -> isWorthReviving(now.planting.get(s.getKey()), magic));
	}

	private boolean isWorthReviving(Option crop, int magic)
	{
		// An ironman can't just buy another seed.
		return client.getVarbitValue(VarbitID.IRONMAN) != 0
			|| Revival.isWorthIt(crop, magic, Revival.priced(crop).stream().distinct().collect(Collectors.toMap(id -> id, id -> (long) itemManager.getItemPrice(id))));
	}

	/** Helps with the rune pouch at the bank, once everything else is out. @return the runes to take out, or null if it isn't time for that */
	private Packing followPouch(View now, List<Slot> patches)
	{
		Packing before = pouch.getFill();
		if (!bankTab.isBankOpen() || !packingList.getToTake().isEmpty() || !isReviving(now, patches))
		{
			pouch.stop();
			return null;
		}
		pouch.refresh(stock.total(BAG), stock.total(BAG, BANK), stock.total(WORN).keySet());
		if (before == null && pouch.getFill() != null)
		{
			bankTab.offerAgain();
		}
		return pouch.getFill();
	}

	/** Items in the inventory to put on while the bank is open, because that saves a slot. */
	Set<Integer> getWear()
	{
		return wear;
	}

	/** Whether this was worn for an earlier trip, and is only in the way now. */
	boolean isTakenOff(int item)
	{
		Packing list = packingList;
		return takenOff.contains(item) && list != null && !list.getItems().contains(item);
	}

	private Set<Integer> toWear(Packing list)
	{
		Map<Integer, Integer> bag = stock.total(BAG);
		Set<Integer> teleports = Teleport.allItems();
		Set<Integer> taken = new HashSet<>();
		ItemContainer worn = client.getItemContainer(InventoryID.WORN);
		Item[] items = worn == null ? new Item[0] : worn.getItems();
		for (int i = 0; i < items.length; i++)
		{
			int id = items[i].getId();
			// A weapon this trip has no use for makes way for the secateurs, and so does jewellery from the trip before.
			boolean stays = i == EquipmentInventorySlot.WEAPON.getSlotIdx() ? STAVES.contains(id) || Revival.EARTH_STAVES.contains(id) : !teleports.contains(id);
			if (id > 0 && (stays || list.getItems().contains(id)))
			{
				taken.add(i);
			}
		}
		Set<Integer> found = Wardrobe.toWear(list.getItems().stream().filter(bag::containsKey).collect(Collectors.toList()), this::slotOf, taken, trips > 1 || list.getSlotsToClear(emptySlots) > 0);
		found.stream().map(this::slotOf).filter(i -> i < items.length && teleports.contains(items[i].getId())).forEach(i -> takenOff.add(items[i].getId()));
		return found;
	}

	/** Where an item is worn, or -1 if it can't be. */
	private int slotOf(int item)
	{
		ItemStats stats = itemManager.getItemStats(item);
		return stats == null || !stats.isEquipable() || stats.getEquipment() == null ? -1 : stats.getEquipment().getSlot();
	}

	MakeGuide getMaking()
	{
		return making;
	}

	/** Only one thing is shown at a time, so a run or a trip has to wait. */
	private void startMaking(Craft craft)
	{
		clientThread.invokeLater(() ->
		{
			sailing.pause();
			if (guide.isActive())
			{
				pauseRun();
			}
			making.start(craft);
		});
	}

	/** How farm runs can pay for something else, or null if there's nothing to say about that yet. */
	private String earning(long missing)
	{
		View now = view;
		if (now == null)
		{
			return null;
		}
		Map<Integer, Integer> owned = stock.total(BAG, BANK);
		long stored = Stream.concat(CropPack.produce().stream(), FRUIT.stream()).distinct().mapToLong(i -> owned.getOrDefault(i, 0) * (long) itemManager.getItemPrice(i)).sum();
		long patches = now.patches.keySet().stream().filter(s -> s.getKind().equals(CropPack.HERB)).count();
		long run = patches * CropPack.herbProfit(now.level, now.prices);
		long left = missing - stored;
		String sell = stored < WORTH_SELLING ? "" : "You have about " + Format.gp(stored) + " in herbs and crops in your bank to sell. ";
		return left <= 0 ? sell + "That's enough." : run <= 0 ? sell.isEmpty() ? null : sell.trim()
			: sell + "An herb run with your " + Format.count((int) patches, "patch").replace("patchs", "patches") + " makes about " + Format.gp(run) + ", so " + Format.count((int) Math.min(Integer.MAX_VALUE, (left + run - 1) / run), "run") + (stored < WORTH_SELLING ? " would pay for it." : " would pay for the rest.");
	}

	private void showMaking(Craft craft, MakeView view)
	{
		String status = "Level " + view.level + " to " + view.goal + (view.plan.getLegs().isEmpty() ? "" : ", " + Format.hours(view.plan.getHours()));
		SwingUtilities.invokeLater(() ->
		{
			makePanels.get(craft).show(view);
			pages.setStatus(craft.getLabel(), status);
		});
	}

	PouchGuide getPouch()
	{
		return pouch;
	}

	/** A staff in the inventory that has to be wielded for the fairy ring that's next, or null. */
	Supply getStaffToWield()
	{
		Hop next = getNextHop();
		if (next == null || !next.label.toLowerCase(Locale.ENGLISH).contains("fairy") || client.getVarbitValue(VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE) != 0
			|| STAVES.stream().anyMatch(stock.total(WORN)::containsKey))
		{
			return null;
		}
		return STAVES.stream().filter(stock.total(BAG)::containsKey).findFirst().map(id -> new Supply(id, "staff", 1)).orElse(null);
	}

	/** A herb sack that has to be opened before the herbs here go in by themselves, or null. */
	private Supply closedSack(Slot stop)
	{
		int sack = stop.getKind().equals(CropPack.HERB) ? CropPack.herbSack(stock.total(BAG), Map.of()) : -1;
		return sack == -1 || CropPack.isOpenSack(sack) ? null : new Supply(sack, "Herb sack", 1);
	}

	/** The pie to eat now to get in here or to plant this, or null if there's no need. */
	private Supply pieFor(Slot stop, Option plant)
	{
		int own = client.getRealSkillLevel(Skill.FARMING);
		if (!config.gardenPie() || !GardenPie.isNeeded(stop, own) || !isNear(WayFinder.tile(stop), GUILD_TILES))
		{
			letIn = false;
			return null;
		}
		int level = client.getBoostedSkillLevel(Skill.FARMING);
		// Nobody is sent out again when it wears off.
		int opens = GardenPie.opens(stop, own);
		letIn |= level >= opens;
		int wanted = !letIn ? opens : guide.getStep() == RunGuide.Step.PLANT && plant != null ? plant.getLevel() : 0;
		int pie = GardenPie.carried(stock.total(BAG));
		return level >= wanted || pie == -1 ? null : new Supply(pie, "Garden pie", 1);
	}

	/**
	 * What to plant with what's in the bag. A new level or a new price can change the plan halfway through a run, but what's
	 * been packed is still good. Without anything that fits, it's what was planned.
	 */
	static Option carried(Option planned, Collection<Option> options, Map<Integer, Integer> bag, int level)
	{
		Predicate<Option> held = o -> bag.getOrDefault(o.getPlant().getItemId(), 0) >= o.getPlant().getQuantity();
		return held.test(planned) ? planned : options.stream().filter(o -> o.getKind().equals(planned.getKind()) && o.getLevel() <= level && held.test(o))
			.max(Comparator.comparingDouble(Option::getXp)).orElse(planned);
	}

	/** The coins to have the old tree here cut down, or null if the player has to do that. */
	private Supply cuttingFee(Slot stop)
	{
		int fee = FarmingPack.cuttingFee(stop);
		if (isForRoots(stop) && hasAxe())
		{
			return null;
		}
		// Nobody can cut down a redwood by themselves, so that's what to do with or without the coins.
		return fee > 0 && (stop.getKind().equals(FarmingPack.REDWOOD) || stock.total(BAG).getOrDefault(ItemID.COINS, 0) >= fee) ? new Supply(ItemID.COINS, "Coins", fee) : null;
	}

	/** Whether the tree in Falador can't get diseased, so nobody has to be paid for it. */
	private boolean isParkSafe()
	{
		return client.getVarbitValue(VarbitID.FALADOR_DIARY_ELITE_COMPLETE) == 1;
	}

	/** Whether the player wants to dig up the roots of what's here, which the gardener keeps. */
	private boolean isForRoots(Slot slot)
	{
		Option crop = config.digRoots() && client.getRealSkillLevel(Skill.WOODCUTTING) >= FarmingPack.MAGIC_LEVEL ? readPatch(slot, now()).getCrop() : null;
		return crop != null && crop.getKey().equals(FarmingPack.MAGIC);
	}

	private boolean hasAxe()
	{
		Map<Integer, Integer> carried = stock.total(BAG, WORN);
		return Arrays.stream(AXES).anyMatch(a -> carried.containsKey(a[0]));
	}

	/** What the player has on them to cure this crop with, or null. */
	private Supply cureAtHand(Slot stop)
	{
		Supply cure = FarmingPack.cure(stop.getKind());
		Map<Integer, Integer> bag = stock.total(BAG, WORN);
		return cure != null && cure.getItemId() == ItemID.SECATEURS && bag.containsKey(ItemID.FAIRY_ENCHANTED_SECATEURS) ? new Supply(ItemID.FAIRY_ENCHANTED_SECATEURS, "Magic secateurs", 1)
			: cure != null && bag.containsKey(cure.getItemId()) ? cure : null;
	}

	/** Who to buy plant cure from for this crop, or null if that isn't needed or there's nobody. */
	private String cureSeller(Slot stop, String tool)
	{
		Supply cure = FarmingPack.cure(stop.getKind());
		if (guide.getStep() != RunGuide.Step.CURE || !guide.hasArrived() || tool != null || cure == null || cure.getItemId() != ItemID.PLANT_CURE || cureAtHand(stop) != null)
		{
			return null;
		}
		NPC farmer = Scenery.findFarmer(client, WayFinder.tile(stop));
		return farmer == null ? null : farmer.getName();
	}

	/** Whether the tool leprechaun's window or the bank is open, where compost and payments can be put back. */
	private boolean isPuttingAway()
	{
		Widget window = client.getWidget(InterfaceID.FarmingTools.FRAME);
		return bankTab.isBankOpen() || window != null && !window.isHidden();
	}

	/** What looks after what's planted here, or null if there's nothing for it: a payment, compost, or seeds for a bird house. */
	private Supply careFor(Slot stop, PatchReading reading, Option plant)
	{
		if (BirdHouses.isHouse(stop))
		{
			return plant == null ? null : plant.getPayment();
		}
		if (!CropPack.isComposted(stop.getKind()))
		{
			return reading.getCrop() == null ? null : reading.getCrop().getPayment();
		}
		return compostAtHand();
	}

	/** The compost to use here, or null without any. */
	private Supply compostAtHand()
	{
		Map<Integer, Integer> carried = stock.total(BAG);
		for (int item : CropPack.COMPOST)
		{
			if (carried.getOrDefault(item, 0) > 0)
			{
				return new Supply(item, itemManager.getItemComposition(item).getName(), 1);
			}
		}
		Errand.Bag bag = bag();
		return bag.stored > 0 || bag.bottomless || bag.notedCompost > 0 ? new Supply(ItemID.BUCKET_ULTRACOMPOST, "Ultracompost", 1) : null;
	}

	/** Whether this patch was only here for a contract that has just been completed. */
	private boolean isContractOver(Slot stop)
	{
		return isForContract(stop) && contract() == null;
	}

	/** Whether a patch is only on the run for the guildmaster, and is left empty after that. */
	private boolean isForContract(Slot stop)
	{
		return CropPack.isComposted(stop.getKind()) ? !stop.getKind().equals(CropPack.HERB) || !config.herbs() : !config.trees() && pack.slots().contains(stop);
	}

	/**
	 * Puts what the guildmaster just asked for on this run, if there's a patch free and the player has the seeds.
	 *
	 * @return whether that's still being worked out
	 */
	private boolean isPlanningContract()
	{
		if (viewBefore == null && view != null)
		{
			viewBefore = view;
			plannedAt = ticks;
			replan();
		}
		if (view == viewBefore && ticks - plannedAt < REPLAN_TICKS)
		{
			return true;
		}
		viewBefore = null;
		Slot patch = view == null ? null : view.contract;
		Option crop = patch == null ? null : view.planting.get(patch.getKey());
		if (crop != null && view.patches.get(patch).isDue())
		{
			Option instead = plantFor(patch);
			if (canGet(crop))
			{
				guide.add(patch);
			}
			else
			{
				say("Your new contract needs " + crop.getPlant().getQuantity() + " x " + crop.getPlant().getName() + ". You don't have that yet, so it's on your next run."
					+ (instead != crop && guide.getLeft().contains(patch) ? " Plant your " + instead.getPlant().getName().toLowerCase(Locale.ENGLISH) + " there for now." : ""));
			}
		}
		return false;
	}

	private void say(String text)
	{
		client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", text, null);
	}

	private boolean isToTake(Option crop)
	{
		return packingList.getToTake().stream().anyMatch(l -> l.need.getItemId() == crop.getPlant().getItemId());
	}

	private boolean has(Option crop, String... places)
	{
		return stock.total(places).getOrDefault(crop.getPlant().getItemId(), 0) >= crop.getPlant().getQuantity();
	}

	/** The key of the crop the farming contract asks for, or null without one. */
	private String contract()
	{
		// Time Tracking takes a moment to see that it's done, and by then the player would be sent on.
		return client.getVarbitValue(VarbitID.FARMGUILD_CONTRACT_COMPLETE) > 0 ? null : CropPack.contractKey(configManager.getRSProfileConfiguration(TIME_TRACKING, "contract"));
	}

	/** Where to go next: anywhere that's left, but the guildmaster only once the contract is done. */
	private List<Slot> stopsLeft()
	{
		List<Slot> left = guide.getLeft();
		if (left.contains(CropPack.JANE))
		{
			// What she asks for next can go in any of the guild's patches, so those wait until she's been seen, and she waits for what she asked for before.
			Slot before = view == null || contract() == null ? null : view.contract;
			Slot first = left.contains(before) ? before : CropPack.JANE;
			left.removeIf(s -> Teleport.areaOf(s).equals(Teleport.areaOf(CropPack.JANE)) && !s.equals(first));
		}
		// Bird houses give more nests than fit next to everything else, so they go last.
		List<Slot> others = left.stream().filter(s -> !Teleport.areaOf(s).equals(BirdHouses.AREA)).collect(Collectors.toList());
		String area = areaAround();
		Map<Integer, Integer> carried = stock.total(BAG, WORN);
		if (!others.isEmpty() && left.stream().anyMatch(BirdHouses::isHouse) && !BirdHouses.AREA.equals(area))
		{
			left = others;
		}
		// Without room for what a place gives, it's walk after walk to the leprechaun. Every sapling in the ground gives a slot, so what fits goes first, and herbs last.
		for (int room : new int[]{room(), Errand.FRUIT})
		{
			Set<String> full = left.stream().filter(s -> gives(s) > room).map(Slot::getPlace).collect(Collectors.toSet());
			List<Slot> roomy = left.stream().filter(s -> Teleport.areaOf(s, carried).equals(area) || !full.contains(s.getPlace())).collect(Collectors.toList());
			if (roomy.stream().anyMatch(this::hasSapling))
			{
				return Teleport.farmFirst(roomy, area, carried);
			}
		}
		return Teleport.farmFirst(left, area, carried);
	}

	/** Free slots, with the junk dropped. */
	private int room()
	{
		return emptySlots + junk.values().stream().mapToInt(n -> n).sum();
	}

	/** How many slots it takes to pick what's here. */
	private int gives(Slot stop)
	{
		PatchReading reading = view == null ? null : view.patches.get(stop);
		if (reading != null && !Set.of(PatchReading.State.READY, PatchReading.State.CHECKED, PatchReading.State.UNSEEN).contains(reading.getState()))
		{
			return 0;
		}
		String kind = stop.getKind();
		if (kind.equals(CropPack.HERB))
		{
			return CropPack.herbSack(stock.total(BAG), Map.of()) != -1 ? 1 : Errand.HARVEST;
		}
		return kind.equals(FarmingPack.CELASTRUS) || (config.pickFruit() && FarmingPack.bearsFruit(kind)) ? Errand.FRUIT : 0;
	}

	/** Whether what goes in here is taking up a slot now. */
	private boolean hasSapling(Slot stop)
	{
		Option plant = view == null ? null : view.planting.get(stop.getKey());
		return plant != null && !plant.getPlant().isStacking() && has(plant, BAG);
	}

	/** Asks for the quickest stop, but finishes what's around here first. */
	private void askWhereNext()
	{
		if (detour)
		{
			detour = false;
			wayFinder.clear();
			setTravel();
		}
		String area = areaAround();
		List<Slot> left = stopsLeft();
		List<Slot> around = Teleport.nearby(left, area, stock.total(BAG, WORN));
		List<Slot> fitting = around.stream().filter(s -> gives(s) <= room()).collect(Collectors.toList());
		List<Slot> nearby = fitting.isEmpty() ? around : fitting;
		boolean exchange = isNear(WayFinder.tile(Banks.EXCHANGE), SPIRIT_TREE_TILES);
		List<Slot> treed = exchange || around.isEmpty() ? Teleport.bySpiritTree(left, exchange ? Banks.EXCHANGE.getPlace() : area, new Account(Map.of(), quests, false)) : List.of();
		bySpiritTree = !treed.isEmpty() && treed.size() < left.size();
		onlyNearby = bySpiritTree || (!nearby.isEmpty() && nearby.size() < left.size());
		wayFinder.ask(bySpiritTree ? treed : onlyNearby ? nearby : left);
	}

	/** The area the player is in by the patch that's closest, or an empty name if there isn't one around. */
	private String areaAround()
	{
		WorldPoint here = realTile();
		return here == null ? "" : Stream.of(pack.slots(), CropPack.slots(), BirdHouses.slots()).flatMap(Collection::stream)
			.filter(s -> WayFinder.tile(s).distanceTo2D(here) <= AROUND_TILES)
			.min(Comparator.comparingInt(s -> WayFinder.tile(s).distanceTo2D(here))).map(s -> Teleport.areaOf(s, stock.total(BAG, WORN))).orElse("");
	}

	/** Checks what's still needed before the first patch, and which bank to be at. */
	private void followPacking()
	{
		View now = view;
		if (now == null)
		{
			return;
		}
		// Once checked it stays checked, however long the shopping takes.
		bankChecked |= ticks - bankSeenAt < BANK_TICKS;
		Packing todo = packingFor(now, guide.getLeft(), bankChecked, true);
		if (bankChecked && !later.isEmpty() && !now.ironman && (todo.getStep() == Packing.Step.BUY || isNear(WayFinder.tile(Banks.EXCHANGE), EXCHANGE_TILES)))
		{
			// The other trips' things too, or it's back to the Exchange for each of them.
			todo.buyAlso(new Packing(planting(now, Stream.concat(guide.getLeft().stream(), later.stream()), stock.total(BAG, NOTES, WORN, BANK)), List.of(), Map.of(),
				stock.total(BAG, NOTES, WORN, BANK), true, true, now.prices));
		}
		packed = todo;
		packedAt = ticks;
		if (todo.getStep() == Packing.Step.READY)
		{
			// The bank tab stays until the bank is closed. Otherwise the next click lands on something else.
			findNextStop();
			return;
		}
		if (todo.getStep() != packingStep)
		{
			packingStep = todo.getStep();
			packedTeleports = getTeleports();
			bankTab.offerAgain();
			way = null;
			run = null;
			askForBank();
			showPanel();
		}
		else if (way != null && !bankTab.isBankOpen() && !isNear(way.slot) && !packedTeleports.equals(getTeleports()))
		{
			// What just came out of the bank can be a quicker way there.
			packedTeleports = getTeleports();
			askForBank();
		}
		if (way != null)
		{
			// With one open, there's nowhere to go.
			boolean near = isNear(way.slot) || bankTab.isBankOpen();
			int clear = todo.getSlotsToClear(emptySlots);
			countHops();
			List<Hop> travel = way.travel.subList(hopsDone, way.travel.size());
			String shown = way.slot.getKey() + near + clear + todo.getTodoText() + hopsDone + todo.getTodo().stream().map(l -> l.need.getName() + todo.amount(l))
				.collect(Collectors.toList());
			if (run == null || !shown.equals(packingShown))
			{
				packingShown = shown;
				run = new RunView(way.slot, todo, clear, trips > 1 ? "Trip " + trip + " of " + trips : null, near, travel, way.found);
				pointOutItems();
				showPanel();
			}
		}
		guideOverlay.refresh();
	}

	/** The nearest bank first, to see what's there. The Exchange is only for what's really missing. */
	private void askForBank()
	{
		wayFinder.ask(packingStep == Packing.Step.BUY ? List.of(Banks.EXCHANGE) : Banks.from(client));
	}

	/** Puts what's missing in the results of the Exchange's search box, so one letter finds it. Before RuneLite's own search, which leaves it alone then. */
	@Subscribe(priority = 1)
	public void onGrandExchangeSearched(GrandExchangeSearched event)
	{
		RunView now = run;
		boolean packing = now != null && now.packing != null && now.packing.getStep() == Packing.Step.BUY;
		String typed = client.getVarcStrValue(VarClientID.MESLAYERINPUT);
		List<Integer> found = packing ? now.packing.search(typed) : sailing.isGuiding() ? sailing.getErrands().search(typed) : making.search(typed);
		if (event.isConsumed() || found.isEmpty())
		{
			return;
		}
		short[] ids = new short[found.size()];
		for (int i = 0; i < ids.length; i++)
		{
			ids[i] = found.get(i).shortValue();
		}
		event.consume();
		client.setGeSearchResultIndex(0);
		client.setGeSearchResultCount(ids.length);
		client.setGeSearchResultIds(ids);
	}

	/** The teleports on the player. */
	private Set<Integer> getTeleports()
	{
		Set<Integer> teleports = Teleport.allItems();
		teleports.retainAll(stock.total(BAG, WORN).keySet());
		return teleports;
	}

	private boolean isNear(Slot slot)
	{
		return isNear(WayFinder.tile(slot), NEAR_TILES);
	}

	/** Like {@link #isNear}, but upstairs and on deck count too. */
	private boolean isAround(WorldPoint tile, int tiles)
	{
		Player player = client.getLocalPlayer();
		return player != null && tile != null && player.getWorldLocation().distanceTo2D(tile) <= tiles;
	}

	private boolean isNear(WorldPoint tile, int tiles)
	{
		Player player = client.getLocalPlayer();
		return player != null && tile != null && player.getWorldLocation().distanceTo(tile) <= tiles;
	}

	/** Where the player is, or for a copy of a place such as a house, which place it was copied from. */
	private WorldPoint realTile()
	{
		Player player = client.getLocalPlayer();
		return player == null ? null : client.getTopLevelWorldView().isInstance() ? WorldPoint.fromLocalInstance(client, player.getLocalLocation()) : player.getWorldLocation();
	}

	/** Ticks off the jumps the player has made, by where they've landed. @return whether that changed */
	private boolean countHops()
	{
		int before = hopsDone;
		hopsDone = way == null ? before : Scenery.countDone(client, way.travel, before);
		return hopsDone != before;
	}

	private void findNextStop()
	{
		packing = false;
		run = null;
		pointOutItems();
		guideOverlay.refresh();
		// Leave out anything skipped or dealt with since the run started.
		View now = view;
		later = later.stream().filter(s -> now != null && now.patches.containsKey(s) && now.patches.get(s).isDue()).collect(Collectors.toList());
		if (guide.isActive())
		{
			askWhereNext();
		}
		else if (!later.isEmpty())
		{
			startTrip(later);
			return;
		}
		else
		{
			wayFinder.clear();
			prompt = null;
			if (now != null)
			{
				autoRun.runOver(now.patches, planned);
			}
			sumUp();
			dirty = true;
			forgetRun();
			String other = backToOther();
			if (other != null)
			{
				turnTo(other);
			}
		}
		showPanel();
	}

	/** Says how the run went. */
	private void sumUp()
	{
		long now = now();
		long done = planned.stream().filter(s -> finished.contains(s) || !readPatch(s, now).isDue()).count();
		lastRun = done == 0 ? "" : Format.count((int) done, "stop") + (startedAt == 0 ? "" : ", "
			+ Format.number(client.getSkillExperience(pack.skill()) - startXp) + " Farming XP in " + Format.time((now - startedAt + 59) / 60)) + ".";
		if (!lastRun.isEmpty())
		{
			say("Farming run done: " + lastRun);
		}
	}

	/** Packs for as many of these patches as fit and keeps the rest for another trip. */
	private void startTrip(List<Slot> patches)
	{
		View now = view;
		List<List<Slot>> split = now == null ? List.of(patches) : tripsFor(now, patches);
		if (patches.isEmpty())
		{
			return;
		}
		later = split.stream().skip(1).flatMap(List::stream).collect(Collectors.toList());
		trip++;
		trips = trip + split.size() - 1;
		guide.start(split.get(0));
		detour = false;
		setTravel();
		poolGuide.reset();
		packing = true;
		packingStep = null;
		bankChecked = false;
		viewBefore = null;
		run = null;
		followRun();
	}

	/** For when what there is to travel with has changed. */
	private void findOtherWay()
	{
		setTravel();
		if (!packing && !guide.hasArrived())
		{
			askWhereNext();
		}
	}

	/** Tells Shortest Path what to travel with on this run. */
	private void setTravel()
	{
		Map<String, Object> settings = config.packTeleports() ? WayFinder.itemSettings(config.minigameTeleports(), spells().canCast(Teleport.VARROCK_TAB)) : new HashMap<>();
		if (detour || mushtrees.isMissing())
		{
			// It's all of them or none.
			settings.put("useMagicMushtrees", false);
		}
		if (config.packTeleports())
		{
			settings.putAll(houseSettings());
		}
		if (!settings.isEmpty())
		{
			wayFinder.adjust(settings);
		}
	}

	/** Heads for a patch. Called when Shortest Path answers, or when it doesn't. */
	private void go(WayFinder.Way next)
	{
		hopsDone = 0;
		if (packing)
		{
			way = next;
			run = null;
			if (config.drawPath())
			{
				wayFinder.draw(next.slot);
			}
			followPacking();
			return;
		}
		if (!guide.isActive() || (guide.getCurrent() != null && guide.hasArrived()))
		{
			return;
		}
		boolean treeless = bySpiritTree && next.travel.stream().noneMatch(h -> h.label.contains("Spirit tree"));
		if (onlyNearby && !next.late && (!next.found || treeless))
		{
			// Can't get to those from here after all, or not the way it was meant.
			onlyNearby = false;
			wayFinder.ask(stopsLeft());
			return;
		}
		if (next.travel.stream().anyMatch(Mushtrees::isJump))
		{
			// Without the mushtrees there's no way out of the swamp, so then the line doesn't go through it.
			detour = true;
			setTravel();
			next.goAround();
		}
		way = next;
		run = null;
		if (next.tiles > 0)
		{
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, TILES + next.slot.getKey(), next.tiles);
		}
		guide.goTo(next.slot);
		onDeck = false;
		if (config.drawPath())
		{
			drawWay(next.slot);
		}
		followRun();
		pointOutItems();
	}

	private void startRun()
	{
		clientThread.invokeLater(() ->
		{
			setAuto(true);
			farm();
		});
	}

	/** Something for the boat or someone to hire. @param name nothing to go on with training */
	private void errand(String name)
	{
		if (!name.isEmpty())
		{
			pauseRun();
			making.stop();
		}
		sailing.setErrand(name);
	}

	private void startSailing()
	{
		clientThread.invokeLater(() ->
		{
			pauseRun();
			making.stop();
			sailing.start();
		});
	}

	/** Goes on with the skill whose page was opened, if the player had started it. The other one waits. */
	private void swapTo(String page)
	{
		if (page.equals(SAILING_PAGE))
		{
			sailing.refresh();
		}
		View now = view;
		if (now != null)
		{
			// All of them for the menu, which has a line about each.
			Arrays.stream(Craft.values()).filter(c -> page.isEmpty() || c.getLabel().equals(page)).forEach(making::refresh);
		}
		if (page.equals(SAILING_PAGE) && guide.isActive() && sailing.isOn())
		{
			pauseRun();
			sailing.start();
		}
		else if (page.equals(FARMING_PAGE) && sailing.isGuiding() && now != null && isRunWaiting(now))
		{
			farm();
		}
	}

	/** Whether a run was put aside that can still go on. Just opening a page never starts a new one. */
	private boolean isRunWaiting(View now)
	{
		SavedRun saved = SavedRun.read(configManager.getRSProfileConfiguration(NaspConfig.GROUP, RUN));
		return saved != null && now() - saved.time <= AWAY_SECONDS
			&& (!saved.working.isEmpty() || !stillDue(now, saved.left).isEmpty() || !stillDue(now, saved.later).isEmpty());
	}

	/** Opens a skill's page, unless the player has the menu open. */
	private void turnTo(String page)
	{
		if (!config.page().isEmpty() && !config.page().equals(page))
		{
			configManager.setConfiguration(NaspConfig.GROUP, "page", page);
			SwingUtilities.invokeLater(() -> pages.open(page));
		}
	}

	/** Goes on with the run that was put aside, or starts one. Sailing waits until it's over. */
	private void farm()
	{
		if (guide.isActive())
		{
			return;
		}
		sailing.pause();
		making.pause();
		if (!continueRun())
		{
			startAll();
		}
		if (!guide.isActive())
		{
			backToOther();
		}
	}

	/** Goes on with what was waiting for a run, if anything was. @return the page it's on, or null */
	private String backToOther()
	{
		Craft craft = making.getSaved();
		if (craft != null)
		{
			making.start(craft);
			return craft.getLabel();
		}
		if (sailing.isOn())
		{
			sailing.start();
			return SAILING_PAGE;
		}
		return null;
	}

	/** Puts the run aside for something else. */
	private void pauseRun()
	{
		if (!guide.isActive())
		{
			return;
		}
		saveRun(true);
		if (view != null)
		{
			// Only something new is worth interrupting for.
			autoRun.runOver(view.patches, view.patches.keySet());
		}
		endGuide();
	}

	/** Keeps note of the run in progress, now and then with the time even if nothing changed. */
	private void saveRun(boolean paused)
	{
		if (!guide.isActive())
		{
			return;
		}
		String now = SavedRun.write(0, paused, !packing, guide.getLeft(), later, guide.getHalfDone());
		if (!now.equals(savedRun) || ticks - savedAt >= REREAD_TICKS)
		{
			savedRun = now;
			savedAt = ticks;
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, RUN, SavedRun.write(now(), paused, !packing, guide.getLeft(), later, guide.getHalfDone()));
		}
	}

	private void forgetRun()
	{
		savedRun = "";
		configManager.unsetRSProfileConfiguration(NaspConfig.GROUP, RUN);
	}

	/** @return whether there was a run to go on with, not too long ago and with something left to do */
	private boolean continueRun()
	{
		SavedRun saved = SavedRun.read(configManager.getRSProfileConfiguration(NaspConfig.GROUP, RUN));
		View now = view;
		if (saved == null || now == null)
		{
			return false;
		}
		forgetRun();
		List<Slot> left = stillDue(now, saved.left);
		List<Slot> rest = stillDue(now, saved.later);
		Slot working = now.patches.keySet().stream().filter(s -> s.getKey().equals(saved.working)).findFirst().orElse(null);
		if (now() - saved.time > AWAY_SECONDS || (left.isEmpty() && rest.isEmpty() && working == null))
		{
			return false;
		}
		// Whatever has become ready since then goes on a later trip, since it isn't packed for.
		dueTrips(now).stream().flatMap(List::stream).filter(s -> !left.contains(s) && !rest.contains(s) && !s.equals(working)).forEach(rest::add);
		planned = new HashSet<>(left);
		finished.clear();
		planned.addAll(rest);
		trip = 0;
		startedAt = 0;
		boolean unpacked = saved.packed && isUnpacked(now, left, saved.paused);
		if (!saved.packed || unpacked || (left.isEmpty() && working == null))
		{
			left.addAll(rest);
			startTrip(left);
			if (unpacked && working != null)
			{
				guide.finish(working);
			}
			return guide.isActive();
		}
		guide.start(left);
		if (working != null)
		{
			guide.finish(working);
		}
		later = rest;
		trip = 1;
		trips = rest.isEmpty() ? 1 : 2;
		packing = false;
		run = null;
		resume();
		showPanel();
		return true;
	}

	/** Whether things packed for these patches have been put away since. What gets used up along the way doesn't count. */
	private boolean isUnpacked(View now, List<Slot> left, boolean paused)
	{
		if (left.isEmpty() || !stock.hasSeen(BAG))
		{
			return false;
		}
		// Partway through a run, the teleport that led here is gone and that's fine. So are the coins for the boat, and having no rake for a patch that was just picked.
		boolean midway = !paused || left.stream().anyMatch(this::isNear);
		return packingFor(now, left, true).getLines().stream().filter(l -> l.toTake > 0).map(l -> l.need.getItemId())
			.anyMatch(id -> !Stamina.allItems().contains(id) && !(midway && isUsedUp(id)));
	}

	/** Whether there's less of something as the run goes on, apart from what goes in the patches. */
	static boolean isUsedUp(int item)
	{
		return item == ItemID.RAKE || item == ItemID.COINS || GardenPie.ITEMS.contains(item) || Revival.RUNES.contains(item) || Revival.POUCHES.contains(item) || Teleport.allItems().contains(item);
	}

	private static List<Slot> stillDue(View now, List<String> keys)
	{
		List<Slot> due = now.patches.entrySet().stream().filter(e -> e.getValue().isDue() && keys.contains(e.getKey().getKey())).map(Map.Entry::getKey)
			.collect(Collectors.toList());
		if (now.hespori != null && now.hespori.isDue() && keys.contains(Hespori.SLOT.getKey()))
		{
			due.add(0, Hespori.SLOT);
		}
		return due;
	}

	/** After logging in, goes on with whatever the player was being guided through. */
	private void comeBack()
	{
		if (!comeBack || view == null || ticks - loggedInAt < SETTLE_TICKS)
		{
			return;
		}
		comeBack = false;
		Arrays.stream(Craft.values()).forEach(making::refresh);
		if (guide.isActive() || sailing.isGuiding() || making.isGuiding())
		{
			return;
		}
		SavedRun saved = SavedRun.read(configManager.getRSProfileConfiguration(NaspConfig.GROUP, RUN));
		// One that never got past the bank is only asked about.
		boolean farming = saved != null && saved.packed && (!saved.paused || !sailing.isOn() && making.getSaved() == null) && continueRun();
		if (!farming)
		{
			backToOther();
		}
	}

	/** What the Sailing page is guiding the player to, or null if it isn't. */
	SailingView getSailing()
	{
		return sailing.isGuiding() ? sailing.getView() : null;
	}

	/** What to click in the inventory at a charting spot or for an errand, or null. */
	Supply getChartingTool()
	{
		return deck.getTool() != null || !sailing.isGuiding() ? deck.getTool() : sailing.getErrands().getUse();
	}

	/** What to mend the boat with right now, or null. */
	RepairKit getRepairKit()
	{
		return config.sailHealth() && sailing.isAboard() && sailing.getHealth().isHurt() ? sailing.getHealth().getKit() : null;
	}

	/** Doors, stairs and the like on the way to the next place. The bigger jumps are pointed out by themselves. */
	List<Hop> getShortClicks()
	{
		WayFinder.Way road = making.isGuiding() ? making.getWay() : way;
		return road == null ? List.of() : road.clicks.stream().filter(Hop::isShort).collect(Collectors.toList());
	}

	/** The next jump to make, for whichever skill is being guided, or null. */
	Hop getNextHop()
	{
		if (making.isGuiding())
		{
			return making.getNextHop();
		}
		RunView now = run;
		SailingView sail = getSailing();
		if (now != null && !now.arrived && (poolGuide.isGoingHome() || poolGuide.getPool() != null))
		{
			return poolGuide.isGoingHome() ? homeSpell ? PoolGuide.HOME_SPELL : PoolGuide.HOME : null;
		}
		return now != null ? now.arrived ? null : now.next : sail == null || sail.arrived ? null : sail.next;
	}

	/** Whether there are empty buckets in the inventory. */
	boolean hasEmptyBuckets()
	{
		return stock.total(BAG).containsKey(ItemID.BUCKET_EMPTY);
	}

	boolean isOffering()
	{
		return offering;
	}

	private void changeSailing(String setting, Object value)
	{
		configManager.setConfiguration(NaspConfig.GROUP, setting, value);
	}

	/** Shows what's new about Sailing. Called on the client thread. */
	private void showSailing()
	{
		SailingView now = sailing.getView();
		// Sailing doesn't need Time Tracking.
		List<String> advice = Helpers.advice(n -> n.equals(Helpers.TIME_TRACKING) ? Helpers.State.ON : stateOf(n));
		String status = now == null ? "" : now.level >= now.goal ? "Level " + now.level + ", goal reached"
			: "Level " + now.level + " to " + now.goal + (now.method == null ? "" : ", " + Format.hours(now.road.getHours()));
		SwingUtilities.invokeLater(() ->
		{
			sailingPanel.setAdvice(advice);
			sailingPanel.show(now);
			pages.setStatus(SAILING_PAGE, status);
		});
	}

	private void startAll()
	{
		View now = view;
		if (now != null && !guide.isActive())
		{
			trip = 0;
			List<Slot> due = dueTrips(now).stream().flatMap(List::stream).collect(Collectors.toList());
			planned = new HashSet<>(due);
			finished.clear();
			startXp = client.getSkillExperience(pack.skill());
			startedAt = now();
			startTrip(due);
		}
	}

	/** A trip to the Hespori and nothing else. Any run that was put aside is planned again after it. */
	private void startHespori()
	{
		clientThread.invokeLater(() ->
		{
			if (view == null || view.hespori == null || guide.isActive())
			{
				return;
			}
			sailing.pause();
			making.pause();
			forgetRun();
			trip = 0;
			planned = new HashSet<>(List.of(Hespori.SLOT));
			finished.clear();
			startXp = client.getSkillExperience(pack.skill());
			startedAt = now();
			startTrip(List.of(Hespori.SLOT));
		});
	}

	/** The patches that can start a run: trees until the goal is reached, and the rest if the player wants runs in between. */
	private Map<Slot, PatchReading> worthARun(View now)
	{
		return now.patches.entrySet().stream()
			.filter(e -> now.extras.contains(e.getKey()) ? now.on.contains(Extra.SHORT_RUNS) || !now.on.contains(Extra.TREES) : now.level < now.goalLevel)
			.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
	}

	/** Nobody wants to be sent off in the middle of a fight. */
	private boolean isFighting()
	{
		Player player = client.getLocalPlayer();
		Actor target = player == null ? null : player.getInteracting();
		NPCComposition now = target instanceof NPC ? ((NPC) target).getTransformedComposition() : null;
		return now != null && now.getActions() != null && Arrays.asList(now.getActions()).contains("Attack");
	}

	/** Asks about a run when there's one to do, if the player has left that on and isn't somewhere they can't farm. */
	private void offerRun()
	{
		// The run can be started from the panel as well, and then there's nothing left to ask.
		if (prompt != null && (ticks >= promptUntil || guide.isActive()))
		{
			prompt = null;
			offering = false;
		}
		View now = view;
		// Someone who has just logged in wants to know what's ready, not wait for the last one.
		boolean fresh = ticks - loggedInAt < FRESH_TICKS;
		// At sea a run can wait until the player's ashore.
		if (now == null || comeBack || guide.isActive() || (sailing.isGuiding() && sailing.isAboard()) || ticks - loggedInAt < SETTLE_TICKS
			|| !autoRun.shouldAsk(worthARun(now), now(), !fresh) || !client.getWorldType().contains(WorldType.MEMBERS)
			|| client.getTopLevelWorldView().isInstance())
		{
			return;
		}
		// It's up to the player. Asks once for each lot of patches.
		autoRun.asked(now.patches);
		offering = true;
		List<Integer> soon = AutoRun.soon(worthARun(now));
		prompt = Format.count(now.due, "stop") + (soon.isEmpty() ? "" : ", " + soon.size() + " more in " + Collections.max(soon) + " min") + ". " + (sailing.isGuiding() ? "Go now, or keep sailing?" : making.isGuiding() ? "Go now, or keep going?" : isFighting() ? "Go now, or keep fighting?" : "Go now?");
		promptUntil = ticks + (fresh ? LOGIN_PROMPT_TICKS : PROMPT_TICKS);
		notifier.notify(config.notifyReady(), "Farming run ready: " + Format.count(now.due, "stop") + ".");
	}

	/** Picks the run up again after logging back in. Shortest Path may have forgotten the way. */
	private void resume()
	{
		resume = false;
		if (!guide.isActive())
		{
			return;
		}
		setTravel();
		if (packing)
		{
			packingStep = null;
		}
		else
		{
			askWhereNext();
		}
	}

	/** What the "run ready" message says, or null when it isn't up. */
	String getPrompt()
	{
		return prompt;
	}

	void closePrompt()
	{
		prompt = null;
		if (offering)
		{
			offering = false;
			clientThread.invokeLater(() ->
			{
				farm();
				if (guide.isActive())
				{
					turnTo(FARMING_PAGE);
				}
			});
		}
	}

	String getSnoozeLabel()
	{
		int minutes = config.snoozeMinutes();
		return "Snooze " + (minutes % 60 == 0 ? minutes / 60 + "h" : minutes + "m");
	}

	boolean isQuiet()
	{
		// Who has runs on gets asked, and doesn't need a box on top of that.
		return sailing.isGuiding() || making.isGuiding() || autoRun.isOn() || autoRun.isQuiet(now());
	}

	void snooze()
	{
		clientThread.invokeLater(() ->
		{
			setAuto(true);
			autoRun.snooze(now() + config.snoozeMinutes() * 60L);
			putAway();
		});
	}

	void turnOff()
	{
		clientThread.invokeLater(() ->
		{
			setAuto(false);
			putAway();
		});
	}

	/** Ends the run for good. Goes back to sailing if that was waiting for it. */
	private void putAway()
	{
		boolean farming = guide.isActive();
		endGuide();
		forgetRun();
		if (farming)
		{
			backToOther();
		}
	}

	private void setAuto(boolean on)
	{
		autoRun.set(on);
		configManager.setRSProfileConfiguration(NaspConfig.GROUP, AUTO, on);
	}

	private static long now()
	{
		return Instant.now().getEpochSecond();
	}

	private void nextStop()
	{
		clientThread.invokeLater(() ->
		{
			if (packing)
			{
				findNextStop();
			}
			else if (guide.getCurrent() != null)
			{
				guide.next();
				findNextStop();
			}
		});
	}

	private void endGuide()
	{
		guide.stop();
		prompt = null;
		offering = false;
		later = List.of();
		trip = 0;
		packing = false;
		toShop = false;
		onDeck = false;
		clearPacking();
		run = null;
		pointOutItems();
		wayFinder.clear();
		guideOverlay.refresh();
		showPanel();
	}

	private void showPanel()
	{
		View now = view;
		RunView stop = run;
		boolean running = guide.isActive();
		String snooze = getSnoozeLabel();
		boolean on = autoRun.isOn();
		String note = autoNote();
		List<String> advice = Helpers.advice(this::stateOf);
		SwingUtilities.invokeLater(() ->
		{
			panel.setAuto(on, note, snooze);
			panel.setAdvice(advice);
			panel.show(now, stop, running);
			pages.setStatus(FARMING_PAGE, now == null ? "" : "Level " + now.level + ", " + (now.due == 0 ? "everything's growing" : Format.count(now.due, "stop") + " ready"));
		});
	}

	/** Tells the player what will happen by itself next. */
	private String autoNote()
	{
		long now = now();
		if (autoRun.isSnoozed(now))
		{
			return "Snoozed until " + Format.clock(LocalDateTime.now(), (autoRun.getSnoozedUntil() - now + 59) / 60) + ".";
		}
		return (lastRun.isEmpty() ? "" : "Last run: " + lastRun + " ") + (autoRun.isOn() ? "You'll be asked when the next run is ready."
			: "Start one and from then on you'll be asked when your trees are ready.");
	}

	private void startOver()
	{
		account = configManager.getRSProfileKey();
		// Another account's plan mustn't start a run on this one.
		request++;
		view = null;
		autoRun.load(configManager.getRSProfileConfiguration(NaspConfig.GROUP, AUTO, Boolean.class), configManager.getRSProfileConfiguration(NaspConfig.GROUP, ASKED), now() - AWAY_SECONDS);
		askedShown = autoRun.getState();
		loggedInAt = ticks;
		endGuide();
		readyWatch.reset();
		hesporiWatch.reset();
		bankSeenAt = ticks - BANK_TICKS;
		quests.clear();
		unsaved.clear();
		stock.clear();
		sailing.reset();
		making.reset();
		deck.reset();
		fittings.reset();
		cargo.reset();
		savedRun = "";
		lastRun = "";
		comeBack = true;
		wasSailing = sailing.isOn();
		stock.load(BANK, configManager.getRSProfileConfiguration(NaspConfig.GROUP, BANK));
		stock.load(VAULT, configManager.getRSProfileConfiguration(NaspConfig.GROUP, VAULT));
		// The game only tells about these when they change, so this is for a plugin that's switched on halfway through playing.
		for (int id : new int[]{InventoryID.INV, InventoryID.WORN})
		{
			ItemContainer held = client.getItemContainer(id);
			if (held != null)
			{
				read(id, held.getItems());
			}
		}
		dirty = true;
		plannedAt = ticks - REPLAN_TICKS;
	}

	private void readQuests()
	{
		Stream.of(pack.unlocks().stream().map(u -> u.getNeed().getQuest()).filter(q -> q != null), Teleport.quests().stream(), CropPack.quests().stream())
			.flatMap(s -> s).distinct()
			.forEach(q -> quests.put(q, q.getState(client)));
	}

	/** Copies everything a plan needs on the client thread, then does the maths off it. */
	private void replan()
	{
		Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
		levels.put(pack.skill(), client.getRealSkillLevel(pack.skill()));
		levels.put(Skill.HUNTER, client.getRealSkillLevel(Skill.HUNTER));
		pack.unlocks().stream().map(u -> u.getNeed().getSkill()).filter(s -> s != null)
			.forEach(s -> levels.put(s, client.getRealSkillLevel(s)));
		Account account = new Account(levels, quests, client.getVarbitValue(VarbitID.IRONMAN) != 0);
		int xp = client.getSkillExperience(pack.skill());

		Map<Integer, Long> prices = new HashMap<>();
		for (Option option : pack.options())
		{
			for (int id : new int[]{option.getPlant().getItemId(), option.getPayment().getItemId()})
			{
				prices.computeIfAbsent(id, i -> (long) itemManager.getItemPrice(i));
			}
		}

		Stream.of(Stream.of(ItemID.SPADE, ItemID.RAKE, ItemID.DIBBER), Teleport.allItems().stream(), Stamina.allItems().stream(), CropPack.items().stream(),
			BirdHouses.items().stream(), Stream.of(ItemID.BRONZE_AXE, ItemID.GARDEN_PIE, ItemID.MAGIC_ROOTS)).flatMap(s -> s)
			.forEach(id -> prices.put(id, (long) itemManager.getItemPrice(id)));

		long now = now();
		Map<Slot, PatchReading> readings = new LinkedHashMap<>();
		for (Slot slot : pack.slots())
		{
			readings.put(slot, readPatch(slot, now));
		}

		Map<Slot, PatchReading> others = new LinkedHashMap<>();
		Stream.concat(CropPack.slots().stream(), BirdHouses.slots().stream())
			.filter(s -> s != CropPack.HARMONY || client.getVarbitValue(VarbitID.MORYTANIA_DIARY_ELITE_COMPLETE) == 1)
			.forEach(s -> others.put(s, readPatch(s, now)));
		others.put(Hespori.SLOT, readPatch(Hespori.SLOT, now));
		Set<Extra> on = switchedOn();
		if (!on.contains(Extra.TREES))
		{
			others.putAll(readings);
		}
		Extras extras = new Extras(on, others, contract(), crops);

		Map<Integer, Integer> owned = stock.total();
		Map<Integer, Integer> atHand = stock.total(BAG, NOTES, BANK);
		boolean bankSeen = stock.hasSeen(BANK);
		Set<String> skipped = skipped();
		Picks picks = picks();
		SpendStyle style = config.spendStyle();
		int runs = config.runsPerDay();
		int goal = config.goalLevel();
		int buyDays = config.buyDays();

		boolean safePark = isParkSafe();
		boolean pies = config.gardenPie() && (!account.isIronman() || GardenPie.carried(owned) != -1);
		int mine = ++request;
		executor.submit(() ->
		{
			int level = account.level(pack.skill());
			SkillPack open = pies ? GardenPie.on(pack) : pack;
			View next = build(picks.narrow(safePark ? FarmingPack.safeInPark(open) : open, level), account, xp, prices, readings, owned, atHand, bankSeen, skipped, style, runs, goal, buyDays, extras);
			Planner free = new Planner(pack, prices, style, runs, goal);
			next.choices = next.patches.keySet().stream().filter(s -> extras.hasTrees()).map(Slot::getKind).distinct().map(k -> picks.choice(pack, free, k, level)).filter(c -> c != null)
				.collect(Collectors.toList());
			clientThread.invokeLater(() ->
			{
				if (mine == request)
				{
					view = next;
					tellWhenReady(next);
					pointOutItems();
					showPanel();
				}
			});
		});
	}

	private void tellWhenReady(View next)
	{
		if (!hesporiWatch.update(next.hespori == null ? Map.of() : Map.of(Hespori.SLOT, next.hespori)).isEmpty())
		{
			notifier.notify(config.notifyReady(), "Hespori is ready to fight.");
		}
		List<Slot> done = readyWatch.update(next.patches);
		// A run that starts by itself says so then.
		if (!done.isEmpty() && !guide.isActive() && !autoRun.isOn() && !isQuiet())
		{
			notifier.notify(config.notifyReady(), ReadyWatch.message(done, next.due));
		}
	}

	private Set<Extra> switchedOn()
	{
		Set<Extra> on = EnumSet.noneOf(Extra.class);
		if (config.trees())
		{
			on.add(Extra.TREES);
		}
		if (config.trees() && config.pickFruit())
		{
			on.add(Extra.FRUIT);
		}
		if (config.trees() && config.digRoots())
		{
			on.add(Extra.ROOTS);
		}
		if (config.gardenPie())
		{
			on.add(Extra.PIE);
		}
		if (config.herbs())
		{
			on.add(Extra.HERBS);
		}
		if (config.birdHouses())
		{
			on.add(Extra.BIRD_HOUSES);
		}
		if (config.contracts())
		{
			on.add(Extra.CONTRACTS);
		}
		if (config.hespori())
		{
			on.add(Extra.HESPORI);
		}
		if (config.shortRuns())
		{
			on.add(Extra.SHORT_RUNS);
		}
		return on;
	}

	private void setExtra(Extra extra, boolean on)
	{
		configManager.setConfiguration(NaspConfig.GROUP, extra.key, on);
		replanSoon();
	}

	private PatchReading readPatch(Slot slot, long now)
	{
		if (slot.getKind().equals(CropPack.CONTRACT))
		{
			return PatchReading.of(contract() == null ? PatchReading.State.EMPTY : PatchReading.State.GROWING, 0);
		}
		if (slot.getKind().equals(BirdHouses.KIND))
		{
			return BirdHouses.read(configManager.getRSProfileConfiguration(TIME_TRACKING, slot.getKey()), now);
		}
		return reader.read(slot.getKind(), configManager.getRSProfileConfiguration(TIME_TRACKING, slot.getKey()), now,
			configManager.getRSProfileConfiguration(TIME_TRACKING, "farmTickOffset", Integer.class),
			configManager.getRSProfileConfiguration(TIME_TRACKING, "farmTickOffsetPrecision", Integer.class));
	}

	/** @param atHand what's in the bank and inventory, so without the seed vault */
	static View build(SkillPack pack, Account account, int xp, Map<Integer, Long> prices, Map<Slot, PatchReading> readings,
		Map<Integer, Integer> owned, Map<Integer, Integer> atHand, boolean bankSeen, Set<String> skipped, SpendStyle style, int runs, int goal, int buyDays, Extras extras)
	{
		View view = new View();
		view.level = account.level(pack.skill());
		view.goalLevel = goal;
		view.progress = Math.min(1, xp / (double) Experience.getXpForLevel(goal));
		view.ironman = account.isIronman();
		view.bankSeen = bankSeen;
		view.buyDays = buyDays;

		view.patches = new LinkedHashMap<>();
		view.skipped = new ArrayList<>();
		Map<String, Growing> growing = new HashMap<>();
		Planner planner = new Planner(pack, prices, style, runs, goal);
		readings.forEach((slot, reading) ->
		{
			if (!extras.hasTrees())
			{
				return;
			}
			if (skipped.contains(slot.getKey()))
			{
				view.skipped.add(slot);
				return;
			}
			if (!slot.isOpen(account) || pack.levelAt(slot, view.level) < slot.getLevel() || planner.best(slot.getKind(), view.level) == null)
			{
				return;
			}
			view.patches.put(slot, reading);
			if (reading.toGrowing() != null)
			{
				growing.put(slot.getKey(), reading.toGrowing());
			}
		});
		view.plan = planner.plan(account, xp, growing, extras.hasTrees() ? skipped : pack.slots().stream().map(Slot::getKey).collect(Collectors.toSet()));
		view.prices = prices;
		view.planting = new HashMap<>();
		view.plan.getSteps().stream().filter(s -> s.getDay() == 0).forEach(s -> view.planting.put(s.getSlot().getKey(), s.getOption()));
		extras.addTo(view, account, prices, atHand, skipped);
		int roots = FarmingPack.magicRoots(view.level);
		long worth = roots * prices.getOrDefault(ItemID.MAGIC_ROOTS, 0L);
		view.notes.put(Extra.ROOTS, "Chop magic trees yourself for " + Format.count(roots, "root") + " each" + (view.ironman || worth == 0 ? "" : ", about " + Format.gp(worth)) + ". Slower, and logs take up room");
		view.due = (int) view.patches.values().stream().filter(PatchReading::isDue).count();
		List<Option> planting = view.patches.entrySet().stream().filter(e -> e.getValue().isDue()).map(e -> view.planting.get(e.getKey().getKey()))
			.filter(o -> o != null).map(o -> CropPack.orCoins(o, atHand)).collect(Collectors.toList());
		view.worth = planting.stream().mapToDouble(Option::getXp).sum();
		view.now = new BuyList(planting, atHand, prices);
		// Herbs and bird houses come round every day, but a contract only needs its seeds once.
		view.buy = new BuyList(view.plan, buyDays, owned, prices, true, view.extras.stream().filter(s -> view.planting.containsKey(s.getKey()))
			.flatMap(s -> Collections.nCopies(s.equals(view.contract) ? 1 : buyDays * runs, view.planting.get(s.getKey())).stream()).collect(Collectors.toList()));
		view.unlocks = extras.hasTrees() ? RankedUnlock.rank(pack, planner, view.plan, account, xp, growing, skipped) : List.of();
		Advisor.advise(view, xp, planner.startingXp());
		return view;
	}

	/** Saves the goal the player picked in the panel and plans again right away. */
	private void setGoal(int level)
	{
		configManager.setConfiguration(NaspConfig.GROUP, "goalLevel", level);
		replanSoon();
	}

	private void replanSoon()
	{
		clientThread.invokeLater(() ->
		{
			dirty = true;
			plannedAt = ticks - REPLAN_TICKS;
		});
	}

	/** On a run, makes a patch that needs work the next stop. Otherwise just draws the way there. */
	private void showTheWay(Slot slot)
	{
		clientThread.invokeLater(() ->
		{
			if (guide.isActive() && readPatch(slot, now()).isDue())
			{
				packing = false;
				guide.goTo(slot);
				way = new WayFinder.Way(slot, List.of(), true);
				hopsDone = 0;
				run = null;
				onlyNearby = false;
				wayFinder.ask(List.of(slot));
			}
			else
			{
				wayFinder.draw(slot);
			}
		});
	}

	private Set<String> skipped()
	{
		String saved = configManager.getRSProfileConfiguration(NaspConfig.GROUP, SKIPPED);
		return saved == null || saved.isEmpty() ? Set.of() : new HashSet<>(Arrays.asList(saved.split(",")));
	}

	private Picks picks()
	{
		return new Picks(configManager.getRSProfileConfiguration(NaspConfig.GROUP, PICKS));
	}

	/** @param option what to plant from now on, or null to leave it to the plan */
	private void pick(String kind, Option option)
	{
		clientThread.invokeLater(() ->
		{
			Picks picks = picks();
			picks.set(kind, option);
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, PICKS, picks.save());
			dirty = true;
		});
	}

	private void setSkipped(Slot slot, boolean skip)
	{
		clientThread.invokeLater(() ->
		{
			Set<String> skipped = new TreeSet<>(skipped());
			if (skip)
			{
				skipped.add(slot.getKey());
			}
			else
			{
				skipped.remove(slot.getKey());
			}
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, SKIPPED, String.join(",", skipped));
			dirty = true;
			if (skip)
			{
				drop(List.of(slot));
			}
		});
	}

	/** Takes stops out of the run that's going on. */
	private void drop(List<Slot> stops)
	{
		if (!guide.isActive())
		{
			return;
		}
		// There's none yet while packing, and these lists don't take that for an answer.
		Slot next = guide.getCurrent();
		boolean hadNext = next != null && stops.contains(next);
		stops.forEach(guide::drop);
		if (hadNext || !guide.isActive())
		{
			findNextStop();
		}
	}

	private Set<Integer> itemIds()
	{
		Set<Integer> ids = pack.options().stream()
			.flatMap(o -> Stream.of(o.getPlant().getItemId(), o.getSeedId(), o.getPayment().getItemId()))
			.collect(Collectors.toSet());
		ids.addAll(List.of(ItemID.SPADE, ItemID.RAKE, ItemID.COINS, ItemID.DIBBER, ItemID.FAIRY_ENCHANTED_SECATEURS, ItemID.SECATEURS, ItemID.PLANT_CURE, ItemID.BUCKET_EMPTY));
		ids.addAll(GardenPie.ITEMS);
		ids.add(ItemID.HESPORI_SEED);
		Arrays.stream(AXES).forEach(a -> ids.add(a[0]));
		ids.addAll(CropPack.items());
		ids.addAll(BirdHouses.items());
		ids.addAll(Refit.items());
		ids.addAll(RepairKit.items());
		ids.addAll(Errands.items());
		ids.addAll(Chart.toolItems());
		ids.addAll(Teleport.allItems());
		ids.addAll(Stamina.allItems());
		ids.addAll(Revival.items());
		ids.addAll(Recipe.items());
		ids.addAll(Upgrade.items());
		ids.addAll(STAVES);
		ids.addAll(SEED_BOXES);
		return ids;
	}
}
