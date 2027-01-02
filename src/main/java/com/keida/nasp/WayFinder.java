package com.keida.nasp;

import com.keida.nasp.core.Slot;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.events.PluginMessage;

/**
 * Talks to the Shortest Path plugin: asks which patch is quickest to reach with the teleports the player
 * allows, and has it draw the way. Without that plugin, the first patch on the list is used and no line is drawn.
 */
final class WayFinder
{
	private static final String SHORTEST_PATH = "shortestpath";
	/**
	 * How many tiles a tab or a charge has to save over walking. Less than what a Taverley tab saves on the way there from the
	 * Falador tree (67), and more than another trip to Falador does (25 with a tab, 9 with a ring).
	 */
	private static final int WORTH_A_CHARGE = 40;
	/** How many more a spell has to save when tabs were packed, so those come first. */
	private static final int SPELL_PENALTY = 30;
	private static final int NEARBY = 10;
	/** Ticks to wait for an answer before carrying on without one. */
	static final int PATIENCE = 10;

	/** The patch to go to and how. */
	static final class Way
	{
		final Slot slot;
		/** Teleports and transport in order. Empty means on foot. */
		List<Hop> travel;
		/** Whether Shortest Path worked it out. */
		final boolean found;
		/** Tiles on foot, or 0 if unknown. */
		final int tiles;
		/** Whether Shortest Path just hasn't answered yet. The real answer may still come. */
		boolean late;
		/** Everything to click on the way, in order. */
		List<Hop> clicks = List.of();

		Way(Slot slot, List<Hop> travel, boolean found)
		{
			this(slot, travel, found, 0);
		}

		Way(Slot slot, List<Hop> travel, boolean found, int tiles)
		{
			this.tiles = tiles;
			this.slot = slot;
			this.travel = travel;
			this.found = found;
		}

		/** Leaves out the jump into the swamp, for going to the mushtree in the meadow instead. What that one would lead to is there already. */
		void goAround()
		{
			Hop jump = travel.stream().filter(Mushtrees::isJump).findFirst().get();
			travel = travel.stream().filter(h -> h != jump && !(jump.isBefore(h) && h.to != null && h.to.distanceTo(Mushtrees.MEADOW) < NEARBY)).collect(Collectors.toList());
			clicks = clicks.stream().filter(h -> h.isBefore(jump)).collect(Collectors.toList());
		}
	}

	/** Keeps the answers to different skills' questions apart. */
	private final String name;
	private final Consumer<Object> post;
	private final Consumer<Way> answer;
	private Map<WorldPoint, Slot> asked = Map.of();
	private String id = "";
	private int questions;
	private int waited = -1;
	private boolean drawn;
	private boolean adjusted;
	private Map<String, Object> settings = Map.of();

	/**
	 * @param name who's asking
	 * @param post puts a message on RuneLite's event bus
	 * @param answer called once per question, and again if Shortest Path answers after we gave up on it
	 */
	WayFinder(String name, Consumer<Object> post, Consumer<Way> answer)
	{
		this.name = name;
		this.post = post;
		this.answer = answer;
	}

	static WorldPoint tile(Slot slot)
	{
		return new WorldPoint(slot.getX(), slot.getY(), slot.getFloor());
	}

	/**
	 * Shortest Path settings that put the tabs and jewellery being carried first, but not for a few steps. Its own default
	 * leaves out anything that gets used up.
	 *
	 * @param casting whether spells take the place of tabs
	 */
	static Map<String, Object> itemSettings(boolean minigames, boolean casting)
	{
		Map<String, Object> settings = new HashMap<>();
		settings.put("teleportationItemsEnabled", true);
		settings.put("useTeleportationItems", "Inventory");
		settings.put("useTeleportationTablets", true);
		// Everything's packed before the run, so there's no going back to a bank for a teleport halfway through.
		settings.put("includeBankPath", false);
		settings.put("costConsumableTeleportationItems", WORTH_A_CHARGE);
		settings.put("costTeleportationSpells", casting ? WORTH_A_CHARGE : WORTH_A_CHARGE + SPELL_PENALTY);
		settings.put("highlightSpellbookSpells", true);
		// Free, but slow to cast, and it would go before a tab whenever it's ready.
		settings.put("costTeleportationSpellsHome", WORTH_A_CHARGE + SPELL_PENALTY);
		// We point those out ourselves, with a word on them, and not before it's time.
		settings.put("highlightInventoryItems", false);
		if (!minigames)
		{
			settings.put("useTeleportationMinigames", false);
		}
		return settings;
	}

	/** Changes Shortest Path's settings until {@link #clear}, in place of any earlier changes. This doesn't touch the ones the player saved. */
	void adjust(Map<String, Object> settings)
	{
		adjusted = true;
		this.settings = settings;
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
		id = "notanotherskillingplugin-" + name + "-" + ++questions;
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
			giveUp(false);
			return;
		}
		Object transports = message.getData().get("transports");
		Way way = new Way(slot, Hop.read(transports), true, tilesOnFoot(message.getData().get("path")));
		way.clicks = Hop.clicks(transports);
		answer.accept(way);
	}

	void onTick()
	{
		if (waited >= 0 && ++waited > PATIENCE)
		{
			waited = -1;
			giveUp(true);
		}
	}

	/** Has Shortest Path draw the line on the ground, minimap and world map. */
	void draw(Slot slot)
	{
		draw(List.of(slot));
	}

	/** To whichever of these is quickest. */
	void draw(List<Slot> slots)
	{
		drawTo(slots.size() == 1 ? tile(slots.get(0)) : slots.stream().map(WayFinder::tile).collect(Collectors.toSet()));
	}

	/** @param target a tile, or several to pick from */
	void drawTo(Object target)
	{
		drawn = true;
		// With the settings again, because another plugin can have wiped them since.
		post.accept(new PluginMessage(SHORTEST_PATH, "path", adjusted ? Map.of("target", target, "config", settings) : Map.of("target", target)));
	}

	/** Takes away the line but keeps the settings. */
	void hide()
	{
		if (!drawn)
		{
			return;
		}
		drawn = false;
		post.accept(new PluginMessage(SHORTEST_PATH, "clear", Map.of()));
		if (adjusted)
		{
			adjust(settings);
		}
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

	private void giveUp(boolean late)
	{
		Way way = new Way(asked.values().iterator().next(), List.of(), false);
		way.late = late;
		answer.accept(way);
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
}
