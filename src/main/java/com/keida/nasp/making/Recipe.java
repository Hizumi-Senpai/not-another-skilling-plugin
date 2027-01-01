package com.keida.nasp.making;

import com.keida.nasp.core.Lines;
import com.keida.nasp.core.Supply;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.api.Quest;
import net.runelite.api.gameval.ItemID;

/** One thing to make: what goes in, what comes out, and how fast that goes. */
public final class Recipe
{
	private static final List<Recipe> ALL = Lines.of("recipes.txt").stream().map(l -> new Recipe(l.split(" ", 9))).collect(Collectors.toList());

	private static final Set<Integer> EARNED = Set.of(ItemID.GAUNTLETS_OF_GOLDSMITHING, ItemID.ICE_GLOVES, ItemID.MYTHICAL_CAPE);

	private final Craft craft;
	private final int level;
	private final double xp;
	private final int perHour;
	private final int load;
	private final int made;
	private final List<Supply> inputs;
	private final List<Supply> tools;
	private final String name;
	private final Craft.Place place;
	/** For furniture: the room it goes in, and the objects that are the space for it and the thing itself. */
	private final String room;
	private final Set<Integer> spots;
	/** Other things that can be there already, and have to go first. */
	private final Set<Integer> others;
	private final boolean contract;

	private Recipe(String[] parts)
	{
		craft = Craft.valueOf(parts[0]);
		level = Integer.parseInt(parts[1]);
		xp = Double.parseDouble(parts[2]);
		perHour = Integer.parseInt(parts[3]);
		load = Integer.parseInt(parts[4]);
		made = Integer.parseInt(parts[5]);
		inputs = supplies(parts[6]);
		tools = supplies(parts[7]);
		String[] where = parts[8].split("@");
		name = where[0];
		String[] furniture = where.length == 1 ? new String[0] : where[1].split(":");
		room = furniture.length < 2 ? null : furniture[0];
		String[] objects = furniture.length < 2 ? new String[0] : furniture[1].split(";");
		spots = objects.length < 1 ? Set.of() : ids(objects[0]);
		others = objects.length < 2 ? Set.of() : ids(objects[1]);
		contract = where.length > 1 && where[1].equals("contract");
		place = where.length == 1 || room != null ? craft.getPlace() : contract || where[1].equals("bank") ? null : where[1].equals("guild") ? Craft.SERVANTS_GUILD : Craft.BLAST_FURNACE;
	}

	private static Set<Integer> ids(String text)
	{
		return Arrays.stream(text.split(",")).map(Integer::parseInt).collect(Collectors.toSet());
	}

	/** Something for the player's house, to build once. @param where the name, room and spots, as in the file */
	static Recipe forHouse(int level, int icon, String materials, boolean sawn, String where)
	{
		return new Recipe(new String[]{"CONSTRUCTION", Integer.toString(level), "0", "1", "1", Integer.toString(icon), materials, sawn ? "8794:1:Saw,2347:1:Hammer" : "-", where});
	}

	/** Hiring someone for the player's house, as the next thing to do. */
	public static Recipe hire(String name, int level, int pay)
	{
		return forHouse(level, ItemID.POH_BED_1, ItemID.COINS + ":" + pay + ":Coins", false, name + "@guild");
	}

	public boolean isHiring()
	{
		return place == Craft.SERVANTS_GUILD;
	}

	/** Whether this is paying for a teleport in the nexus, which needs no building. */
	public boolean isTeleport()
	{
		return isForHouse() && name.endsWith(" teleport");
	}

	/** Whether this is for Mahogany Homes, and not in the player's own house. The better ones come first in the list. */
	public boolean isContract()
	{
		return contract;
	}

	/** Whether this is to keep, and not to train on. */
	public boolean isForHouse()
	{
		return xp == 0;
	}

	/** Reads "960:2:Plank,1539:4:Steel_nails", or "-" for nothing. */
	static List<Supply> supplies(String text)
	{
		List<Supply> supplies = new ArrayList<>();
		for (String part : text.equals("-") ? new String[0] : text.split(","))
		{
			String[] fields = part.split(":");
			supplies.add(new Supply(Integer.parseInt(fields[0]), fields[2].replace('_', ' '), Integer.parseInt(fields[1])));
		}
		return supplies;
	}

	public static List<Recipe> of(Craft craft)
	{
		return ALL.stream().filter(r -> r.craft == craft).collect(Collectors.toList());
	}

	/** Everything to keep count of. */
	public static Set<Integer> items()
	{
		return Stream.concat(Stream.of(ItemID.GAUNTLETS_OF_COOKING, ItemID.EYEGLO_CRYSTAL_SAW), ALL.stream().flatMap(r -> Stream.concat(Stream.of(r.made), Stream.of(r.inputs, r.tools).flatMap(Collection::stream).map(Supply::getItemId)))).collect(Collectors.toSet());
	}

	public Craft getCraft()
	{
		return craft;
	}

	public int getLevel()
	{
		return level;
	}

	public double getXp()
	{
		return xp;
	}

	public String getName()
	{
		return name;
	}

	public int getMade()
	{
		return made;
	}

	public Craft.Place getPlace()
	{
		return place;
	}

	public String getRoom()
	{
		return room;
	}

	public Set<Integer> getSpots()
	{
		return spots;
	}

	public Set<Integer> getOthers()
	{
		return others;
	}

	public List<Supply> getInputs()
	{
		return inputs;
	}

	public List<Supply> getTools()
	{
		return tools;
	}

	/** The quest it takes, or null. Starting it is enough for the Blast Furnace. */
	public Quest getQuest()
	{
		return craft == Craft.HERBLORE ? Quest.DRUIDIC_RITUAL : place == Craft.BLAST_FURNACE ? Quest.THE_GIANT_DWARF : made == ItemID.TBWT_COOKED_KARAMBWAN ? Quest.TAI_BWO_WANNAI_TRIO
			: made == ItemID.MYTHICAL_CAPE ? Quest.DRAGON_SLAYER_II : null;
	}

	/** Something it takes that can't be bought and that the player doesn't have, or null. */
	public Supply getMissing(Map<Integer, Integer> owned)
	{
		return tools.stream().filter(t -> EARNED.contains(t.getItemId()) && !owned.containsKey(t.getItemId())).findFirst().orElse(null);
	}

	/** How many fit in one inventory. */
	public int getLoad()
	{
		return load;
	}

	/** Whether everything for it stacks, so there's no going back and forth. */
	public boolean isStacking()
	{
		return load > 28;
	}

	public double getRate()
	{
		return xp * perHour;
	}

	public double hoursFor(long count)
	{
		return (double) count / perHour;
	}

	/** What one costs, less what it sells for unless the player keeps it. */
	public double cost(Map<Integer, Long> prices)
	{
		double in = inputs.stream().mapToDouble(i -> i.getQuantity() * (double) prices.getOrDefault(i.getItemId(), 0L)).sum();
		return in - (isUsedUp() ? 0 : prices.getOrDefault(made, 0L));
	}

	/** Bones, logs and furniture are gone afterwards. */
	private boolean isUsedUp()
	{
		return craft == Craft.PRAYER || craft == Craft.FIREMAKING || craft == Craft.CONSTRUCTION;
	}

	/** How many the player has the things for. */
	public long countFrom(Map<Integer, Integer> owned)
	{
		return inputs.stream().mapToLong(i -> owned.getOrDefault(i.getItemId(), 0) / i.getQuantity()).min().orElse(0);
	}
}
