package com.keida.nasp;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;

/** One jump on the way somewhere: a teleport, a boat, a bird, or a guide to follow. */
final class Hop
{
	/** Jumps shorter than this are doors, stairs and stiles, which need no explaining. */
	private static final int WORTH_SAYING = 20;

	/** What to do, such as "Follow Mountain Guide" or "Falador tablet". */
	final String label;
	/** Where it goes by name, or null if Shortest Path doesn't say. */
	final String place;
	/** The person or object to use, or -1 for a teleport. */
	final int id;
	final WorldPoint from;
	final WorldPoint to;

	Hop(String label, String place, int id, WorldPoint from, WorldPoint to)
	{
		this.label = label;
		this.place = place;
		this.id = id;
		this.from = from;
		this.to = to;
	}

	/** The quetzal landing site to pick on the map, or null if this isn't a quetzal. */
	String getQuetzalStop()
	{
		if (place == null || !(label.startsWith("Travel Renu") || label.contains("uetzal whistle")))
		{
			return null;
		}
		return place.substring(place.lastIndexOf(": ") + 1).trim();
	}

	/** The destinations to look for in the menu this opens, such as "Farming Guild". Empty if there's nothing to pick. */
	Set<String> getChoices()
	{
		Set<String> choices = new HashSet<>();
		for (String way : label.split(" or "))
		{
			int colon = way.lastIndexOf(": ");
			if (colon >= 0)
			{
				// Some are numbered, such as "6. Nemus Retreat".
				choices.add(way.substring(colon + 2).replaceFirst("^\\w{1,2}\\. ", "").trim().toLowerCase(Locale.ENGLISH));
			}
		}
		return choices;
	}

	/**
	 * Reads the transports of a Shortest Path answer. Each has a display name, or what to click and its ID
	 * ("Follow Mountain Guide 14529"), or both.
	 */
	static List<Hop> read(Object transports)
	{
		// Different teleports to the same spot come as separate entries.
		Map<List<Object>, Hop> hops = new LinkedHashMap<>();
		for (Object entry : transports instanceof List ? (List<?>) transports : List.of())
		{
			if (!(entry instanceof Map))
			{
				continue;
			}
			Map<?, ?> transport = (Map<?, ?>) entry;
			String place = text(transport.get("displayInfo"));
			String click = text(transport.get("objectInfo"));
			WorldPoint from = transport.get("origin") instanceof WorldPoint ? (WorldPoint) transport.get("origin") : null;
			WorldPoint to = transport.get("destination") instanceof WorldPoint ? (WorldPoint) transport.get("destination") : null;

			int id = -1;
			if (click != null)
			{
				int space = click.lastIndexOf(' ');
				String last = click.substring(space + 1);
				if (space > 0 && last.matches("\\d{1,9}"))
				{
					id = Integer.parseInt(last);
					click = click.substring(0, space);
				}
			}
			boolean far = from != null && to != null && from.distanceTo(to) > WORTH_SAYING;
			if (place == null && (click == null || !far))
			{
				continue;
			}
			String label = click == null ? place : place == null ? click : click + ": " + place;
			Hop hop = new Hop(label, place, id, from, to);
			hops.merge(from == null || to == null ? List.of(label) : List.of(from, to), hop,
				(a, b) -> a.label.equals(b.label) ? a : new Hop(a.label + " or " + b.label, a.place, a.id, a.from, a.to));
		}
		return new ArrayList<>(hops.values());
	}

	private static String text(Object value)
	{
		return value instanceof String && !((String) value).trim().isEmpty() ? ((String) value).trim() : null;
	}
}
