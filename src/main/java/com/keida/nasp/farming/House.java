package com.keida.nasp.farming;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * What the player's house can teleport to, going by what they ticked in Shortest Path's settings. It only sends people
 * through what's ticked there, so there's no use in knowing about anything else.
 */
public final class House
{
	public static final House NONE = new House(false, false, Set.of());

	private static final String FARMING_GUILD = "box:FANCY";
	private static final String FALADOR_PARK = "box:ORNATE";
	private static final String SPIRIT_TREE = "tree";
	private static final String DIGSITE = "item:DIGSITE_PENDANT";
	private static final String TALISMAN = "item:XERICS_TALISMAN";
	private static final List<String> BOXES = List.of("NONE", "BASIC", "FANCY", "ORNATE");

	/** What in a house gets close to the patches at each place. */
	private static final Map<String, List<String>> WAYS = new HashMap<>();

	static
	{
		WAYS.put("Farming Guild", List.of(FARMING_GUILD));
		WAYS.put("Varrock", List.of("VARROCK"));
		WAYS.put("Lumbridge", List.of("LUMBRIDGE"));
		WAYS.put("Falador", List.of(FALADOR_PARK, "FALADOR"));
		WAYS.put("Taverley", List.of("FALADOR"));
		WAYS.put("Gnome Stronghold", List.of(SPIRIT_TREE));
		WAYS.put("Catherby", List.of("CATHERBY", "CAMELOT"));
		WAYS.put("Fossil Island", List.of(DIGSITE));
		WAYS.put("Ardougne", List.of("ARDOUGNE"));
		WAYS.put("Hosidius", List.of(TALISMAN));
		WAYS.put("Civitas illa Fortis", List.of("CIVITAS_ILLA_FORTIS"));
		WAYS.put("Troll Stronghold", List.of("TROLL_STRONGHOLD", "TROLLHEIM"));
		WAYS.put("Weiss", List.of("WEISS"));
		WAYS.put("Harmony Island", List.of("HARMONY_ISLAND"));
	}

	/**
	 * What to tell Shortest Path about the player's house for a run, on top of what they ticked there. It can be told about a
	 * jewellery box and a spirit tree, but not about a single portal.
	 *
	 * @param settings as in {@link #read}
	 * @param built what's in the house, by name
	 */
	public static Map<String, Object> settings(UnaryOperator<String> settings, Collection<String> built)
	{
		Map<String, Object> more = new HashMap<>();
		boolean tree = built.contains("Spirit tree");
		int box = BOXES.stream().filter(b -> built.contains(nameOf(b) + " jewellery box")).mapToInt(BOXES::indexOf).max().orElse(0);
		if (!tree && box == 0)
		{
			return more;
		}
		if (!isOn(settings.apply("usePoh")))
		{
			more.put("usePoh", true);
			// What was never ticked would count as all of them.
			if (settings.apply("pohNexusPortals") == null)
			{
				more.put("useTeleportationPortalsPoh", false);
			}
			if (settings.apply("pohMountedItems") == null)
			{
				more.put("usePohMountedItems", false);
			}
		}
		if (tree)
		{
			more.put("usePohSpiritTree", true);
		}
		String ticked = settings.apply("pohJewelleryBoxTier");
		more.put("pohJewelleryBoxTier", nameOf(BOXES.get(Math.max(box, ticked == null ? 0 : BOXES.indexOf(ticked)))));
		return more;
	}

	/** What something in a house is called in the list for {@link #settings}, or null if it goes nowhere. @param name in small letters, as the game has it */
	public static String travelBy(String name)
	{
		return name.endsWith("spirit tree") || name.equals("spiritual fairy tree") ? "Spirit tree"
			: BOXES.stream().map(b -> nameOf(b) + " jewellery box").filter(b -> b.toLowerCase(Locale.ENGLISH).equals(name)).findFirst().orElse(null);
	}

	/** "Ornate" for "ORNATE". */
	private static String nameOf(String tier)
	{
		return tier.charAt(0) + tier.substring(1).toLowerCase(Locale.ENGLISH);
	}

	private final boolean used;
	/** Whether every portal counts as built, which is what Shortest Path makes of it when none were picked. */
	private final boolean everyPortal;
	private final Set<String> ways;

	private House(boolean used, boolean everyPortal, Set<String> ways)
	{
		this.used = used;
		this.everyPortal = everyPortal;
		this.ways = ways;
	}

	/** @param settings gives a setting of Shortest Path by its key, or null if it was never touched */
	public static House read(UnaryOperator<String> settings)
	{
		if (!isOn(settings.apply("usePoh")))
		{
			return NONE;
		}
		Set<String> ways = new HashSet<>();
		String portals = settings.apply("pohNexusPortals");
		names(portals).forEach(ways::add);
		if (isOn(settings.apply("usePohSpiritTree")))
		{
			ways.add(SPIRIT_TREE);
		}
		String tier = settings.apply("pohJewelleryBoxTier");
		int box = tier == null ? BOXES.size() - 1 : BOXES.indexOf(tier.toUpperCase(Locale.ENGLISH));
		// A better box also goes everywhere the ones before it do.
		BOXES.stream().limit(box + 1).forEach(b -> ways.add("box:" + b));
		String mounted = settings.apply("pohMountedItems");
		(mounted != null ? names(mounted) : "false".equals(settings.apply("usePohMountedItems")) ? List.<String>of() : List.of("DIGSITE_PENDANT", "XERICS_TALISMAN"))
			.forEach(i -> ways.add("item:" + i));
		return new House(true, portals == null && isOn(settings.apply("useTeleportationPortalsPoh")), ways);
	}

	private static boolean isOn(String setting)
	{
		return "true".equals(setting);
	}

	/** Reads the {@code ["A", "B"]} form RuneLite keeps lists in. */
	private static List<String> names(String list)
	{
		return list == null ? List.of() : Arrays.asList(list.replaceAll("[^A-Z_,]", "").split(","));
	}

	/** Whether the player has their house teleports set up at all. */
	public boolean isUsed()
	{
		return used;
	}

	/** Whether the house is a way to a place, by the name {@link Teleport} has for it. */
	boolean goesTo(String place)
	{
		return WAYS.getOrDefault(place, List.of()).stream().anyMatch(this::has);
	}

	private boolean has(String way)
	{
		return ways.contains(way) || (everyPortal && !way.contains(":") && !way.equals(SPIRIT_TREE));
	}

	/** Whether there's a portal to Civitas illa Fortis, for the patches further out in Varlamore. */
	boolean goesToCivitas()
	{
		return has("CIVITAS_ILLA_FORTIS");
	}
}
