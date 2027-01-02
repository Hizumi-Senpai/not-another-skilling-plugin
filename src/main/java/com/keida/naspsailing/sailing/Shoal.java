package com.keida.naspsailing.sailing;

import com.keida.naspsailing.core.Lines;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** One shoal of fish for trawling, which swims around between the same few stops. */
public final class Shoal
{
	/** The least Fishing level for any of them. */
	public static final int FISHING = 69;
	private static final List<Shoal> ALL = Lines.of("shoals.txt").stream().map(l -> new Shoal(l.split(" "))).collect(Collectors.toList());

	private final String fish;
	private final int fishing;
	private final int ticks;
	/** How good a net it takes. */
	private final int net;
	private final char water;
	private final List<Place> stops = new ArrayList<>();

	private Shoal(String[] parts)
	{
		fish = parts[0].replace('_', ' ');
		fishing = Integer.parseInt(parts[1]);
		ticks = Integer.parseInt(parts[2]);
		net = Integer.parseInt(parts[3]);
		water = parts[4].charAt(0);
		for (int i = 5; i < parts.length; i++)
		{
			String[] tile = parts[i].split(",");
			stops.add(new Place(Integer.parseInt(tile[0]), Integer.parseInt(tile[1]), water));
		}
	}

	/** Where the best fish are that the player and the boat are up to, or nothing. @param boat what it has, in the order of {@link Refit.Part} */
	public static List<Shoal> best(int fishing, int[] boat)
	{
		List<Shoal> open = ALL.stream().filter(s -> s.fishing <= fishing && boat != null && boat[Refit.Part.NET.ordinal()] >= s.net && Waters.isSafe(s.water, boat))
			.collect(Collectors.toList());
		int most = open.stream().mapToInt(s -> s.fishing).max().orElse(0);
		return open.stream().filter(s -> s.fishing == most).collect(Collectors.toList());
	}

	/** Ticks a shoal of this fish stays in one place, or 0. */
	public static int ticks(String fish)
	{
		return ALL.stream().filter(s -> s.fish.equals(fish)).mapToInt(s -> s.ticks).findFirst().orElse(0);
	}

	/** The stop closest to a tile. */
	public Place closest(int x, int y)
	{
		return stops.stream().min(Comparator.comparingDouble(p -> Math.hypot(p.getX() - x, p.getY() - y))).get();
	}

	public String getFish()
	{
		return fish;
	}
}
