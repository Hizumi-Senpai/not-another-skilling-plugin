package com.keida.nasp;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** How many of each item the player has, by where they are. */
final class Stock
{
	private final Set<Integer> wanted;
	private final Map<String, Map<Integer, Integer>> places = new HashMap<>();

	Stock(Set<Integer> wanted)
	{
		this.wanted = wanted;
	}

	/** Keeps only the items we care about, for places that change all the time. @return whether any of those changed */
	boolean set(String place, Map<Integer, Integer> items)
	{
		Map<Integer, Integer> kept = new HashMap<>(items);
		kept.keySet().retainAll(wanted);
		return setAll(place, kept);
	}

	/** Keeps everything, so a skill added later already knows what's in the bank. @return whether anything changed */
	boolean setAll(String place, Map<Integer, Integer> items)
	{
		return !items.equals(places.put(place, new HashMap<>(items)));
	}

	boolean hasSeen(String place)
	{
		return places.containsKey(place);
	}

	void clear()
	{
		places.clear();
	}

	Map<Integer, Integer> total()
	{
		return total(places.keySet().toArray(new String[0]));
	}

	/** What's in just these places. */
	Map<Integer, Integer> total(String... from)
	{
		Map<Integer, Integer> total = new HashMap<>();
		for (String place : from)
		{
			places.getOrDefault(place, Map.of()).forEach((id, n) -> total.merge(id, n, Integer::sum));
		}
		return total;
	}

	/** "id:count,id:count" for saving. */
	String save(String place)
	{
		StringBuilder out = new StringBuilder();
		places.getOrDefault(place, Map.of()).forEach((id, n) -> out.append(out.length() == 0 ? "" : ",").append(id).append(':').append(n));
		return out.toString();
	}

	void load(String place, String saved)
	{
		if (saved == null)
		{
			return;
		}
		Map<Integer, Integer> items = new HashMap<>();
		for (String pair : saved.split(","))
		{
			String[] parts = pair.split(":");
			try
			{
				if (parts.length == 2)
				{
					items.put(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
				}
			}
			catch (NumberFormatException e)
			{
				// Skip a damaged entry; the next bank visit replaces it.
			}
		}
		setAll(place, items);
	}
}
