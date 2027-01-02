package com.keida.naspsailing;

import com.keida.naspsailing.SailingView.Stop;
import com.keida.naspsailing.core.Slot;
import com.keida.naspsailing.core.Supply;
import com.keida.naspsailing.sailing.Boat;
import com.keida.naspsailing.sailing.Chart;
import com.keida.naspsailing.sailing.Crewmate;
import com.keida.naspsailing.sailing.Dock;
import com.keida.naspsailing.sailing.Plans;
import com.keida.naspsailing.sailing.Refit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.runelite.api.Client;
import net.runelite.api.Experience;
import net.runelite.api.TileObject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.ItemManager;

/** Takes the player through getting something for the boat, step by step: the plans, what it's made of, and who builds it. And to new crew. */
class Errands
{
	private static final Supply SPADE = new Supply(ItemID.SPADE, "spade", 1);
	private static final int AT_DIG = 3;
	/** How far across the Shipyard is. */
	private static final int IN_YARD = 40;
	private static final int HAMMER_CRATE = 59732;
	private static final int SAW_CRATE = 59733;
	private static final Set<Integer> HAMMERS = Set.of(ItemID.HAMMER, ItemID.IMCANDO_HAMMER, ItemID.IMCANDO_HAMMER_OFFHAND);
	private static final Set<Integer> SAWS = Set.of(ItemID.POH_SAW, ItemID.EYEGLO_CRYSTAL_SAW, ItemID.WEARABLE_SAW, ItemID.WEARABLE_SAW_OFFHAND);
	/** The stretch of land with the Exchange on it. */
	private static final int MAINLAND = 0;

	private final Client client;
	private final ItemManager itemManager;
	private final Stock stock;
	private final SailingGuide guide;
	/** What to click in the inventory right now, or null, and what to buy. */
	private volatile Supply use;
	private volatile List<Supply> shopping = List.of();
	/** What the player had everything for on their boat at the Shipyard, or nothing. */
	private String building = "";

	Errands(Client client, ItemManager itemManager, Stock stock, SailingGuide guide)
	{
		this.client = client;
		this.itemManager = itemManager;
		this.stock = stock;
		this.guide = guide;
	}

	Supply getUse()
	{
		return use;
	}

	/** What's missing with a word that starts with what's typed at the Exchange. */
	List<Integer> search(String typed)
	{
		String start = typed == null ? "" : typed.toLowerCase(Locale.ENGLISH).replace(" ", "");
		return start.isEmpty() ? List.of() : shopping.stream().filter(s ->
		{
			String[] words = s.getName().toLowerCase(Locale.ENGLISH).split(" ");
			return IntStream.range(0, words.length).anyMatch(i -> String.join("", List.of(words).subList(i, words.length)).startsWith(start));
		}).map(Supply::getItemId).collect(Collectors.toList());
	}

	static Set<Integer> items()
	{
		Set<Integer> items = Plans.items().collect(Collectors.toSet());
		items.add(SPADE.getItemId());
		items.addAll(HAMMERS);
		items.addAll(SAWS);
		return items;
	}

	/** Where to go next for an errand, or null once there's nothing left to do for it. @param errand the name of a part or a crewmate */
	List<Stop> stops(String errand, WorldPoint here)
	{
		use = null;
		shopping = List.of();
		SailingView view = guide.getView();
		List<Stop> next = view == null ? null : view.refit != null && errand.equals(view.refit.getName()) ? refit(view, here)
			: view.crew != null && errand.equals(view.crew.getName()) ? List.of(crew(view.crew)) : null;
		if (next == null || !guide.isAboard() || next.stream().anyMatch(s -> s.dock != null || s.x == here.getX()))
		{
			return next;
		}
		// Everything else is easiest from the mainland.
		return guide.docks().stream().filter(d -> d.getLand() == MAINLAND).map(d ->
		{
			Stop dock = new Stop(d.getName(), List.of("Dock here. After that: " + next.get(0).title + "."), d.getX(), d.getY(), -1);
			dock.dock = d;
			dock.sail = true;
			return dock;
		}).collect(Collectors.toList());
	}

	/** What can't be bought that the player doesn't have yet, such as "Heart of Ithell", or null if there's nothing in the way. */
	String getBlocker(Refit refit)
	{
		boolean ironman = client.getVarbitValue(VarbitID.IRONMAN) != 0;
		return missing(refit.getMaterials(), stock.total()).stream().filter(s -> ironman || !isSold(s)).map(Supply::getName).findFirst().orElse(null);
	}

	private boolean isSold(Supply item)
	{
		return item.getItemId() != ItemID.COINS && itemManager.getItemComposition(item.getItemId()).isTradeable();
	}

	private static List<Supply> missing(List<Supply> needs, Map<Integer, Integer> owned)
	{
		return needs.stream().filter(s -> owned.getOrDefault(s.getItemId(), 0) < s.getQuantity()).collect(Collectors.toList());
	}

	/** Whether it has been built or hired since. */
	boolean isDone(String errand)
	{
		SailingView view = guide.getView();
		return (view.refit == null || !errand.equals(view.refit.getName())) && (view.crew == null || !errand.equals(view.crew.getName()));
	}

	/** Whether what it's made of is gone since. What's on a boat can only be seen from on board, and that may be a while. */
	boolean isBuilt(String errand)
	{
		SailingView view = guide.getView();
		boolean built = !building.isEmpty() && building.equals(errand) && view.refit != null && errand.equals(view.refit.getName())
			&& !missing(view.refit.getMaterials(), guide.getCarried()).isEmpty();
		building = built ? "" : building;
		return built;
	}

	private List<Stop> refit(SailingView view, WorldPoint here)
	{
		Refit refit = view.refit;
		if (view.planless)
		{
			return plans(Plans.of(refit.getFound()), refit.getPlans(), here);
		}
		Boat boat = refit.isBoat() ? null : view.boat;
		Dock at = boat == null || guide.isOn(boat) ? null : boat.getDock();
		List<Stop> gather = gather(refit.getMaterials(), at, here, "what you need for your " + refit.getName().toLowerCase(Locale.ENGLISH));
		if (gather != null)
		{
			return getBlocker(refit) == null ? gather : null;
		}
		if (at != null && at.hasShipwright())
		{
			return List.of(shipwright(refit, boat, at));
		}
		if (at != null && (guide.isAboard() || guide.isLoaded() || boat.getRecoveryCost() > Boat.WORTH_PAYING))
		{
			Stop board = new Stop("Your " + boat.getKind() + ", " + at.getName(), List.of("There's no shipwright here. Board it and sail it to one."), at.getX(), at.getY(), -1);
			board.dock = at;
			board.boarding = true;
			return List.of(board);
		}
		if (boat != null && !guide.isOn(boat))
		{
			List<Stop> coins = guide.coins(boat.getRecoveryCost(), boat.getRecoveryCost() * 2);
			return coins != null ? coins : guide.docks().stream().filter(Dock::hasShipwright).map(d -> guide.recovery(boat, d)).collect(Collectors.toList());
		}
		return guide.docks().stream().filter(Dock::hasShipwright).map(d -> shipwright(refit, boat, d)).collect(Collectors.toList());
	}

	/** Shipwrights only work on a boat that's at their own dock. */
	private Stop shipwright(Refit refit, Boat boat, Dock dock)
	{
		List<String> todo = new ArrayList<>(List.of(refit.isBoat() ? "Buy a " + refit.getName().toLowerCase(Locale.ENGLISH) + "."
			: "Pick Customise-boat" + (boat == null ? "." : " and then your " + boat.getKind() + ".") + " At the Shipyard you build it: " + refit.getName() + "."));
		if (guide.getView().construction < refit.getConstruction())
		{
			todo.add("Bring some extra coins. You pay a fee, because your Construction level is too low to do it yourself.");
		}
		Stop stop = new Stop("Shipwright, " + dock.getName(), todo, dock.getX(), dock.getY(), -1);
		stop.shipwright = true;
		stop.action = refit.isBoat() ? "Buy-boat" : "Customise-boat";
		stop.dock = dock;
		stop.boat = boat;
		return stop;
	}

	/** What to do inside the Shipyard, where nothing else can be reached. @param errand what the player is there for, or nothing */
	Stop yard(String errand, WorldPoint here)
	{
		use = null;
		shopping = List.of();
		SailingView view = guide.getView();
		Refit refit = view == null || view.refit == null || !errand.equals(view.refit.getName()) ? null : view.refit;
		Map<Integer, Integer> bag = guide.getCarried();
		boolean ready = refit != null && missing(refit.getMaterials(), bag).isEmpty();
		if (refit == null || refit.isBoat() || !ready)
		{
			return inside(ObjectID.SAILING_SHIPYARD_PORTAL_EXIT, "Leave through the portal", refit == null ? "You're done here." : "You don't have everything for your " + refit.getName().toLowerCase(Locale.ENGLISH) + " yet.", here);
		}
		if (refit.isOnBoard())
		{
			return inside(ObjectID.SAILING_SHIPYARD_SCHEMATICS, "Click the boat schematics", "Pick: " + refit.getName() + ".", here);
		}
		if (HAMMERS.stream().noneMatch(bag::containsKey))
		{
			return inside(HAMMER_CRATE, "Take a hammer", "You need it to build your " + refit.getName().toLowerCase(Locale.ENGLISH) + ". It's free.", here);
		}
		if (SAWS.stream().noneMatch(bag::containsKey))
		{
			return inside(SAW_CRATE, "Take a saw", "You need it to build your " + refit.getName().toLowerCase(Locale.ENGLISH) + ". It's free.", here);
		}
		building = errand;
		return inside(ObjectID.SAILING_GANGPLANK_SHIPYARD, "Board your boat", "Click a free spot on deck and build: " + refit.getName() + ". If you have an older one, click that.", here);
	}

	private Stop inside(int id, String title, String todo, WorldPoint here)
	{
		TileObject object = Scenery.findAny(client, here, IN_YARD, id);
		WorldPoint spot = object == null ? here : object.getWorldLocation();
		return new Stop(title, List.of(todo), spot.getX(), spot.getY(), id);
	}

	/** To the Exchange for what the player doesn't have and to the bank for the rest, or null once they're carrying all of it. @param to the dock they're going to with it, or null */
	private List<Stop> gather(List<Supply> needs, Dock to, WorldPoint here, String what)
	{
		List<Supply> buy = missing(needs, stock.total());
		List<Supply> fetch = missing(needs, guide.getCarried());
		Supply ride = to == null || fetch.isEmpty() ? null : guide.ride(to, here, !buy.isEmpty() && client.getVarbitValue(VarbitID.IRONMAN) == 0);
		if (ride != null)
		{
			fetch.add(ride);
			buy.addAll(missing(List.of(ride), stock.total()));
		}
		if (!buy.isEmpty())
		{
			Map<Integer, Integer> owned = stock.total();
			shopping = buy;
			Slot exchange = Banks.EXCHANGE;
			Stop stop = new Stop("Grand Exchange", List.of("Buy " + buy.stream().map(s -> Format.number(s.getQuantity() - owned.getOrDefault(s.getItemId(), 0)) + " " + s.getName())
				.collect(Collectors.joining(", ")) + ".", "Type the start of a name and only what you need comes up."), exchange.getX(), exchange.getY(), -1);
			stop.exchange = true;
			return List.of(stop);
		}
		boolean noted = fetch.stream().anyMatch(s -> guide.getNotes().getOrDefault(s.getItemId(), 0) > 0);
		return fetch.isEmpty() ? null : guide.fetch(fetch, (noted ? "Put your notes in the bank first. Then take" : "Take") + " out " + what + ".");
	}

	private List<Stop> plans(Plans plans, String island, WorldPoint here)
	{
		Map<Integer, Integer> bag = stock.total(NaspSailingPlugin.BAG);
		Supply paper = new Supply(plans.getItem(), "plans", 1);
		Supply key = new Supply(plans.getKey(), "small key", 1);
		if (bag.containsKey(paper.getItemId()))
		{
			use = paper;
			return List.of(new Stop("You have the plans", List.of("Read them, and you'll know how to build it."), here.getX(), here.getY(), -1));
		}
		Map<Integer, Integer> bank = stock.total(NaspSailingPlugin.BANK);
		for (Supply item : List.of(paper, key))
		{
			if (bank.containsKey(item.getItemId()) && !bag.containsKey(item.getItemId()) && !guide.isAboard())
			{
				return guide.fetch(List.of(item), "Take out the " + item.getName() + ".");
			}
		}
		if (bag.containsKey(key.getItemId()) || client.getVarbitValue(plans.getOpened()) != 0)
		{
			return List.of(land(new Stop("Plans on " + island, List.of("Open the lockbox with your small key."), plans.getBoxX(), plans.getBoxY(), plans.getBox()), here));
		}
		List<Stop> spade = guide.isAboard() && !bag.containsKey(SPADE.getItemId()) ? List.of(new Stop("Bank", List.of(), 0, 0, -1)) : gather(List.of(SPADE), null, here, "your spade");
		if (spade != null)
		{
			return spade;
		}
		use = here.distanceTo2D(new WorldPoint(plans.getDigX(), plans.getDigY(), 0)) <= AT_DIG ? SPADE : null;
		return List.of(land(new Stop("Key on " + plans.getIsland(), List.of("Dig up the key to the plans with your spade: " + plans.getSpot() + ".", "The arrow points at about the right tile."),
			plans.getDigX(), plans.getDigY(), -1), here));
	}

	/** Something on an island: by boat to its dock, and on foot from there. */
	private static Stop land(Stop stop, WorldPoint here)
	{
		stop.dock = Dock.closest(stop.x, Chart.surface(stop.y), -1, Experience.MAX_REAL_LEVEL);
		stop.sail = SailingGuide.landHere(here) != stop.dock.getLand();
		return stop;
	}

	private static Stop crew(Crewmate mate)
	{
		Stop stop = new Stop("Hire " + mate.getName(), List.of("Talk to " + mate.getName() + " at " + mate.getPlace() + ". It's free."), mate.getX(), mate.getY(), -1);
		stop.person = mate.getName();
		return stop;
	}
}
