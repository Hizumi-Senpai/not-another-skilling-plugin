package com.keida.nasp;

import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.making.Craft;
import com.keida.nasp.making.MakePlan;
import com.keida.nasp.making.Recipe;
import com.keida.nasp.sailing.RateMeter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import net.runelite.api.Client;
import net.runelite.api.Experience;
import net.runelite.api.GameObject;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.game.ItemManager;

/** Takes the player through making things: buy what's missing, take out an inventory, go to where it's done, and back again. */
class MakeGuide
{
	private static final int NEAR = 12;
	private static final int REPLAN_TICKS = 10;
	private static final int DEFAULT_GOAL = 99;
	private static final String SAVED = "making";

	private final Client client;
	private final ConfigManager configManager;
	private final ItemManager itemManager;
	private final NaspConfig config;
	private final BankTab bankTab;
	private final Stock stock;
	private final BiConsumer<Craft, MakeView> show;
	private final WayFinder wayFinder;
	private final Map<Craft, RateMeter> meters = new HashMap<>();
	private final Map<Integer, Long> prices = new HashMap<>();
	/** What the player is being shown, or null. */
	private Craft on;
	private MakeView view;
	private Packing packing;
	private WayFinder.Way way;
	private String asked = "";
	private boolean drawn;
	private GameObject station;
	private int ticks;
	/** The stock, bank and place the page was last worked out for, in one number. */
	private int seen;
	private int lastXp;
	/** What's in the inventory and can be used, so without notes, and how many slots are free. */
	private Map<Integer, Integer> carried = Map.of();
	private int empty;

	MakeGuide(Client client, ConfigManager configManager, ItemManager itemManager, NaspConfig config, BankTab bankTab, Stock stock, EventBus eventBus, BiConsumer<Craft, MakeView> show)
	{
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

	/** What to click once there, or null. */
	GameObject getStation()
	{
		return station;
	}

	Hop getNextHop()
	{
		return on == null || view == null || view.here || view.travel.isEmpty() ? null : view.travel.get(0);
	}

	/** @param carried what's in the inventory, without notes @param empty how many slots are free */
	void setCarried(Map<Integer, Integer> carried, int empty)
	{
		this.carried = carried;
		this.empty = empty;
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
		packing = null;
		station = null;
		way = null;
		wayFinder.clear();
		if (was != null && client.getLocalPlayer() != null)
		{
			refresh(was);
		}
	}

	/** Asks for the way again. Call when Shortest Path may have forgotten it. */
	void askAgain()
	{
		asked = "";
	}

	/** Forgets how fast it went, for another account. */
	void reset()
	{
		pause();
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

	/** Works a page out again, for when it's opened or something changed. */
	void refresh(Craft craft)
	{
		int xp = client.getSkillExperience(craft.getSkill());
		int level = Experience.getLevelForXp(xp);
		String goal = configManager.getConfiguration(NaspConfig.GROUP, "goal" + craft.getLabel());
		MakeView now = new MakeView();
		now.craft = craft;
		now.level = level;
		now.goal = GoalPicker.clamp(GoalPicker.parse(goal == null ? "" : goal, DEFAULT_GOAL), level);
		now.progress = Math.min(1, xp / (double) Experience.getXpForLevel(now.goal));
		now.prices = prices(craft);
		now.ironman = client.getVarbitValue(VarbitID.IRONMAN) != 0;
		Map<Integer, Integer> owned = stock.total(NaspPlugin.BAG, NaspPlugin.NOTES, NaspPlugin.WORN, NaspPlugin.BANK);
		now.closed = closed(craft, owned);
		now.plan = new MakePlan(Recipe.of(craft).stream().filter(r -> !now.closed.containsKey(r.getName())).collect(Collectors.toList()), xp, now.goal, config.spendStyle(), now.prices, configManager.getConfiguration(NaspConfig.GROUP, "make" + craft.getLabel()));
		RateMeter meter = meters.get(craft);
		now.actual = meter == null ? 0 : meter.getRate();
		MakePlan.Leg leg = now.now();
		if (leg != null)
		{
			MakePlan.shopping(leg).forEach(s -> now.have.put(s, owned.getOrDefault(s.getItemId(), 0)));
			now.ready = Math.min(leg.count, leg.recipe.countFrom(owned));
			now.left = leg.count;
			now.tip = tip(craft, leg.recipe, owned);
			if (craft == on)
			{
				guide(now, leg, owned);
			}
		}
		view = craft == on ? now : view;
		show.accept(craft, now);
	}

	/** What the player can't make at any level yet, and why. */
	private Map<String, String> closed(Craft craft, Map<Integer, Integer> owned)
	{
		Map<Quest, Boolean> quests = new EnumMap<>(Quest.class);
		Map<String, String> closed = new LinkedHashMap<>();
		for (Recipe recipe : Recipe.of(craft))
		{
			Quest quest = recipe.getQuest();
			Supply missing = recipe.getMissing(owned);
			if (quest != null && !quests.computeIfAbsent(quest, this::isFarEnough))
			{
				closed.put(recipe.getName(), (quest == Quest.THE_GIANT_DWARF ? "Start " : "Finish ") + quest.getName() + " first");
			}
			else if (missing != null)
			{
				closed.put(recipe.getName(), "Needs " + missing.getName().toLowerCase(Locale.ENGLISH));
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
		Recipe.of(craft).forEach(r ->
		{
			prices.computeIfAbsent(r.getMade(), id -> (long) itemManager.getItemPrice(id));
			r.getInputs().forEach(i -> prices.computeIfAbsent(i.getItemId(), id -> (long) itemManager.getItemPrice(id)));
		});
		// A copy, because the page reads it on another thread.
		return new HashMap<>(prices);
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
			return "A servant can fetch planks from the bank for you, so you don't have to leave.";
		}
		return recipe.getPlace() == Craft.BLAST_FURNACE ? "The Blast Furnace costs coins to use below 60 Smithing, and to have the dwarves run it." : null;
	}

	private void guide(MakeView now, MakePlan.Leg leg, Map<Integer, Integer> owned)
	{
		Recipe recipe = leg.recipe;
		Map<Integer, Integer> bag = new HashMap<>(stock.total(NaspPlugin.WORN));
		carried.forEach((id, n) -> bag.merge(id, n, Integer::sum));
		long ready = recipe.countFrom(bag);
		boolean tools = recipe.getTools().stream().allMatch(t -> bag.containsKey(t.getItemId()));
		boolean near = recipe.getPlace() == null || isNear(recipe.getPlace().x, recipe.getPlace().y);
		packing = Packing.gear(MakePlan.load(recipe, Math.max(1, Math.min(leg.count, now.ready))), bag, owned, true);
		List<Slot> to;
		if (now.ready == 0 || recipe.getTools().stream().anyMatch(t -> !owned.containsKey(t.getItemId())))
		{
			now.step = MakeView.Step.BUY;
			now.todo = (now.ironman ? "Get what's missing below." : "Buy what's missing below at the Grand Exchange.") + " It takes " + Format.number(leg.count) + " to get to level " + leg.to + ".";
			to = now.ironman ? List.of() : List.of(Banks.EXCHANGE);
		}
		else if (ready == 0 || !tools || (bankTab.isBankOpen() && !packing.getToTake().isEmpty()))
		{
			now.step = MakeView.Step.TAKE;
			// Notes can't be used, and they come out of the bank as the real thing.
			boolean notes = recipe.getInputs().stream().anyMatch(i -> stock.total(NaspPlugin.BAG).getOrDefault(i.getItemId(), 0) > carried.getOrDefault(i.getItemId(), 0));
			now.todo = (notes ? "Bank your notes first. " : packing.getSlotsToClear(empty) > 0 ? "Put the rest away first. " : "") + "Take " + packing.getToTake().stream().map(l -> Format.number(l.getTakeNow()) + " x " + l.need.getName().toLowerCase(Locale.ENGLISH)).collect(Collectors.joining(", "));
			to = Banks.ALL;
		}
		else
		{
			now.step = near ? MakeView.Step.MAKE : MakeView.Step.GO;
			now.todo = recipe.getCraft().describe(recipe) + ".";
			to = recipe.getPlace() == null ? List.of() : List.of(new Slot("make." + recipe.getPlace().name, recipe.getPlace().name, "MAKE", 1, recipe.getPlace().x, recipe.getPlace().y));
		}
		now.here = to.isEmpty() || to.stream().anyMatch(s -> isNear(s.getX(), s.getY())) || bankTab.isBankOpen();
		String question = now.step + recipe.getName() + now.here;
		if (!question.equals(asked))
		{
			asked = question;
			way = null;
			drawn = false;
			wayFinder.clear();
			if (!now.here)
			{
				wayFinder.ask(to);
			}
		}
		if (way != null && !now.here)
		{
			now.travel = new ArrayList<>(way.travel);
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
		station = now.step == MakeView.Step.MAKE ? findStation(recipe) : null;
	}

	private GameObject findStation(Recipe recipe)
	{
		String name = recipe.getPlace() == Craft.BLAST_FURNACE ? "Conveyor belt" : recipe.getCraft().getStation();
		return name == null ? null : Scenery.find(client, client.getLocalPlayer().getWorldLocation(), NEAR, o ->
		{
			ObjectComposition shape = client.getObjectDefinition(o.getId());
			return shape != null && shape.getName() != null && shape.getName().endsWith(name);
		});
	}

	private boolean isNear(int x, int y)
	{
		WorldPoint at = client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldLocation();
		return at != null && (at.distanceTo2D(new WorldPoint(x, y, 0)) <= NEAR || (Scenery.isHouse(at) && client.getVarbitValue(VarbitID.POH_HOUSE_LOCATION) != 0 && x == Craft.PRAYER.getPlace().x));
	}

	void onTick()
	{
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
		wayFinder.onTick();
		if (ticks++ % REPLAN_TICKS == 0 || changed())
		{
			refresh(on);
		}
	}

	/** Whether the player has something else on them, or has arrived, since the page was worked out. */
	private boolean changed()
	{
		MakePlan.Leg leg = view == null ? null : view.now();
		int now = stock.getVersion() * 4 + (bankTab.isBankOpen() ? 2 : 0) + (leg != null && leg.recipe.getPlace() != null && isNear(leg.recipe.getPlace().x, leg.recipe.getPlace().y) ? 1 : 0);
		boolean changed = now != seen;
		seen = now;
		return changed;
	}
}
