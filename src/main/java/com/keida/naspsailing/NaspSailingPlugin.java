package com.keida.naspsailing;

import com.google.inject.Provides;
import com.keida.naspsailing.core.Supply;
import com.keida.naspsailing.sailing.Chart;
import com.keida.naspsailing.sailing.Refit;
import com.keida.naspsailing.sailing.RepairKit;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Skill;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeSearched;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.OverheadTextChanged;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarClientID;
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

/** Passes on what happens in the game, and takes turns with the NASP plugins for other skills. What to do is up to {@link SailingGuide}. */
@PluginDescriptor(
	name = "NASP-Sailing",
	description = "Not Another Skilling Plugin, for Sailing. The fastest way to your next level: what to do, where to go and what to bring",
	tags = {"sailing", "courier", "port tasks", "charting", "sea", "barracuda", "trial", "salvaging", "trawling", "bounty", "boat", "99", "goal", "guide", "nasp", "not another"}
)
@PluginDependency(BankTagsPlugin.class)
public class NaspSailingPlugin extends Plugin
{
	static final String BAG = "bag";
	static final String BANK = "bank";
	static final String WORN = "worn";
	/** What's in the inventory as notes, which can't be built with. */
	static final String NOTES = "notes";
	/** Where the Sailing part of Not Another Skilling Plugin kept its things before it got a plugin of its own, and whether they've been taken over. */
	private static final String BEFORE = "notanotherskillingplugin";
	private static final String MOVED = "moved";
	/** Settings both have. */
	private static final List<String> SETTINGS = List.of("sailingGoal", "sailCharting", "sailCouriers", "sailTrials", "sailSalvaging", "sailAlert", "sailBoost",
		"sailRapids", "sailHealth", "sailTrialMarks", "sailClicks", "sailQuiet", "drawPath", "highlightPatch", "showBox", "highlightItems", "openBankTab",
		"packTeleports", "leftClickTeleports", "minigameTeleports");
	/** What's saved about Sailing starts with this. */
	private static final String SAILING = "sailing";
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
	private SailingConfig config;
	@Inject
	private SailingGuide guide;
	@Inject
	private Deck deck;
	@Inject
	private Fittings fittings;
	@Inject
	private DeckClicks deckClicks;
	@Inject
	private TeleportClick teleportClick;
	@Inject
	private BankTab bankTab;
	@Inject
	private SpeedBoost speedBoost;
	@Inject
	private RaceLine raceLine;
	@Inject
	private MapMarks map;
	@Inject
	private SeaOverlay sea;
	@Inject
	private Cargo cargo;
	@Inject
	private ShoalOverlay shoal;
	@Inject
	private CourseOverlay course;
	@Inject
	private SailingOverlay sailingOverlay;
	@Inject
	private ItemOverlay itemOverlay;
	@Inject
	private BoardOverlay boardOverlay;
	@Inject
	private YardOverlay yard;
	@Inject
	private SpotAlert spotAlert;
	@Inject
	private CrateLabels crateLabels;
	@Inject
	private DestinationOverlay destinationOverlay;
	@Inject
	private NextStepBox nextStepBox;
	@Inject
	private BoatHealthBox healthBox;

	private final Stock stock = new Stock(itemIds());
	private final BankClicks bankClicks = new BankClicks();
	private Turns turns;
	private SailingPanel panel;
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
	/** Whether Shortest Path is on. Kept, because it's drawn every frame and there are hundreds of plugins to go through. */
	private volatile boolean hasPath;

	@Provides
	SailingConfig provideConfig(ConfigManager manager)
	{
		return manager.getConfig(SailingConfig.class);
	}

	@Override
	protected void startUp()
	{
		moveSettings();
		turns = new Turns(Skill.SAILING.getName(), eventBus::post);
		panel = new SailingPanel((label, id) -> itemManager.getImage(id).addTo(label), this::set, () -> clientThread.invokeLater(this::start), () -> clientThread.invokeLater(this::stop),
			name -> clientThread.invokeLater(() -> errand(name)), level -> set("sailingGoal", level));
		pages = new Pages(panel);
		guide.begin(stock, this::show);
		button = NavigationButton.builder()
			.tooltip("NASP-Sailing")
			.icon(ImageUtil.loadImageResource(getClass(), "icon.png"))
			.priority(7)
			.panel(pages)
			.build();
		clientToolbar.addNavigation(button);
		overlays().forEach(overlayManager::add);
		hasPath = pathState() == Helpers.State.ON;
		clientThread.invokeLater(bankTab::start);
		clientThread.invokeLater(this::startOver);
	}

	@Override
	protected void shutDown()
	{
		overlays().forEach(overlayManager::remove);
		clientToolbar.removeNavigation(button);
		clientThread.invokeLater(() ->
		{
			guide.pause();
			turns.lead(false);
			sailingOverlay.refresh();
			speedBoost.stop();
			raceLine.stop();
			map.stop();
			bankTab.stop();
			saveBank();
			stock.clear();
		});
	}

	private List<Overlay> overlays()
	{
		return Arrays.asList(sea, raceLine, shoal, course, sailingOverlay, boardOverlay, yard, spotAlert, crateLabels, itemOverlay, destinationOverlay, nextStepBox, healthBox);
	}

	/** Takes over the settings from before Sailing had a plugin of its own. Only once, and the old ones stay. */
	private void moveSettings()
	{
		if (configManager.getConfiguration(SailingConfig.GROUP, MOVED) != null)
		{
			return;
		}
		for (String key : SETTINGS)
		{
			String before = configManager.getConfiguration(BEFORE, key);
			if (before != null)
			{
				configManager.setConfiguration(SailingConfig.GROUP, key, before);
			}
		}
		configManager.setConfiguration(SailingConfig.GROUP, MOVED, true);
	}

	/** The same for what was saved about this account: the bank, and how far the player got. */
	private void moveAccount()
	{
		if (account == null || configManager.getRSProfileConfiguration(SailingConfig.GROUP, MOVED) != null)
		{
			return;
		}
		List<String> keys = configManager.getRSProfileConfigurationKeys(BEFORE, account, SAILING);
		for (String key : keys)
		{
			configManager.setRSProfileConfiguration(SailingConfig.GROUP, key, configManager.getRSProfileConfiguration(BEFORE, key));
		}
		String bank = configManager.getRSProfileConfiguration(BEFORE, BANK);
		if (bank != null)
		{
			configManager.setRSProfileConfiguration(SailingConfig.GROUP, BANK, bank);
		}
		configManager.setRSProfileConfiguration(SailingConfig.GROUP, MOVED, true);
	}

	/** Starts from what was saved about the account that's logged in. */
	private void startOver()
	{
		account = configManager.getRSProfileKey();
		moveAccount();
		turns.lead(false);
		stock.clear();
		unsavedSince = -1;
		guide.reset();
		deck.reset();
		fittings.reset();
		cargo.reset();
		comeBack = true;
		loggedInAt = ticks;
		stock.load(BANK, configManager.getRSProfileConfiguration(SailingConfig.GROUP, BANK));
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
		guide.start();
	}

	private void errand(String name)
	{
		if (!name.isEmpty())
		{
			turns.lead(true);
		}
		guide.setErrand(name);
	}

	private void stop()
	{
		guide.stop();
		turns.lead(false);
	}

	private void set(String setting, Object value)
	{
		configManager.setConfiguration(SailingConfig.GROUP, setting, value);
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			loggedOut = true;
			guide.onLogout();
			raceLine.stop();
		}
		// This also comes after every loading screen.
		else if (event.getGameState() == GameState.LOGGED_IN && loggedOut)
		{
			loggedOut = false;
			loggedInAt = ticks;
			guide.askAgain();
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
				guide.askAgain();
				show();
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
		guide.onMessage(message);
		if (turns.isTakenOver(message))
		{
			// A farm run is a break. Anything else takes this one's place.
			if (Skill.FARMING.getName().equals(turns.getOther()))
			{
				guide.pause();
			}
			else
			{
				guide.stop();
			}
			turns.lead(false);
		}
		else if (turns.isFreed(message) && guide.isOn() && !comeBack)
		{
			start();
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		if (event.getSkill() == Skill.SAILING)
		{
			guide.onXp(client.getSkillExperience(Skill.SAILING));
			cargo.onXp();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		// What's saved for an account is our own bookkeeping, and nothing the player changed.
		if (event.getGroup().equals(SailingConfig.GROUP) && event.getProfile() == null)
		{
			clientThread.invokeLater(guide::refresh);
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		read(event.getContainerId(), event.getItemContainer().getItems());
		cargo.read(event.getContainerId(), event.getItemContainer().getItems(), guide.getCargo());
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
		for (Item item : all)
		{
			// What's left behind in a bank for an item that's gone counts as one of it, but it isn't. Notes are no use on a boat.
			if (item.getId() > 0 && item.getQuantity() > 0 && itemManager.getItemComposition(item.getId()).getPlaceholderTemplateId() <= 0)
			{
				int plain = itemManager.canonicalize(item.getId());
				(place.equals(BANK) || plain == item.getId() ? items : notes).merge(plain, item.getQuantity(), Integer::sum);
			}
		}
		if (!place.equals(BANK))
		{
			stock.set(place, items);
			if (place.equals(BAG))
			{
				stock.set(NOTES, notes);
			}
			return;
		}
		// Closing the bank can report it as empty for a moment.
		if (!items.isEmpty())
		{
			guide.sawBank();
			unsavedSince = stock.setAll(BANK, items) ? ticks : unsavedSince;
		}
	}

	/** What's in the bank is a lot of text, so saving it waits until the player is done moving things. */
	private void saveBank()
	{
		if (unsavedSince >= 0 && account != null && account.equals(configManager.getRSProfileKey()))
		{
			configManager.setRSProfileConfiguration(SailingConfig.GROUP, BANK, stock.save(BANK));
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
			if (guide.isOn() && turns.getOther() == null)
			{
				start();
			}
		}
		if (client.getGameState() == GameState.LOGGED_IN)
		{
			if (fittings.refresh())
			{
				guide.refresh();
			}
			cargo.onTick();
			String part = guide.takeNews();
			if (part != null)
			{
				spotAlert.say("You can build your " + part + " now", "You have everything for it. It's in the side panel");
			}
			guide.onTick(pages.isOpen());
			deck.refresh();
			speedBoost.onTick();
			sea.refresh();
			raceLine.refresh();
			shoal.refresh();
			map.refresh();
		}
		// It also stops by itself once the goal is reached.
		turns.lead(guide.isGuiding());
		boolean open = bankTab.isBankOpen();
		packingList = open && guide.isGuiding() ? guide.getPacking() : null;
		itemOverlay.refresh(stock.total(BAG).keySet(), stock.total(WORN).keySet());
		bankTab.refresh(packingList, this::isWrongWay, packingList != null && guide.isFetching() && config.openBankTab() && !packingList.getToTake().isEmpty());
		sailingOverlay.refresh();
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		speedBoost.onChat(event, this);
		guide.onChat(event);
		raceLine.onChat(event);
	}

	/** Crewmates have a lot to say. */
	@Subscribe
	public void onOverheadTextChanged(OverheadTextChanged event)
	{
		if (!(event.getActor() instanceof NPC) || event.getActor().getWorldView().isTopLevel())
		{
			return;
		}
		if (guide.isAboard() && event.getActor().getWorldView() == client.getLocalPlayer().getWorldView() && cargo.hear(event.getOverheadText()) && config.sailFinds())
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
		Widget spot = event.getWidget();
		Packing.Line line = spot == null || spot.getId() != InterfaceID.Bankmain.ITEMS ? null : lineFor(spot.getItemId());
		if (line != null)
		{
			bankClicks.click(line.need.getItemId(), event.getMenuOption(), line.need.getQuantity() - line.toTake, ticks);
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
		if (!config.leftClickTeleports() || !guide.isGuiding())
		{
			return;
		}
		if (bankTab.isBankOpen())
		{
			MenuEntry top = teleportClick.top();
			Widget spot = top == null ? null : top.getWidget();
			if (spot != null && spot.getId() == InterfaceID.Bankmain.ITEMS)
			{
				teleportClick.take("Withdraw", missing(spot.getItemId()), spot.getItemQuantity());
			}
			return;
		}
		deckClicks.next(teleportClick);
		Hop next = getNextHop();
		teleportClick.swap(next);
		if (next != null && next.getFairyCode() != null)
		{
			teleportClick.fairyRing(next.getFairyCode());
		}
		if (guide.isFetching())
		{
			teleportClick.swap(n -> true, "Bank");
			teleportClick.object("booth", "Bank"::equals);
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

	/** Puts what's missing in the results of the Exchange's search box, so one letter finds it. Before RuneLite's own search, which leaves it alone then. */
	@Subscribe(priority = 1)
	public void onGrandExchangeSearched(GrandExchangeSearched event)
	{
		List<Integer> found = guide.getErrands().search(client.getVarcStrValue(VarClientID.MESLAYERINPUT));
		if (event.isConsumed() || found.isEmpty() || !guide.isGuiding())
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

	/** Whether the bank would hand this out as a note, which is no use on a boat. */
	boolean isWrongWay(Packing.Line line)
	{
		return line.getTakeNow() > 0 && !line.isStacking() && client.getVarbitValue(VarbitID.BANK_WITHDRAWNOTES) == 1
			&& !itemManager.getItemComposition(line.need.getItemId()).isStackable();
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

	/** What to click in the inventory at a charting spot or for an errand, or null. */
	Supply getChartingTool()
	{
		return deck.getTool() != null || !guide.isGuiding() ? deck.getTool() : guide.getErrands().getUse();
	}

	/** What to mend the boat with right now, or null. */
	RepairKit getRepairKit()
	{
		return config.sailHealth() && guide.isAboard() && guide.getHealth().isHurt() ? guide.getHealth().getKit() : null;
	}

	/** The next jump to make, or null. */
	Hop getNextHop()
	{
		SailingView now = guide.isGuiding() ? guide.getView() : null;
		return now == null || now.arrived ? null : now.next;
	}

	/** Brings the page up to date. Called on the client thread. */
	private void show()
	{
		SailingView now = guide.getView();
		List<String> advice = Helpers.advice(pathState());
		SwingUtilities.invokeLater(() ->
		{
			panel.setAdvice(advice);
			panel.show(now);
		});
	}

	/** Everything in the inventory or worn that's worth keeping count of. */
	private static Set<Integer> itemIds()
	{
		Set<Integer> ids = new HashSet<>(Set.of(ItemID.COINS));
		ids.addAll(Refit.items());
		ids.addAll(RepairKit.items());
		ids.addAll(Errands.items());
		ids.addAll(Chart.toolItems().stream().collect(Collectors.toSet()));
		ids.addAll(Teleport.allItems());
		return ids;
	}
}
