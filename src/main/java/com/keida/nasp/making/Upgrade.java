package com.keida.nasp.making;

import com.keida.nasp.core.Lines;
import com.keida.nasp.core.Supply;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Something in the player's house that gets them around or restores them, such as a pool. */
public final class Upgrade
{
	private static final String TEA = "TEA";
	/** What a servant needs, which isn't something to pick either. */
	public static final String BED = "BED";
	private static final List<Upgrade> ALL = Lines.of("house.txt").stream().map(l -> new Upgrade(l.split(" ", 9))).collect(Collectors.toList());

	/** What it's part of. Every pool is built on top of the one before it. */
	private final String part;
	private final int level;
	private final boolean sawn;
	private final Room room;
	private final int icon;
	private final List<String> looks;
	private final List<Supply> materials;
	private final String name;
	/** What else it takes, or nothing. */
	private final String also;
	/** The same as something to make, once. */
	private final Recipe recipe;

	private Upgrade(String[] parts)
	{
		part = parts[0];
		level = Integer.parseInt(parts[1]);
		sawn = parts[2].equals("saw");
		room = Room.of(parts[3].replace('_', ' '));
		icon = Integer.parseInt(parts[4]);
		looks = Arrays.asList(parts[5].replace('_', ' ').split("/"));
		materials = Recipe.supplies(parts[6]);
		String[] words = parts[8].split("@");
		name = words[0];
		also = words.length == 1 ? "" : words[1];
		recipe = Recipe.forHouse(level, icon, parts[6], sawn, name + "@" + room.getLabel() + ":" + parts[7]);
	}

	/** The parts, in order, such as "POOL". */
	public static List<String> parts()
	{
		return ALL.stream().map(u -> u.part).filter(p -> !p.startsWith(TEA) && !p.equals(BED)).distinct().collect(Collectors.toList());
	}

	/** What's left to build for making tea. @param best the level of the best thing to build with it: the last shelves are only worth it for something higher than those */
	public static List<Upgrade> leftForTea(Collection<String> built, int best)
	{
		return ALL.stream().map(u -> u.part).filter(p -> p.startsWith(TEA)).distinct().flatMap(p -> left(p, built).stream()).filter(u -> u.level < best - 3).collect(Collectors.toList());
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

	/** What a part of the tea kitchen can look like. @param place such as "sink" */
	public static Set<Integer> forTea(String place)
	{
		return ALL.stream().filter(u -> u.part.equals("TEA" + place.toUpperCase(Locale.ENGLISH))).flatMap(u -> u.looks.stream()).map(Integer::parseInt).collect(Collectors.toSet());
	}

	/** Everything to keep count of. */
	public static Set<Integer> items()
	{
		return ALL.stream().flatMap(u -> u.materials.stream()).map(Supply::getItemId).collect(Collectors.toSet());
	}

	public Recipe getRecipe()
	{
		return recipe;
	}

	public Room getRoom()
	{
		return room;
	}

	public boolean isSawn()
	{
		return sawn;
	}

	public String getPart()
	{
		return part;
	}

	/** The level it takes with these boosts. Not before the room can be there. */
	public int getLevel(Collection<Boost> picked)
	{
		// There's no tea yet while the kitchen is being built.
		Collection<Boost> boosts = room != Room.KITCHEN ? picked : picked.stream().filter(b -> b != Boost.TEA).collect(Collectors.toList());
		return IntStream.range(room.getLevel(), level).filter(l -> l + Boost.levels(boosts, sawn, l) >= level).findFirst().orElse(level);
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
