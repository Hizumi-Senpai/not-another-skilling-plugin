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
import java.util.stream.Stream;
import net.runelite.api.Quest;
import net.runelite.api.gameval.ItemID;

/** Something in the player's house that gets them around or restores them, such as a pool. */
public final class Upgrade
{
	private static final String TEA = "TEA";
	private static final String FARMING = "farm";
	/** What a servant needs to work here, and what calls them over. Those aren't something to pick either. */
	public static final String BED = "BED";
	public static final String BELL = "BELL";
	/** Pays the servant by itself. */
	public static final String PURSE = "PURSE";
	private static final String NEXUS = "NEXUS";
	/** Something to put in the nexus, which has its own list to pick from. Any number of these go in, in any order. */
	private static final String TELEPORT = "TELE_";
	/** How many teleports fit in each nexus. */
	private static final int[] FITS = {4, 8, 41};
	/** Between a part and how many of its steps the player wants, as in "POOL:2". */
	private static final String STOP = ":";
	/** Every watering can with water in it, the fullest first. */
	public static final List<Integer> FILLED_CANS = List.of(ItemID.WATERING_CAN_8, ItemID.WATERING_CAN_7, ItemID.WATERING_CAN_6, ItemID.WATERING_CAN_5, ItemID.WATERING_CAN_4, ItemID.WATERING_CAN_3, ItemID.WATERING_CAN_2, ItemID.WATERING_CAN_1);
	/** Where a tree or a fairy ring goes. There's one in each garden. */
	public static final String TREE_SPACE = "29120";
	/** How to get what nobody sells, by item. */
	private static final Map<Integer, String> EARNED = Lines.of("earned.txt").stream().map(l -> l.split(" ", 2)).collect(Collectors.toMap(l -> Integer.parseInt(l[0]), l -> l[1]));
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
		recipe = Recipe.forHouse(level, icon, parts[6], sawn ? "8794:1:Saw,2347:1:Hammer" : parts[2].equals("can") ? ItemID.WATERING_CAN_0 + ":1:Watering_can" : "-", name + "@" + room.getLabel() + ":" + parts[7]);
	}

	/** The parts, in order, such as "POOL". */
	public static List<String> parts()
	{
		return ALL.stream().map(u -> u.part).filter(p -> !p.startsWith(TEA) && !p.startsWith(TELEPORT) && !isForServant(p)).distinct().collect(Collectors.toList());
	}

	public static boolean isForServant(String part)
	{
		return part.equals(BED) || part.equals(BELL) || part.equals(PURSE);
	}

	/** What's left to build for making tea. @param best the level of the best thing to build with it: the last shelves are only worth it for something higher than those */
	public static List<Upgrade> leftForTea(Collection<String> built, int best)
	{
		return ALL.stream().map(u -> u.part).filter(p -> p.startsWith(TEA)).distinct().flatMap(p -> left(p, built).stream()).filter(u -> u.level < best - 3).collect(Collectors.toList());
	}

	/** What the nexus can go to, by Magic level. */
	public static List<Upgrade> teleports()
	{
		return ALL.stream().filter(Upgrade::isTeleport).collect(Collectors.toList());
	}

	/** How many teleports fit in the best nexus among these. */
	public static int fits(Collection<String> built)
	{
		List<Upgrade> steps = steps(NEXUS);
		return IntStream.range(0, steps.size()).filter(i -> built.contains(steps.get(i).name)).map(i -> FITS[i]).max().orElse(0);
	}

	/** Every step of a part, up to where the player wants to stop. @param wish such as "POOL", or "POOL:2" for only the first two */
	public static List<Upgrade> steps(String wish)
	{
		String[] words = wish.split(STOP);
		return ALL.stream().filter(u -> u.part.equals(words[0])).limit(words.length == 1 ? Integer.MAX_VALUE : Integer.parseInt(words[1])).collect(Collectors.toList());
	}

	/** What to wish for to stop after this many steps, or null if there's no such thing. */
	public static String stopAt(String part, int count)
	{
		int all = steps(part).size();
		return count < 1 || count > all ? null : count == all ? part : part + STOP + count;
	}

	/** Whether a wish is for this part, all of it or not. */
	public static boolean isFor(String wish, String part)
	{
		return wish.split(STOP)[0].equals(part.split(STOP)[0]);
	}

	/** What's left to build of a part, lowest first. @param wish the part, as in {@link #steps} @param built the names of what's there */
	public static List<Upgrade> left(String wish, Collection<String> built)
	{
		List<Upgrade> steps = steps(wish.split(STOP)[0]);
		int last = steps(wish).size();
		int done = 0;
		for (int i = 0; i < steps.size(); i++)
		{
			done = built.contains(steps.get(i).name) ? i + 1 : done;
		}
		return steps.subList(Math.min(done, last), last);
	}

	/** The best there is of a part. */
	public static Upgrade best(String wish)
	{
		return steps(wish).stream().reduce((a, b) -> b).orElseThrow();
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
		Set<Integer> items = ALL.stream().flatMap(u -> Stream.concat(u.materials.stream(), u.recipe.getTools().stream())).map(Supply::getItemId).collect(Collectors.toSet());
		items.addAll(FILLED_CANS);
		return items;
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

	/** Whether it goes where a tree or a fairy ring does. */
	public boolean isPlanted()
	{
		return recipe.getSpots().contains(Integer.parseInt(TREE_SPACE));
	}

	/** What it takes that isn't sold and that the player doesn't have, or null if there's nothing like that. */
	public Supply getUnsold(Map<Integer, Integer> owned)
	{
		return materials.stream().filter(m -> EARNED.containsKey(m.getItemId()) && !owned.containsKey(m.getItemId())).findFirst().orElse(null);
	}

	/** How to get one of those. */
	public static String howToGet(Supply unsold)
	{
		return EARNED.get(unsold.getItemId());
	}

	/** The level it takes with these boosts. Tea and stew help with the room for it as well, and a saw doesn't. */
	public int getLevel(Collection<Boost> picked)
	{
		// There's no tea yet while the kitchen is being built.
		Collection<Boost> boosts = room != Room.KITCHEN ? picked : picked.stream().filter(b -> b != Boost.TEA).collect(Collectors.toList());
		return IntStream.range(1, level).filter(l -> l + Boost.levels(boosts, sawn, l) >= level && l + Boost.levels(picked, false, l) >= room.getLevel()).findFirst().orElse(level);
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

	public boolean isTeleport()
	{
		return part.startsWith(TELEPORT);
	}

	/** What the nexus calls it. */
	public String getDestination()
	{
		return name.replace(" teleport", "");
	}

	/** What Shortest Path calls it. */
	public String getPortal()
	{
		return part.replace(TELEPORT, "");
	}

	/** The Magic level a teleport takes. */
	public int getMagic()
	{
		return Integer.parseInt(also.split(" ")[0]);
	}

	/** The quest a teleport takes, or null. */
	public Quest getQuest()
	{
		return Arrays.stream(also.split(" ")).skip(1).filter(w -> !w.equals(FARMING)).map(Quest::valueOf).findFirst().orElse(null);
	}

	/** Whether farm runs go there. */
	public boolean isForFarming()
	{
		return also.endsWith(FARMING);
	}

	public long cost(Map<Integer, Long> prices)
	{
		return materials.stream().mapToLong(m -> m.getQuantity() * prices.getOrDefault(m.getItemId(), 0L)).sum();
	}
}
