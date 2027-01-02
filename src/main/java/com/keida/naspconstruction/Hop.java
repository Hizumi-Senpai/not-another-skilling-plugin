package com.keida.naspconstruction;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.coords.WorldPoint;

/** One jump on the way somewhere: a teleport, a boat, a bird, or a guide to follow. */
final class Hop
{
	/** Jumps shorter than this are doors, stairs and stiles, which need no explaining. */
	private static final int WORTH_SAYING = 20;

	private static final Map<String, String> TWINS = Map.of("camelot portal", "seers' village portal", "seers' village portal", "camelot portal",
		"varrock portal", "grand exchange portal", "grand exchange portal", "varrock portal", "watchtower portal", "yanille portal", "yanille portal", "watchtower portal");

	/** What to do, such as "Follow Mountain Guide" or "Falador tablet". */
	final String label;
	/** Where it goes by name, or null if Shortest Path doesn't say. */
	final String place;
	/** The person or object to use, or -1 for a teleport. */
	final int id;
	final WorldPoint from;
	final WorldPoint to;
	/** Which part of the route this is, counting from 0. */
	private int order;

	Hop(String label, String place, int id, WorldPoint from, WorldPoint to)
	{
		this.label = label;
		this.place = place;
		this.id = id;
		this.from = from;
		this.to = to;
	}

	/**
	 * Whether this is someone to click for it. Shortest Path only knows one ID for each, and some have another
	 * depending on the player's quests, so their name counts too.
	 */
	boolean isWith(String name)
	{
		String click = place != null && label.endsWith(": " + place) ? label.substring(0, label.length() - place.length() - 2) : label;
		return id > 0 && name != null && name.length() > 2 && click.endsWith(" " + name);
	}

	/**
	 * Whether this is the object to click for it, by its name. Some portals in a house have two places to go to after a diary,
	 * and are called after the other one.
	 */
	boolean isObject(String name)
	{
		String wanted = name == null ? "" : name.toLowerCase(Locale.ENGLISH);
		return id > 0 && wanted.length() > 2 && getWays().stream().map(w -> w.split(": ")[0].toLowerCase(Locale.ENGLISH))
			.anyMatch(w -> w.endsWith(" " + wanted) || w.endsWith(" " + TWINS.getOrDefault(wanted, wanted)));
	}

	/** Each way to make this jump, when there are several to the same place. */
	List<String> getWays()
	{
		return List.of(label.split(" or "));
	}

	/** Whether it's a spell, going by how Shortest Path writes those: "Varrock Teleport", and "Varrock tablet" for the item. */
	boolean isSpell()
	{
		return id <= 0 && getWays().stream().allMatch(w -> !w.contains("Minigame") && w.matches("[A-Z][^:]* Teleport(: .*)?|Teleport to House( \\(\\w+\\))?"));
	}

	/** What to do in words, without saying the same thing twice: "Enter Ardougne Portal" and "Captain Barnaby: Brimhaven". */
	String getText()
	{
		if (isSpell())
		{
			return "Cast " + label;
		}
		if (place == null || !label.endsWith(": " + place) || label.contains(" or "))
		{
			return label;
		}
		String click = label.substring(0, label.length() - place.length() - 2);
		// A portal nexus has a key for each place: "J: Falador Portal".
		if (place.matches("\\w: .*") && click.endsWith(" " + place.substring(3)))
		{
			return click + " (" + place.charAt(0) + ")";
		}
		return click.startsWith(place + " ") ? click.substring(place.length() + 1) + ": " + place : click.endsWith(" " + place) ? click : label;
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

	/** The code to dial, such as "AJR", or null if this isn't a fairy ring or if it takes several. */
	String getFairyCode()
	{
		String code = place == null || !label.toLowerCase(Locale.ENGLISH).contains("fairy") ? "" : place.replace("Fairy Ring", "").replace(" ", "");
		return code.matches("[ABCD][IJKL][PQRS]") ? code : null;
	}

	/** The destinations to look for in the menu this opens, such as "Farming Guild". Empty if there's nothing to pick. */
	Set<String> getChoices()
	{
		Set<String> choices = new HashSet<>();
		for (String way : getWays())
		{
			int colon = way.lastIndexOf(": ");
			if (colon >= 0)
			{
				// Some are numbered, such as "6. Nemus Retreat".
				choices.add(way.substring(colon + 2).replaceFirst("^\\w{1,2}\\. ", "").replaceFirst(" Portal$", "").trim().toLowerCase(Locale.ENGLISH));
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
		for (Hop hop : all(transports))
		{
			if (hop.isShort())
			{
				continue;
			}
			WorldPoint from = hop.from;
			WorldPoint to = hop.to;
			hops.merge(from == null || to == null ? List.of(hop.label) : List.of(from, to), hop,
				(a, b) -> a.label.equals(b.label) ? a : new Hop(a.label + " or " + b.label, a.place, a.id, a.from, a.to).at(a.order));
		}
		return new ArrayList<>(hops.values());
	}

	/** Everything to click on the way, doors and stairs too: whatever has an object or person to it. */
	static List<Hop> clicks(Object transports)
	{
		return all(transports).stream().filter(h -> h.id > 0 && h.from != null && h.to != null).collect(Collectors.toList());
	}

	private static List<Hop> all(Object transports)
	{
		List<Hop> hops = new ArrayList<>();
		List<?> route = transports instanceof List ? (List<?>) transports : List.of();
		for (int i = 0; i < route.size(); i++)
		{
			Hop hop = route.get(i) instanceof Map ? one((Map<?, ?>) route.get(i)) : null;
			if (hop != null)
			{
				hops.add(hop.at(i));
			}
		}
		return hops;
	}

	private Hop at(int order)
	{
		this.order = order;
		return this;
	}

	/** Whether this comes earlier on the same route. */
	boolean isBefore(Hop other)
	{
		return order < other.order;
	}

	/** Whether it's only a door, stairs or the like. */
	boolean isShort()
	{
		return place == null && (from == null || to == null || from.distanceTo(to) <= WORTH_SAYING);
	}

	/** Reads one transport, or returns null if there's nothing to say about it. */
	private static Hop one(Map<?, ?> transport)
	{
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
		return place == null && click == null ? null : new Hop(click == null ? place : place == null ? click : click + ": " + place, place, id, from, to);
	}

	private static String text(Object value)
	{
		return value instanceof String && !((String) value).trim().isEmpty() ? ((String) value).trim() : null;
	}
}
