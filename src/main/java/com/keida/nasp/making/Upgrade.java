package com.keida.nasp.making;

import com.keida.nasp.core.Lines;
import com.keida.nasp.core.Supply;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Something in the player's house that gets them around or restores them, such as a pool. */
public final class Upgrade
{
	/** What each room costs in coins, and the level it takes. */
	private static final Map<String, Integer> ROOMS = Map.of("garden", 75_000, "nexus", 200_000, "gallery", 200_000, "hall", 25_000);
	private static final Map<String, Integer> ROOM_LEVELS = Map.of("garden", 65, "nexus", 72, "gallery", 80, "hall", 35);
	private static final List<Upgrade> ALL = Lines.of("house.txt").stream().map(l -> new Upgrade(l.split(" ", 8))).collect(Collectors.toList());

	/** What it's part of. Every pool is built on top of the one before it. */
	private final String part;
	private final int level;
	private final int early;
	private final String room;
	private final int icon;
	private final List<String> looks;
	private final List<Supply> materials;
	private final String name;
	/** What else it takes, or nothing. */
	private final String also;

	private Upgrade(String[] parts)
	{
		part = parts[0];
		level = Integer.parseInt(parts[1]);
		early = Integer.parseInt(parts[2]);
		room = parts[3];
		icon = Integer.parseInt(parts[4]);
		looks = Arrays.asList(parts[5].replace('_', ' ').split("/"));
		materials = Recipe.supplies(parts[6]);
		String[] words = parts[7].split("@");
		name = words[0];
		also = words.length == 1 ? "" : words[1];
	}

	/** The parts, in order, such as "POOL". */
	public static List<String> parts()
	{
		return ALL.stream().map(u -> u.part).distinct().collect(Collectors.toList());
	}

	/** What's left to build of a part, lowest first. @param built the names of what's there */
	public static List<Upgrade> left(String part, Collection<String> built)
	{
		List<Upgrade> steps = ALL.stream().filter(u -> u.part.equals(part)).collect(Collectors.toList());
		int done = 0;
		for (int i = 0; i < steps.size(); i++)
		{
			done = built.contains(steps.get(i).name) ? i + 1 : done;
		}
		return steps.subList(done, steps.size());
	}

	/** The best there is of a part. */
	public static Upgrade best(String part)
	{
		return ALL.stream().filter(u -> u.part.equals(part)).reduce((a, b) -> b).orElseThrow();
	}

	/** The names of what's built, by what there is to see: what things are called, in small letters, and their numbers. A theme can put a word in front. */
	public static List<String> builtIn(Set<String> seen)
	{
		return ALL.stream().filter(u -> u.looks.stream().anyMatch(l -> seen.stream().anyMatch(s -> s.equals(l) || s.endsWith(" " + l)))).map(u -> u.name).collect(Collectors.toList());
	}

	/** Coins for the rooms these go in. A fairy ring and a spirit tree each take a garden, so they don't take a higher level together. */
	public static int roomCost(Collection<Upgrade> left, Collection<String> built)
	{
		Set<String> rooms = ALL.stream().filter(u -> built.contains(u.name)).map(u -> u.room).collect(Collectors.toSet());
		int cost = left.stream().map(u -> u.room).distinct().filter(r -> !rooms.contains(r)).mapToInt(ROOMS::get).sum();
		Set<String> parts = left.stream().map(u -> u.part).collect(Collectors.toSet());
		return cost + (parts.contains("RING") && parts.contains("TREE") ? ROOMS.get("garden") : 0);
	}

	/** Everything to keep count of. */
	public static Set<Integer> items()
	{
		return ALL.stream().flatMap(u -> u.materials.stream()).map(Supply::getItemId).collect(Collectors.toSet());
	}

	public String getPart()
	{
		return part;
	}

	/** The level it takes. @param boosted with a crystal saw and a spicy stew, or only the stew for what takes no saw. Not before the room can be there. */
	public int getLevel(boolean boosted)
	{
		return boosted ? Math.max(ROOM_LEVELS.get(room), level - early) : level;
	}

	public int getIcon()
	{
		return icon;
	}

	public List<Supply> getMaterials()
	{
		return materials;
	}

	public String getName()
	{
		return name;
	}

	public String getAlso()
	{
		return also;
	}

	public long cost(Map<Integer, Long> prices)
	{
		return materials.stream().mapToLong(m -> m.getQuantity() * prices.getOrDefault(m.getItemId(), 0L)).sum();
	}
}
