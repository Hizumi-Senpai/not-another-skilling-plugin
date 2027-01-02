package com.keida.naspsailing.sailing;

import com.keida.naspsailing.core.Lines;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Somewhere at sea to go for wrecks or something to hunt, or a salvaging station by a dock. */
public final class Place
{
	private static final Map<String, List<Place>> WRECKS = read("wrecks.txt");
	/** By the animal's number. */
	private static final Map<String, List<Place>> GROUNDS = read("grounds.txt");
	private static final String STATION = "S";

	private final int x;
	private final int y;
	private final char water;

	Place(int x, int y, char water)
	{
		this.x = x;
		this.y = y;
		this.water = water;
	}

	private static Map<String, List<Place>> read(String file)
	{
		Map<String, List<Place>> places = new HashMap<>();
		for (String line : Lines.of(file))
		{
			String[] parts = line.split(" ");
			places.computeIfAbsent(parts[0], p -> new ArrayList<>()).add(new Place(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), parts[3].charAt(0)));
		}
		return places;
	}

	private static List<Place> safe(Map<String, List<Place>> places, int key, int[] boat)
	{
		return places.getOrDefault(Integer.toString(key), List.of()).stream().filter(p -> Waters.isSafe(p.water, boat)).collect(Collectors.toList());
	}

	/** The biggest kind of wreck the player can salvage somewhere the boat can go, from 0 for small ones. @param boat what it has, in the order of {@link Refit.Part} */
	public static int bestWreck(int level, int[] boat)
	{
		int kind = Method.wreck(level);
		while (kind > 0 && wrecks(kind, boat).isEmpty())
		{
			kind--;
		}
		return kind;
	}

	/** Where wrecks of a kind are that the boat can get to. */
	public static List<Place> wrecks(int kind, int[] boat)
	{
		return safe(WRECKS, kind, boat);
	}

	/** Where an animal lives that the boat can get to. @param npc its number */
	public static List<Place> grounds(int npc, int[] boat)
	{
		return safe(GROUNDS, npc, boat);
	}

	/** Where to sort salvage ashore. */
	public static List<Place> stations()
	{
		return Collections.unmodifiableList(WRECKS.get(STATION));
	}

	public int getX()
	{
		return x;
	}

	public int getY()
	{
		return y;
	}
}
