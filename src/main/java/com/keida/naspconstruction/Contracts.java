package com.keida.naspconstruction;

import com.keida.naspconstruction.core.Lines;
import com.keida.naspconstruction.core.Slot;
import com.keida.naspconstruction.making.Recipe;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.TileObject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.util.Text;

/** Mahogany Homes: whose house to go to, what to fix there and what that takes. */
final class Contracts
{
	/** Where the next one comes from. Amy is who to see for the very first. */
	private static final List<Slot> CONTRACTORS = List.of(contractor("Amy", 2990, 3365), contractor("Marlo", 3241, 3471), contractor("Ellie", 2635, 3294), contractor("Angelo", 1782, 3624));
	private static final Pattern ASSIGNED = Pattern.compile("[Gg]o see (\\w+)\\b");
	private static final Pattern FINISHED = Pattern.compile("You have completed [\\d,]+ contracts? with a total of .*");
	private static final String SAVED = "contract";
	/** What the game says about each thing in the house: these three need work. */
	private static final Map<Integer, String> WORK = Map.of(1, "Repair", 3, "Remove", 4, "Build");
	private static final int CLOSE = 8;

	/** One of the houses. */
	private static final class Home
	{
		private static final List<Home> ALL = Lines.of("homes.txt").stream().map(l -> new Home(l.split(" "))).collect(Collectors.toList());

		private final String owner;
		private final boolean upstairs;
		private final int[] area;
		private final WorldPoint spot;
		private final Set<Integer> stairs;
		private final List<Integer> objects;
		private final List<String> work;

		private Home(String[] parts)
		{
			owner = parts[0];
			upstairs = parts[1].equals("up");
			area = IntStream.rangeClosed(2, 5).map(i -> Integer.parseInt(parts[i])).toArray();
			spot = new WorldPoint(Integer.parseInt(parts[6]), Integer.parseInt(parts[7]), 0);
			stairs = parts[8].equals("-") ? Set.of() : Arrays.stream(parts[8].split(",")).map(Integer::parseInt).collect(Collectors.toSet());
			String[] things = parts[9].split(",");
			objects = Arrays.stream(things).map(t -> Integer.parseInt(t.split(":")[0])).collect(Collectors.toList());
			work = Arrays.stream(things).map(t -> t.split(":")[1]).collect(Collectors.toList());
		}

		private boolean isAround(WorldPoint at)
		{
			return at != null && at.getX() >= area[0] && at.getX() < area[0] + area[2] && at.getY() >= area[1] && at.getY() < area[1] + area[3];
		}
	}

	private final Client client;
	private final ConfigManager configManager;
	private TileObject thing;
	private NPC person;
	private String sign;

	Contracts(Client client, ConfigManager configManager)
	{
		this.client = client;
		this.configManager = configManager;
	}

	private static Slot contractor(String name, int x, int y)
	{
		return new Slot("contract." + name, name, "MAKE", 1, x, y);
	}

	/** Reads who to go to from what the contractor says, and notices when it's done. */
	void onChat(String message)
	{
		String text = Text.removeTags(message.replace("<br>", " "));
		Matcher assigned = ASSIGNED.matcher(text);
		if (FINISHED.matcher(text).matches())
		{
			configManager.unsetRSProfileConfiguration(ConstructionConfig.GROUP, SAVED);
		}
		else if (assigned.find() && Home.ALL.stream().anyMatch(h -> h.owner.equals(assigned.group(1))) && !assigned.group(1).equals(configManager.getRSProfileConfiguration(ConstructionConfig.GROUP, SAVED)))
		{
			configManager.setRSProfileConfiguration(ConstructionConfig.GROUP, SAVED, assigned.group(1));
		}
	}

	/** Looks for what to click now. */
	void onTick()
	{
		Widget said = client.getWidget(InterfaceID.ChatLeft.TEXT);
		if (said != null && said.getText() != null)
		{
			onChat(said.getText());
		}
		thing = null;
		person = null;
		sign = null;
		WorldPoint at = at();
		Home home = home();
		if (at == null)
		{
			return;
		}
		if (home == null)
		{
			person = Scenery.findNamed(client, at, n -> stops().stream().anyMatch(s -> s.getPlace().equals(n)));
			sign = "Ask for a contract";
			return;
		}
		if (!home.isAround(at))
		{
			return;
		}
		List<Integer> left = left(home);
		thing = Scenery.findAny(client, at, home.area[2] + home.area[3], left.stream().map(home.objects::get).collect(Collectors.toSet()));
		if (thing != null)
		{
			sign = WORK.get(state(home.objects.indexOf(thing.getId())));
			return;
		}
		person = left.isEmpty() ? Scenery.findNamed(client, at, home.owner::equals) : null;
		if (person == null || home.upstairs != at.getPlane() > 0)
		{
			person = null;
			thing = Scenery.findAny(client, at, home.area[2] + home.area[3], home.stairs);
		}
		sign = person != null ? "Talk to " + home.owner : at.getPlane() > 0 ? "Go down" : "Go up";
	}

	/** What to do now. @param recipe the kind of contract */
	String getTodo(Recipe recipe)
	{
		Home home = home();
		int left = home == null ? 0 : left(home).size();
		return home == null ? client.getVarbitValue(VarbitID.CON_CONTRACT_DISCUSSED) == 0 ? "Talk to Amy in Falador to join Mahogany Homes." : "Ask for " + getTier(recipe).toLowerCase(Locale.ENGLISH) + " contract."
			: !home.isAround(at()) ? "Go to " + home.owner + "'s house." : left > 0 ? "Fix up " + home.owner + "'s house: " + left + " to go." : "Talk to " + home.owner + " to finish.";
	}

	/** "A novice", and so on. */
	static String getTier(Recipe recipe)
	{
		int level = recipe.getLevel();
		return level >= 70 ? "An expert" : level >= 50 ? "An adept" : level >= 20 ? "A novice" : "A beginner";
	}

	/** Where to go: the house, or else anyone who hands out contracts. */
	List<Slot> getStops()
	{
		Home home = home();
		return home == null ? stops() : List.of(new Slot("contract.home", home.owner + "'s house", "MAKE", 1, home.spot.getX(), home.spot.getY()));
	}

	boolean isThere()
	{
		Home home = home();
		WorldPoint at = at();
		return home != null ? home.isAround(at) : at != null && stops().stream().anyMatch(s -> WayFinder.tile(s).distanceTo2D(at) <= CLOSE);
	}

	/** Whether what the player has on them is enough to finish, or to start one. */
	boolean isStocked(Recipe recipe, Map<Integer, Integer> bag)
	{
		Home home = home();
		// Until the player is there, it could be any of it.
		List<String> work = home == null ? List.of() : home.isAround(at()) ? left(home).stream().map(home.work::get).collect(Collectors.toList()) : home.work;
		int bars = home == null ? 1 : Collections.frequency(work, "S");
		int planks = home == null ? recipe.getInputs().get(0).getQuantity() : work.stream().mapToInt(w -> w.equals("S") ? 0 : w.equals("R") ? 1 : w.charAt(1) - '0').sum();
		return bag.getOrDefault(recipe.getInputs().get(0).getItemId(), 0) >= planks && bag.getOrDefault(ItemID.STEEL_BAR, 0) >= bars;
	}

	/** Changes whenever there's something else to do. */
	int getProgress()
	{
		Home home = home();
		return home == null ? client.getVarbitValue(VarbitID.CON_CONTRACT_DISCUSSED) : home.owner.hashCode() * 2 + left(home).size() * 64 + (home.isAround(at()) ? 1 : 0);
	}

	TileObject getThing()
	{
		return thing;
	}

	NPC getPerson()
	{
		return person;
	}

	String getSign()
	{
		return sign;
	}

	private List<Slot> stops()
	{
		return client.getVarbitValue(VarbitID.CON_CONTRACT_DISCUSSED) == 0 ? CONTRACTORS.subList(0, 1) : CONTRACTORS;
	}

	private Home home()
	{
		String owner = configManager.getRSProfileConfiguration(ConstructionConfig.GROUP, SAVED);
		return Home.ALL.stream().filter(h -> h.owner.equals(owner)).findFirst().orElse(null);
	}

	private WorldPoint at()
	{
		return client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldLocation();
	}

	/** What still needs work, by its place in the list. */
	private List<Integer> left(Home home)
	{
		return IntStream.range(0, home.objects.size()).filter(i -> WORK.containsKey(state(i))).boxed().collect(Collectors.toList());
	}

	private int state(int thing)
	{
		return client.getVarbitValue(VarbitID.CON_CONTRACT_HOTSPOT_1_DISPLAY + thing);
	}
}
