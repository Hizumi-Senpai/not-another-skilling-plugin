package com.keida.naspconstruction;

import com.google.inject.Provides;
import com.keida.naspconstruction.making.Craft;
import com.keida.naspconstruction.making.Recipe;
import com.keida.naspconstruction.making.Room;
import com.keida.naspconstruction.making.Upgrade;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Skill;
import net.runelite.api.TileObject;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.input.KeyManager;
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

/** Passes on what happens in the game, and takes turns with the NASP plugins for other skills. What to do is up to {@link MakeGuide}. */
@PluginDescriptor(
	name = "NASP-Construction",
	description = "Not Another Skilling Plugin, for Construction. What to build on the way to your goal and for your house, what to bring, and where to click",
	tags = {"construction", "poh", "house", "butler", "servant", "portal nexus", "pool", "mahogany homes", "planks", "99", "goal", "guide", "nasp", "not another"}
)
@PluginDependency(BankTagsPlugin.class)
public class NaspConstructionPlugin extends Plugin
{
	static final String BAG = "bag";
	static final String BANK = "bank";
	static final String WORN = "worn";
	/** What's in the inventory as notes, which can't be built with. */
	static final String NOTES = "notes";
	/** What to pick on a clerk for the Grand Exchange. */
	static final String EXCHANGE = "Exchange";
	/** Where the Construction part of Not Another Skilling Plugin kept its things before it got a plugin of its own, and whether they've been taken over. */
	private static final String BEFORE = "notanotherskillingplugin";
	private static final String MOVED = "moved";
	/** Settings both have. */
	private static final List<String> SETTINGS = List.of("goalConstruction", "makeConstruction", "houseWishes", "houseBoosts", "spendStyle", "drawPath", "highlightPatch", "showBox",
		"highlightItems", "openBankTab", "packTeleports", "leftClickTeleports", "minigameTeleports");
	/** What both keep for each account. */
	private static final List<String> SAVED = List.of(BANK, "houseBuilt", "nexusTeleports", "servantHired", "roomsAtHome", "contract", "making");
	/** What to do with the portal of the player's house, with an empty spot in it, and with what was just built there. */
	private static final Set<String> BUILDING = Set.of("Build mode", "Build", "Remove");
	/** The same for what's there to stay, such as a pool on top of a smaller one. */
	private static final Set<String> KEEPING = Set.of("Build mode", "Build", "Upgrade");
	/** What to do with things in someone else's house. */
	private static final Set<String> WORKING = Set.of("Repair", "Remove", "Build");
	private static final List<Integer> POUCHES = List.of(ItemID.DIVINE_RUNE_POUCH, ItemID.DIVINE_RUNE_POUCH_TROUVER, ItemID.BH_RUNE_POUCH, ItemID.BH_RUNE_POUCH_TROUVER);
	/** The kind of rune in each part of a rune pouch, and how many. */
	private static final int[][] RUNES = {{VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_QUANTITY_1}, {VarbitID.RUNE_POUCH_TYPE_2, VarbitID.RUNE_POUCH_QUANTITY_2},
		{VarbitID.RUNE_POUCH_TYPE_3, VarbitID.RUNE_POUCH_QUANTITY_3}, {VarbitID.RUNE_POUCH_TYPE_4, VarbitID.RUNE_POUCH_QUANTITY_4},
		{VarbitID.RUNE_POUCH_TYPE_5, VarbitID.RUNE_POUCH_QUANTITY_5}, {VarbitID.RUNE_POUCH_TYPE_6, VarbitID.RUNE_POUCH_QUANTITY_6}};
	/** With up to this many slots to spare, taking all of something is fine. */
	private static final int LEFT_OVER = 3;
	private static final int DEPOSIT_TICKS = 2;
	/** How often the page looks again at what the player has, while it's open. */
	private static final int LOOK_TICKS = 5;
	/** How long the bank has to stay the same before it's saved. */
	private static final int SAVE_TICKS = 5;
	/** Lets the game settle after logging in before going on. Just ahead of NASP-Farming, so that one knows. */
	private static final int SETTLE_TICKS = 6;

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
	private PluginManager pluginManager;
	@Inject
	private ClientToolbar clientToolbar;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private KeyManager keyManager;
	@Inject
	private ConstructionConfig config;
	@Inject
	private TeleportClick teleportClick;
	@Inject
	private BankTab bankTab;
	@Inject
	private GuideOverlay guideOverlay;
	@Inject
	private ItemOverlay itemOverlay;
	@Inject
	private DestinationOverlay destinationOverlay;
	@Inject
	private NextStepBox nextStepBox;

	private final Stock stock = new Stock(itemIds());
	private final BankClicks bankClicks = new BankClicks();
	private MakeGuide making;
	private Turns turns;
	private MakePanel panel;
	private Pages pages;
	private NavigationButton button;
	private int ticks;
	private int loggedInAt;
	private boolean loggedOut;
	/** Whether to go on with what the player was doing when they last played. */
	private boolean comeBack;
	/** When the bank last changed without being saved yet, or -1. */
	private int unsavedSince = -1;
	/** Which account everything here is about, or null before the first login. */
	private String account;
	/** What to take out of the bank while that's open, or null. */
	private Packing packingList;
	private int emptySlots = Packing.INVENTORY;
	private int depositedAt = -DEPOSIT_TICKS - 1;
	/** Whether something changed that the page doesn't show yet. */
	private boolean stale;
	/** Whether Shortest Path is on. Kept, because it's drawn every frame and there are hundreds of plugins to go through. */
	private volatile boolean hasPath;

	@Provides
	ConstructionConfig provideConfig(ConfigManager manager)
	{
		return manager.getConfig(ConstructionConfig.class);
	}

	@Override
	protected void startUp()
	{
		moveSettings();
		turns = new Turns(Skill.CONSTRUCTION.getName(), eventBus::post);
		making = new MakeGuide(client, configManager, itemManager, config, bankTab, stock, eventBus, this::show, this::spells);
		panel = new MakePanel((label, id) -> itemManager.getImage(id).addTo(label), Craft.CONSTRUCTION, () -> clientThread.invokeLater(this::start), () -> clientThread.invokeLater(this::stop),
			name -> clientThread.invokeLater(() -> making.pick(Craft.CONSTRUCTION, name)), level -> clientThread.invokeLater(() -> making.setGoal(Craft.CONSTRUCTION, level)),
			(part, on) -> clientThread.invokeLater(() -> making.wish(part, on)));
		pages = new Pages(panel);
		button = NavigationButton.builder()
			.tooltip("NASP-Construction")
			.icon(ImageUtil.loadImageResource(getClass(), "icon.png"))
			.priority(7)
			.panel(pages)
			.build();
		clientToolbar.addNavigation(button);
		overlays().forEach(overlayManager::add);
		keyManager.registerKeyListener(destinationOverlay.buildKey);
		hasPath = pathState() == Helpers.State.ON;
		clientThread.invokeLater(bankTab::start);
		clientThread.invokeLater(this::startOver);
	}

	@Override
	protected void shutDown()
	{
		overlays().forEach(overlayManager::remove);
		keyManager.unregisterKeyListener(destinationOverlay.buildKey);
		clientToolbar.removeNavigation(button);
		clientThread.invokeLater(() ->
		{
			making.pause();
			turns.lead(false);
			guideOverlay.refresh();
			bankTab.stop();
			saveBank();
			stock.clear();
		});
	}

	private List<Overlay> overlays()
	{
		return Arrays.asList(guideOverlay, itemOverlay, destinationOverlay, nextStepBox);
	}

	/** Takes over the settings from before Construction had a plugin of its own. Only once, and the old ones stay. */
	private void moveSettings()
	{
		if (configManager.getConfiguration(ConstructionConfig.GROUP, MOVED) != null)
		{
			return;
		}
		for (String key : SETTINGS)
		{
			String before = configManager.getConfiguration(BEFORE, key);
			if (before != null)
			{
				configManager.setConfiguration(ConstructionConfig.GROUP, key, before);
			}
		}
		configManager.setConfiguration(ConstructionConfig.GROUP, MOVED, true);
	}

	/** The same for what was saved about this account: the bank, and what's in the player's house. */
	private void moveAccount()
	{
		if (account == null || configManager.getRSProfileConfiguration(ConstructionConfig.GROUP, MOVED) != null)
		{
			return;
		}
		for (String key : SAVED)
		{
			String before = configManager.getRSProfileConfiguration(BEFORE, key);
			if (before != null)
			{
				configManager.setRSProfileConfiguration(ConstructionConfig.GROUP, key, before);
			}
		}
		configManager.setRSProfileConfiguration(ConstructionConfig.GROUP, MOVED, true);
	}

	/** Starts from what was saved about the account that's logged in. */
	private void startOver()
	{
		account = configManager.getRSProfileKey();
		moveAccount();
		turns.lead(false);
		stock.clear();
		unsavedSince = -1;
		making.reset();
		comeBack = true;
		loggedInAt = ticks;
		stock.load(BANK, configManager.getRSProfileConfiguration(ConstructionConfig.GROUP, BANK));
		// The game only tells about these when they change, so this is for a plugin that's switched on halfway through playing.
		for (int id : new int[]{InventoryID.INV, InventoryID.WORN})
		{
			ItemContainer held = client.getItemContainer(id);
			if (held != null)
			{
				read(id, held.getItems());
			}
		}
	}

	/** Leads the way, after whichever skill was doing that has made room. */
	private void start()
	{
		turns.lead(true);
		making.start(Craft.CONSTRUCTION);
	}

	private void stop()
	{
		making.stop();
		turns.lead(false);
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			loggedOut = true;
		}
		// This also comes after every loading screen.
		else if (event.getGameState() == GameState.LOGGED_IN && loggedOut)
		{
			loggedOut = false;
			loggedInAt = ticks;
			making.askAgain();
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
		if (event.getPlugin().getName().equals(Helpers.SHORTEST_PATH))
		{
			hasPath = pathState() == Helpers.State.ON;
			// Asks for the way again, now that there's someone to answer.
			clientThread.invokeLater(() ->
			{
				making.askAgain();
				stale = true;
			});
		}
	}

	private Helpers.State pathState()
	{
		return pluginManager.getPlugins().stream().filter(p -> Helpers.SHORTEST_PATH.equals(p.getName())).findFirst()
			.map(p -> pluginManager.isPluginActive(p) ? Helpers.State.ON : Helpers.State.OFF).orElse(Helpers.State.MISSING);
	}

	/** Whether there's anyone to work out and draw the way. */
	boolean hasShortestPath()
	{
		return hasPath;
	}

	@Subscribe
	public void onPluginMessage(PluginMessage message)
	{
		making.onMessage(message);
		if (turns.isTakenOver(message))
		{
			// A farm run is a break. Anything else takes this one's place.
			if (Skill.FARMING.getName().equals(turns.getOther()))
			{
				making.pause();
			}
			else
			{
				making.stop();
			}
			turns.lead(false);
		}
		else if (turns.isFreed(message) && making.getSaved() != null && !comeBack)
		{
			start();
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		stale |= event.getSkill() == Skill.CONSTRUCTION;
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		// What's saved for an account is our own bookkeeping, and nothing the player changed.
		stale |= event.getGroup().equals(ConstructionConfig.GROUP) && event.getProfile() == null;
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		read(event.getContainerId(), event.getItemContainer().getItems());
	}

	private void read(int id, Item[] all)
	{
		String place = id == InventoryID.BANK ? BANK : id == InventoryID.INV ? BAG : id == InventoryID.WORN ? WORN : null;
		if (place == null)
		{
			return;
		}
		Map<Integer, Integer> items = new HashMap<>();
		Map<Integer, Integer> notes = new HashMap<>();
		int used = 0;
		for (Item item : all)
		{
			used += item.getId() > 0 ? 1 : 0;
			// What's left behind in a bank for an item that's gone counts as one of it, but it isn't.
			if (item.getId() > 0 && item.getQuantity() > 0 && itemManager.getItemComposition(item.getId()).getPlaceholderTemplateId() <= 0)
			{
				int plain = itemManager.canonicalize(item.getId());
				(place.equals(BANK) || plain == item.getId() ? items : notes).merge(plain, item.getQuantity(), Integer::sum);
			}
		}
		if (place.equals(BAG))
		{
			emptySlots = Packing.INVENTORY - used;
			stale |= stock.set(NOTES, notes);
			making.setCarried(items, emptySlots);
		}
		if (!place.equals(BANK))
		{
			stale |= stock.set(place, items);
		}
		// Closing the bank can report it as empty for a moment.
		else if (!items.isEmpty() && stock.setAll(BANK, items))
		{
			stale = true;
			unsavedSince = ticks;
		}
	}

	/** What's in the bank is a lot of text, so saving it waits until the player is done moving things. */
	private void saveBank()
	{
		if (unsavedSince >= 0 && account != null && account.equals(configManager.getRSProfileKey()))
		{
			configManager.setRSProfileConfiguration(ConstructionConfig.GROUP, BANK, stock.save(BANK));
		}
		unsavedSince = -1;
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		ticks++;
		if (unsavedSince >= 0 && ticks - unsavedSince >= SAVE_TICKS)
		{
			saveBank();
		}
		if (comeBack && ticks - loggedInAt >= SETTLE_TICKS)
		{
			comeBack = false;
			if (making.getSaved() != null && turns.getOther() == null)
			{
				start();
			}
		}
		if (client.getGameState() == GameState.LOGGED_IN)
		{
			making.onTick();
			if (stale && !making.isGuiding() && pages.isOpen() && ticks % LOOK_TICKS == 0)
			{
				stale = false;
				making.refresh(Craft.CONSTRUCTION);
			}
			guideOverlay.refresh();
		}
		packingList = making.isGuiding() && bankTab.isBankOpen() && !making.isBuying() ? making.getPacking() : null;
		itemOverlay.refresh(stock.total(BAG).keySet(), stock.total(WORN).keySet());
		bankTab.refresh(packingList, this::isWrongWay, packingList != null && making.isFetching() && config.openBankTab());
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (event.getType() == ChatMessageType.GAMEMESSAGE)
		{
			making.onChat(event.getMessage());
		}
	}

	/** Puts what's missing in the results of the Exchange's search box, so one letter finds it. Before RuneLite's own search, which leaves it alone then. */
	@Subscribe(priority = 1)
	public void onGrandExchangeSearched(GrandExchangeSearched event)
	{
		List<Integer> found = making.search(client.getVarcStrValue(VarClientID.MESLAYERINPUT));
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

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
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
	}

	/** After the swaps the player set up themselves, so this one ends up on top. */
	@Subscribe(priority = -1)
	public void onPostMenuSort(PostMenuSort event)
	{
		if (bankTab.isActive())
		{
			teleportClick.nothing(InterfaceID.Bankmain.ITEMS, this::isLeftAlone);
		}
		if (!config.leftClickTeleports() || !making.isGuiding())
		{
			return;
		}
		if (bankTab.isBankOpen())
		{
			MenuEntry top = teleportClick.top();
			Widget spot = top == null ? null : top.getWidget();
			if (spot != null && spot.getId() == InterfaceID.Bankmain.ITEMS)
			{
				int missing = missing(spot.getItemId());
				teleportClick.take("Withdraw", missing, missing == 0 ? 0 : mostOf(spot, missing));
			}
		}
		// What comes later ends up on top.
		Hop next = making.getNextHop();
		teleportClick.swap(next);
		if (making.isBuilding())
		{
			teleportClick.build();
		}
		if (making.isMaking())
		{
			sortMaking(making.getView().now().recipe, making.getStation());
		}
		if (making.isBuilding() && !making.isBrewing())
		{
			teleportClick.noSearching();
		}
		String teller = bankTab.isBankOpen() ? null : getTeller();
		if (teller != null)
		{
			teleportClick.swap(n -> true, teller);
			teleportClick.object("booth", teller::equals);
		}
		if (next != null && next.getFairyCode() != null)
		{
			teleportClick.fairyRing(next.getFairyCode());
		}
	}

	/** Left clicks for building and removing furniture, and for whoever there is to talk to. */
	private void sortMaking(Recipe recipe, TileObject station)
	{
		NPC person = making.getPerson();
		if (person != null)
		{
			teleportClick.swap(n -> n == person, recipe.isContract() ? "Contract" : "Talk-to");
		}
		if (recipe.isContract())
		{
			teleportClick.object(i -> station != null && i == station.getId(), WORKING::contains);
		}
		// Making tea goes by the game's own clicks.
		else if (station != null && !making.isBrewing())
		{
			int id = station.getId();
			if (Room.DOORS.contains(id))
			{
				teleportClick.door(station.getLocalLocation());
				return;
			}
			boolean staying = recipe.isForHouse() && !recipe.getOthers().contains(id) && !recipe.getRoom().equals(Room.KITCHEN.getLabel());
			// Some take up two spots next to each other.
			teleportClick.object(i -> i == id || recipe.getSpots().contains(i), recipe.isTeleport() && recipe.getSpots().contains(id) ? "Configuration"::equals : staying ? KEEPING::contains : BUILDING::contains);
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

	/** What the packing list says about something in the bank, or null if it isn't on there. */
	private Packing.Line lineFor(int item)
	{
		int id = itemManager.canonicalize(item);
		return packingList == null ? null : packingList.getLines().stream().filter(l -> l.need.getItemId() == id).findFirst().orElse(null);
	}

	/** Whether a stray click on something in the bank would take too many, or a note where the item is needed. */
	private boolean isLeftAlone(int item)
	{
		Packing.Line line = lineFor(item);
		return line != null && (line.isTaken() || isWrongWay(line) || bankClicks.isEnough(line.need.getItemId(), line.need.getQuantity(), ticks));
	}

	/** How many of something in the bank still have to come out, or 0 if that's none, or not like this. */
	private int missing(int item)
	{
		Packing.Line line = lineFor(item);
		return line == null || line.isTaken() || isWrongWay(line) ? 0 : bankClicks.missing(line.need.getItemId(), line.need.getQuantity(), line.need.getQuantity() - line.toTake, ticks);
	}

	/** How many taking all of something would be: what's in the bank, or less when what's missing fills the inventory. */
	private int mostOf(Widget item, int missing)
	{
		Packing.Line line = lineFor(item.getItemId());
		boolean piles = line == null || itemManager.getItemComposition(item.getItemId()).isStackable();
		// Right after putting something away it isn't known yet how much room there is.
		// A plank or two over saves a lot of clicks, and it's for the next one.
		boolean last = packingList.getLines().stream().allMatch(l -> l == line || l.isTaken());
		boolean filling = !piles && emptySlots >= missing && emptySlots <= missing + (last ? LEFT_OVER : 0) && ticks - depositedAt > DEPOSIT_TICKS;
		return filling ? missing : item.getItemQuantity();
	}

	/** Whether the bank would hand this out as a note, which can't be built with. */
	boolean isWrongWay(Packing.Line line)
	{
		return line.isWrongWay(client.getVarbitValue(VarbitID.BANK_WITHDRAWNOTES) == 1, itemManager.getItemComposition(line.need.getItemId()).isStackable());
	}

	/** What to take out of the bank while that's open, or null. */
	Packing getPackingList()
	{
		return packingList;
	}

	ItemOverlay getItemOverlay()
	{
		return itemOverlay;
	}

	boolean isBankOpen()
	{
		return bankTab.isBankOpen();
	}

	boolean isBankTabShowing()
	{
		return bankTab.isActive();
	}

	MakeGuide getMaking()
	{
		return making;
	}

	/** What to ask for at a bank or the Exchange right now, or null when there's nothing to get. */
	String getTeller()
	{
		return making.isBuying() ? EXCHANGE : making.isGuiding() && making.isFetching() ? "Bank" : null;
	}

	/** Doors, stairs and the like on the way to the next place. The bigger jumps are pointed out by themselves. */
	List<Hop> getShortClicks()
	{
		WayFinder.Way way = making.getWay();
		return way == null ? List.of() : way.clicks.stream().filter(Hop::isShort).collect(Collectors.toList());
	}

	/** The teleports the player can cast. None if they turned those off in Shortest Path, since it wouldn't use them either. */
	private Spells spells()
	{
		Map<Integer, Integer> owned = stock.total(BAG, BANK);
		return !config.packTeleports() || POUCHES.stream().noneMatch(owned::containsKey) || client.getVarbitValue(VarbitID.SPELLBOOK) != Spells.SPELLBOOK
			|| "false".equals(configManager.getConfiguration("shortestpath", "useTeleportationSpells")) ? Spells.none()
			: new Spells(client.getRealSkillLevel(Skill.MAGIC), pouch(), client.getVarpValue(VarPlayerID.ELENAQUEST) >= Spells.KNOWS_ARDOUGNE);
	}

	/** What's in the rune pouch now. */
	private Map<Integer, Integer> pouch()
	{
		Map<Integer, Integer> runes = new HashMap<>();
		EnumComposition kinds = client.getEnum(EnumID.RUNEPOUCH_RUNE);
		for (int[] slot : kinds == null ? new int[0][] : RUNES)
		{
			int kind = client.getVarbitValue(slot[0]);
			if (kind != 0)
			{
				runes.merge(kinds.getIntValue(kind), client.getVarbitValue(slot[1]), Integer::sum);
			}
		}
		return runes;
	}

	/** Brings the page up to date. Called on the client thread. */
	private void show(Craft craft, MakeView view)
	{
		List<String> advice = Helpers.advice(pathState());
		SwingUtilities.invokeLater(() ->
		{
			panel.setAdvice(advice);
			panel.show(view);
		});
	}

	/** Everything in the inventory or worn that's worth keeping count of. */
	private static Set<Integer> itemIds()
	{
		Set<Integer> ids = new HashSet<>(Set.of(ItemID.COINS));
		ids.addAll(POUCHES);
		ids.addAll(Recipe.items());
		ids.addAll(Upgrade.items());
		ids.addAll(Teleport.allItems());
		return ids;
	}
}
