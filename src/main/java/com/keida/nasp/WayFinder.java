package com.keida.nasp;

import com.keida.nasp.core.Slot;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.events.PluginMessage;

/**
 * Talks to the Shortest Path plugin: asks which patch is quickest to reach with the teleports the player
 * allows, and has it draw the way. Without that plugin, the first patch on the list is used and no line is drawn.
 */
final class WayFinder
{
	private static final String SHORTEST_PATH = "shortestpath";
	/** How many tiles a spell has to save over a tab or walking. */
	private static final int SPELL_PENALTY = 30;
	/** Ticks to wait for an answer before carrying on without one. */
	static final int PATIENCE = 10;

	/** The patch to go to and how. */
	static final class Way
	{
		final Slot slot;
		/** Teleports and transport in order, such as "Falador Teleport". Empty means on foot. */
		final List<String> travel;
		/** Whether Shortest Path worked it out. */
		final boolean found;
		/** Tiles on foot, or 0 if unknown. */
		final int tiles;

		Way(Slot slot, List<String> travel, boolean found)
		{
			this(slot, travel, found, 0);
		}

		Way(Slot slot, List<String> travel, boolean found, int tiles)
		{
			this.tiles = tiles;
			this.slot = slot;
			this.travel = travel;
			this.found = found;
		}
	}

	private final Consumer<Object> post;
	private final Consumer<Way> answer;
	private Map<WorldPoint, Slot> asked = Map.of();
	private String id = "";
	private int questions;
	private int waited = -1;
	private boolean drawn;
	private boolean adjusted;

	/**
	 * @param post puts a message on RuneLite's event bus
	 * @param answer called once per question, and again if Shortest Path answers after we gave up on it
	 */
	WayFinder(Consumer<Object> post, Consumer<Way> answer)
	{
		this.post = post;
		this.answer = answer;
	}

	static WorldPoint tile(Slot slot)
	{
		return new WorldPoint(slot.getX(), slot.getY(), 0);
	}

	/**
	 * Has Shortest Path use the tabs and jewellery being carried until {@link #clear}. Its own default leaves out
	 * anything that gets used up. This doesn't touch the player's saved settings.
	 */
	void preferItems(boolean minigames)
	{
		Map<String, Object> settings = new HashMap<>();
		settings.put("useTeleportationItems", "Inventory");
		settings.put("useTeleportationTablets", true);
		settings.put("costConsumableTeleportationItems", 0);
		settings.put("costTeleportationSpells", SPELL_PENALTY);
		settings.put("highlightInventoryItems", true);
		if (!minigames)
		{
			settings.put("useTeleportationMinigames", false);
		}
		adjusted = true;
		post.accept(new PluginMessage(SHORTEST_PATH, "path", Map.of("config", settings)));
	}

	/** Asks for the quickest of these patches. */
	void ask(Collection<Slot> slots)
	{
		if (slots.isEmpty())
		{
			return;
		}
		asked = new LinkedHashMap<>();
		slots.forEach(s -> asked.putIfAbsent(tile(s), s));
		id = "notanotherskillingplugin-" + ++questions;
		waited = 0;
		post.accept(new PluginMessage(SHORTEST_PATH, "query", Map.of("id", id, "target", new ArrayList<>(asked.keySet()))));
	}

	void onMessage(PluginMessage message)
	{
		if (!SHORTEST_PATH.equals(message.getNamespace()) || !"result".equals(message.getName())
			|| !id.equals(message.getData().get("id")))
		{
			return;
		}
		waited = -1;
		Slot slot = Boolean.TRUE.equals(message.getData().get("reached")) ? asked.get(message.getData().get("target")) : null;
		if (slot == null)
		{
			giveUp();
			return;
		}
		answer.accept(new Way(slot, travel(message.getData().get("transports")), true,
			tilesOnFoot(message.getData().get("path"))));
	}

	void onTick()
	{
		if (waited >= 0 && ++waited > PATIENCE)
		{
			waited = -1;
			giveUp();
		}
	}

	/** Has Shortest Path draw the line on the ground, minimap and world map. */
	void draw(Slot slot)
	{
		drawn = true;
		post.accept(new PluginMessage(SHORTEST_PATH, "path", Map.of("target", tile(slot))));
	}

	/** Forgets the question, takes away the line and puts Shortest Path's settings back, but only if they were ours. */
	void clear()
	{
		id = "";
		waited = -1;
		if (drawn || adjusted)
		{
			drawn = false;
			adjusted = false;
			post.accept(new PluginMessage(SHORTEST_PATH, "clear", Map.of()));
		}
	}

	private void giveUp()
	{
		answer.accept(new Way(asked.values().iterator().next(), List.of(), false));
	}

	/** Counts the steps between neighbouring tiles, so teleports and boats don't count. */
	static int tilesOnFoot(Object path)
	{
		int tiles = 0;
		WorldPoint before = null;
		for (Object point : path instanceof List ? (List<?>) path : List.of())
		{
			if (!(point instanceof WorldPoint))
			{
				return 0;
			}
			if (before != null && before.distanceTo((WorldPoint) point) == 1)
			{
				tiles++;
			}
			before = (WorldPoint) point;
		}
		return tiles;
	}

	private static List<String> travel(Object transports)
	{
		Set<String> names = new LinkedHashSet<>();
		if (transports instanceof List)
		{
			for (Object transport : (List<?>) transports)
			{
				Object name = transport instanceof Map ? ((Map<?, ?>) transport).get("displayInfo") : null;
				if (name instanceof String && !((String) name).isEmpty())
				{
					names.add((String) name);
				}
			}
		}
		return new ArrayList<>(names);
	}
}
