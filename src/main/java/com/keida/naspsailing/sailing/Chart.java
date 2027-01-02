package com.keida.naspsailing.sailing;

import com.keida.naspsailing.core.Lines;
import com.keida.naspsailing.core.Supply;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.api.Quest;
import net.runelite.api.gameval.ItemID;

/** One thing to put on the sea chart. */
public final class Chart
{
	/** Finishing off a whole sea is where much of the XP is, so it's worth this many spots. */
	private static final int FINISH_BONUS = 6;

	/** Spots that count, but not towards finishing any one sea. */
	private static final String OPEN_SEA = "Open sea";

	/** Where a weather station has to be used, and where a released duck stops. Both are part of charting another spot. */
	private static final String READING = "READING";
	private static final String DUCK = "DUCK";
	public static final Supply DUCK_TOOL = new Supply(ItemID.SAILING_CHARTING_CURRENT_DUCK, "current duck", 1);
	public static final Supply EMPTY_STATION = new Supply(ItemID.SAILING_CHARTING_WEATHER_STATION_EMPTY, "weather station", 1);
	/** What the weather station turns into once it has a reading. */
	public static final Supply FULL_STATION = new Supply(ItemID.SAILING_CHARTING_WEATHER_STATION_FULL, "weather station", 1);
	/** Does the same as the diving gear. */
	public static final Supply MEDALLION = new Supply(ItemID.MEDALLION_OF_THE_DEEP, "medallion of the deep", 1);
	private static final Map<String, List<Supply>> TOOLS = Map.of(
		"SPYGLASS", List.of(new Supply(ItemID.SAILING_CHARTING_SPYGLASS, "spyglass", 1)),
		"CRATE", List.of(new Supply(ItemID.SAILING_CHARTING_CROWBAR, "crowbar", 1)),
		"CURRENT", List.of(DUCK_TOOL),
		READING, List.of(EMPTY_STATION),
		"DIVING", List.of(new Supply(ItemID.HUNDRED_PIRATE_DIVING_HELMET, "fishbowl helmet", 1), new Supply(ItemID.HUNDRED_PIRATE_DIVING_BACKPACK, "diving apparatus", 1)));
	private static final int UNDERGROUND = 6400;
	private static final List<Chart> ALL = read();

	private final String sea;
	private final String kind;
	private final int level;
	private final int x;
	private final int y;
	/** Where to stop for it, since many are on a rock or a wreck. */
	private final int stopX;
	private final int stopY;
	private final int varbit;
	/** Whether it's out of reach whatever the level, as in water that takes special boat parts. */
	private final boolean special;
	/** The special water it's in, and the biggest kind of boat that fits there. */
	private final char water;
	private final int size;
	/** What's in the crate here, or null if this isn't one. Drinking it is what counts. */
	private final Supply bottle;
	/** Where a duck stops or a weather station has to be used, or null for any other kind. */
	private final int[] lead;
	/** Whether it can be reached without a boat from the mainland. */
	private final boolean ashore;
	/** Which stretch of land it's on, as docks are numbered, or -1 out at sea. */
	private final int land;
	private final String todo;

	Chart(String sea, String kind, Supply bottle, int[] lead, int level, int x, int y, int stopX, int stopY, int varbit, boolean special, char water, int size, boolean ashore, int land, String todo)
	{
		this.sea = sea;
		this.kind = kind;
		this.bottle = bottle;
		this.lead = lead;
		this.level = level;
		this.x = x;
		this.y = y;
		this.varbit = varbit;
		this.stopX = stopX;
		this.stopY = stopY;
		this.special = special;
		this.water = water;
		this.size = size;
		this.ashore = ashore;
		this.land = land;
		this.todo = todo;
	}

	private static List<Chart> read()
	{
		List<Chart> charts = new ArrayList<>();
		Set<Integer> seen = new HashSet<>();
		String sea = "";
		for (String line : Lines.of("charts.txt"))
		{
			if (line.startsWith("= "))
			{
				sea = line.substring(2);
			}
			else
			{
				String[] parts = line.split(" ", 9);
				int varbit = Integer.parseInt(parts[6]);
				if (seen.add(varbit))
				{
					int land = parts[7].length() > 2 ? Integer.parseInt(parts[7].substring(2)) : -1;
					boolean ashore = parts[7].charAt(1) == 'W';
					// On an island, docking takes a level of its own.
					int level = Math.max(Integer.parseInt(parts[1]), land < 0 || ashore ? 1 : Dock.levelFor(land));
					String[] kind = parts[0].split(":");
					int[] extra = kind.length > 1 ? Arrays.stream(kind[1].split(",")).mapToInt(Integer::parseInt).toArray() : new int[0];
					Supply bottle = extra.length == 1 ? new Supply(extra[0], "bottle", 1) : null;
					charts.add(new Chart(sea, kind[0], bottle, extra.length == 2 ? extra : null, level, Integer.parseInt(parts[2]), Integer.parseInt(parts[3]),
						Integer.parseInt(parts[4]), Integer.parseInt(parts[5]), varbit, parts[7].charAt(0) != '-', parts[7].charAt(0), parts[7].charAt(1) == 'R' ? Boat.RAFT : parts[7].charAt(1) == 'S' ? Boat.SKIFF : Boat.SLOOP, ashore, land, parts[8]));
				}
			}
		}
		return Collections.unmodifiableList(charts);
	}

	public static List<Chart> all()
	{
		return ALL;
	}

	/**
	 * The sea to work on: the one with the most to chart for the sailing it takes, with a bonus for one that can be finished.
	 *
	 * @param left everything not charted yet, including what's still out of reach
	 * @param x and y where the player is
	 * @return what can be charted there now, or nothing if there's nothing left at this level
	 */
	public static List<Chart> bestSea(Collection<Chart> left, int level, int x, int y)
	{
		Map<String, List<Chart>> seas = left.stream().collect(Collectors.groupingBy(Chart::getSea, HashMap::new, Collectors.toList()));
		List<Chart> best = List.of();
		double bestCost = Double.MAX_VALUE;
		for (List<Chart> sea : seas.values())
		{
			List<Chart> open = sea.stream().filter(c -> c.isOpen(level)).collect(Collectors.toList());
			if (open.isEmpty())
			{
				continue;
			}
			double cost = tour(open, x, y) / (open.size() + (open.size() == sea.size() && !open.get(0).sea.equals(OPEN_SEA) ? FINISH_BONUS : 0));
			if (cost < bestCost)
			{
				best = open;
				bestCost = cost;
			}
		}
		return best;
	}

	/** Tiles to visit them all, always going to the closest one next. */
	private static double tour(List<Chart> charts, int x, int y)
	{
		List<Chart> left = new ArrayList<>(charts);
		double tiles = 0;
		while (!left.isEmpty())
		{
			Chart closest = null;
			double distance = Double.MAX_VALUE;
			for (Chart chart : left)
			{
				double d = Math.hypot(chart.x - x, chart.surfaceY() - y);
				if (d < distance)
				{
					closest = chart;
					distance = d;
				}
			}
			tiles += distance;
			x = closest.x;
			y = closest.surfaceY();
			left.remove(closest);
		}
		return tiles;
	}

	/** Caves are drawn 6400 tiles north of what's above them. */
	private int surfaceY()
	{
		return surface(y);
	}

	/** What's above a tile that may be in a cave. */
	public static int surface(int y)
	{
		return y > UNDERGROUND ? y - UNDERGROUND : y;
	}

	public boolean isOpen(int sailing)
	{
		return level <= sailing && !special;
	}

	/** The same spot, for someone who can get there, or who hasn't done the quest it takes. */
	public Chart open(boolean open)
	{
		return open != special ? this : new Chart(sea, kind, bottle, lead, level, x, y, stopX, stopY, varbit, !open, water, size, ashore, land, todo);
	}

	/** Whether a boat can get there. @param boat what it has, in the order of {@link Refit.Part}, or null for no boat at all */
	public boolean isFor(int[] boat)
	{
		return Waters.isSafe(water, boat) && (boat == null || boat[0] <= size);
	}

	/** What comes after letting go of a duck or being given a weather station: a spot of its own that charts this one. */
	public Chart next()
	{
		return isDuck() ? at(DUCK, "Your duck stops here. You can sail straight here and wait for it.")
			: at(READING, "Take a reading with your weather station here, where there's no wind.");
	}

	private Chart at(String kind, String todo)
	{
		return new Chart(sea, kind, null, null, level, lead[0], lead[1], lead[0], lead[1], varbit, special, water, size, false, -1, todo);
	}

	/** Whether it's done by letting go of a duck. */
	public boolean isDuck()
	{
		return kind.equals("CURRENT");
	}

	/** Whether it starts and ends with the weather troll. */
	public boolean isWeather()
	{
		return kind.equals("WEATHER");
	}

	/** Whether this is where the weather station is used. */
	public boolean isReading()
	{
		return kind.equals(READING);
	}

	/** Whether what to click here is alive, and not part of the scenery. */
	public boolean isAlive()
	{
		return isDive() || isWeather() || kind.equals(DUCK);
	}

	/** What to click once it's close enough, if that isn't a tool. */
	public String getClick()
	{
		return isDive() ? "Close enough! Talk to the mermaid" : isWeather() ? "Close enough! Talk to the weather troll"
			: kind.equals(DUCK) ? "Click your duck once it stops" : "Close enough! Click it to chart";
	}

	/** The quest that teaches how to chart this kind of spot, or null. */
	public Quest getQuest()
	{
		return kind.equals("CRATE") ? Quest.PRYING_TIMES : isDuck() ? Quest.CURRENT_AFFAIRS : isDive() ? Quest.RECIPE_FOR_DISASTER__PIRATE_PETE : null;
	}

	/** Whether it can be done in passing with crates aboard: out at sea, and over in a click. Some of the bottles move whoever drinks them, and that can cost a cargo. */
	public boolean isQuick()
	{
		return land < 0 && (kind.equals("GENERIC") || kind.equals("SPYGLASS"));
	}

	/** Whether it's done under water, with the gear worn. */
	public boolean isDive()
	{
		return kind.equals("DIVING");
	}

	/** Whether it's done by using the tool from the inventory, right on top of the spot, and not by clicking the spot. */
	public boolean isUsingTool()
	{
		return kind.equals("SPYGLASS") || isDuck() || isReading();
	}

	public Supply getBottle()
	{
		return bottle;
	}

	/** What to have for it. The cargo hold gives out new ones if they're lost. */
	public List<Supply> getTools()
	{
		return TOOLS.getOrDefault(kind, List.of());
	}

	public static Set<Integer> toolItems()
	{
		return Stream.of(TOOLS.values().stream().flatMap(List::stream), Stream.of(MEDALLION, FULL_STATION), ALL.stream().map(Chart::getBottle).filter(b -> b != null))
			.flatMap(s -> s).map(Supply::getItemId).collect(Collectors.toSet());
	}

	public String getSea()
	{
		return sea;
	}

	/** What kind of spot it is, in a word or two. */
	public String getKind()
	{
		switch (kind)
		{
			case "SPYGLASS":
				return "Spyglass";
			case "CRATE":
				return "Sealed crate";
			case "CURRENT":
			case DUCK:
				return "Current duck";
			case "DIVING":
				return "Mermaid guide";
			case "WEATHER":
				return "Weather troll";
			case READING:
				return "Weather reading";
			default:
				return "Look around";
		}
	}

	public int getLevel()
	{
		return level;
	}

	public int getX()
	{
		return x;
	}

	public int getY()
	{
		return y;
	}

	public int getStopX()
	{
		return stopX;
	}

	public int getStopY()
	{
		return stopY;
	}

	/** Which stretch of land it's on, or -1 if it's done from the boat. */
	public int getLand()
	{
		return land;
	}

	/** What kind of spot it is as saved in the data, such as GENERIC or SPYGLASS. */
	public String getType()
	{
		return kind;
	}

	public boolean isAshore()
	{
		return ashore;
	}

	public int getVarbit()
	{
		return varbit;
	}

	public String getTodo()
	{
		return todo;
	}
}
