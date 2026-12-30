package com.keida.nasp;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;

/** Finds things in the part of the world that's loaded. */
final class Scenery
{
	/** How far people wander. */
	private static final int PERSON_TILES = 15;
	private static final int PORT_TILES = 40;
	/** How far from their patch gardeners can be. */
	private static final int GARDENER_TILES = 20;

	private Scenery()
	{
	}

	/** Whether a tile is in a player's house, where every house is a copy of the same stretch of the map. */
	static boolean isHouse(WorldPoint tile)
	{
		return tile != null && tile.getX() >= 1856 && tile.getX() < 2048 && tile.getY() >= 7040 && tile.getY() < 7112;
	}

	/** What to click in a house for a teleport: the portal by its name, or whatever else in there goes to the same place. */
	static GameObject inHouse(Client client, Hop hop)
	{
		GameObject best = null;
		int bestLength = 0;
		String wanted = hop.label.toLowerCase(Locale.ENGLISH);
		GameObject nexus = null;
		for (GameObject object : all(client.getTopLevelWorldView(), o -> true))
		{
			ObjectComposition shape = client.getObjectDefinition(object.getId());
			shape = shape == null || shape.getImpostorIds() == null ? shape : shape.getImpostor();
			String name = shape == null || shape.getName() == null ? "" : shape.getName().toLowerCase(Locale.ENGLISH);
			// Any jewellery box will do, since a better one goes everywhere the others do.
			boolean fits = wanted.contains(name) || (name.contains("jewellery box") && wanted.contains("jewellery box"));
			// The way out is just called "Portal", and the fullest name wins: West Ardougne has a portal too.
			if (fits && !name.equals("portal") && name.length() > Math.max(4, bestLength))
			{
				best = object;
				bestLength = name.length();
			}
			nexus = name.contains("portal nexus") && wanted.contains(" portal") ? object : nexus;
		}
		return best != null ? best : nexus;
	}

	/** Every matching object in a part of the world, such as the player's boat. */
	static List<GameObject> all(WorldView world, Predicate<GameObject> matches)
	{
		List<GameObject> found = new ArrayList<>();
		for (Tile[][] plane : world.getScene().getTiles())
		{
			for (Tile[] row : plane)
			{
				for (Tile tile : row)
				{
					for (GameObject object : tile == null ? new GameObject[0] : tile.getGameObjects())
					{
						if (object != null && matches.test(object) && !found.contains(object))
						{
							found.add(object);
						}
					}
				}
			}
		}
		return found;
	}

	/** Whether an object is this one, or has turned into it. */
	static boolean isObject(Client client, TileObject object, int id)
	{
		if (object == null || object.getId() == id)
		{
			return object != null;
		}
		ObjectComposition shape = client.getObjectDefinition(object.getId());
		ObjectComposition now = shape == null || shape.getImpostorIds() == null ? null : shape.getImpostor();
		return now != null && now.getId() == id;
	}

	/** Something to click by its ID, also doors and other things on walls and floors, or null if it isn't in sight. */
	static TileObject findAny(Client client, WorldPoint around, int range, int id)
	{
		return findAny(client, around, range, o -> isObject(client, o, id));
	}

	private static TileObject findAny(Client client, WorldPoint around, int range, Predicate<TileObject> matches)
	{
		LocalPoint middle = LocalPoint.fromWorld(client, around);
		if (middle == null)
		{
			return null;
		}
		Tile[][] tiles = client.getTopLevelWorldView().getScene().getTiles()[around.getPlane()];
		TileObject best = null;
		int bestDistance = Integer.MAX_VALUE;
		for (int x = Math.max(0, middle.getSceneX() - range); x <= Math.min(tiles.length - 1, middle.getSceneX() + range); x++)
		{
			for (int y = Math.max(0, middle.getSceneY() - range); y <= Math.min(tiles[x].length - 1, middle.getSceneY() + range); y++)
			{
				int distance = Math.max(Math.abs(x - middle.getSceneX()), Math.abs(y - middle.getSceneY()));
				Tile tile = tiles[x][y];
				if (tile == null || distance >= bestDistance)
				{
					continue;
				}
				List<TileObject> here = new ArrayList<>(Arrays.asList(tile.getGameObjects()));
				here.add(tile.getWallObject());
				here.add(tile.getDecorativeObject());
				here.add(tile.getGroundObject());
				for (TileObject object : here)
				{
					if (matches.test(object))
					{
						best = object;
						bestDistance = distance;
					}
				}
			}
		}
		return best;
	}

	/** Whether someone is this person, or looks like them for now. */
	static boolean isNpc(NPC npc, int id)
	{
		NPCComposition now = npc == null ? null : npc.getTransformedComposition();
		return npc != null && (npc.getId() == id || (now != null && now.getId() == id));
	}

	/** The gangplank closest to a tile on the same floor, or null if there's none around. */
	static TileObject findGangplank(Client client, WorldPoint around, int range)
	{
		return findAny(client, around, range, o ->
		{
			ObjectComposition shape = o == null ? null : client.getObjectDefinition(o.getId());
			return shape != null && "Gangplank".equalsIgnoreCase(shape.getName());
		});
	}

	/** @param near only count one around here, upstairs or on deck too, or null for anywhere in sight */
	static NPC findNpc(Client client, int id, WorldPoint near)
	{
		return findNpc(client, n -> isNpc(n, id), near);
	}

	/**
	 * Who to pay at a patch. Some have several IDs, and the listed one isn't always who's standing there, so then it's the closest
	 * person who takes payments.
	 */
	static NPC findGardener(Client client, int id, WorldPoint patch)
	{
		NPC listed = findNpc(client, id, null);
		if (listed != null)
		{
			return listed;
		}
		NPC best = null;
		for (NPC npc : client.getTopLevelWorldView().npcs())
		{
			if (npc != null && npc.getWorldLocation().distanceTo(patch) <= GARDENER_TILES && isPaid(npc)
				&& (best == null || npc.getWorldLocation().distanceTo(patch) < best.getWorldLocation().distanceTo(patch)))
			{
				best = npc;
			}
		}
		return best;
	}

	/** Whoever by a patch looks after crops, and sells plant cure too. */
	static NPC findFarmer(Client client, WorldPoint patch)
	{
		return findGardener(client, -1, patch);
	}

	private static boolean isPaid(NPC npc)
	{
		NPCComposition now = npc.getTransformedComposition();
		String[] actions = now == null ? null : now.getActions();
		return actions != null && Arrays.stream(actions).anyMatch(a -> a != null && (a.equals("Pay") || a.startsWith("Pay (")));
	}

	/** Whoever to click for a jump, around where it leaves from. */
	static NPC findNpc(Client client, Hop hop)
	{
		return findNpc(client, n -> isWith(n, hop), hop.from);
	}

	static boolean isWith(NPC npc, Hop hop)
	{
		return npc != null && (isNpc(npc, hop.id) || hop.isWith(npc.getName()));
	}

	private static NPC findNpc(Client client, Predicate<NPC> matches, WorldPoint near)
	{
		for (NPC npc : client.getTopLevelWorldView().npcs())
		{
			if (npc == null || (near != null && npc.getWorldLocation().distanceTo2D(near) > PERSON_TILES))
			{
				continue;
			}
			if (matches.test(npc))
			{
				return npc;
			}
		}
		return null;
	}

	/** The shipwright at a dock, or null if they aren't in sight. The one at the Pandemonium is still learning. */
	static NPC findShipwright(Client client, WorldPoint dock)
	{
		return findNamed(client, dock, n -> n.startsWith("Shipwright ") || n.equals("Junior Jim"));
	}

	/** The closest person to a tile whose name fits, or null if they aren't in sight. */
	static NPC findNamed(Client client, WorldPoint around, Predicate<String> fits)
	{
		NPC best = null;
		for (NPC npc : client.getTopLevelWorldView().npcs())
		{
			String name = npc == null ? null : npc.getName();
			if (name != null && fits.test(name) && npc.getWorldLocation().distanceTo(around) <= PORT_TILES
				&& (best == null || npc.getWorldLocation().distanceTo(around) < best.getWorldLocation().distanceTo(around)))
			{
				best = npc;
			}
		}
		return best;
	}

	/** Every matching object around a tile. */
	static List<GameObject> around(Client client, WorldPoint around, int range, Predicate<GameObject> matches)
	{
		LocalPoint middle = LocalPoint.fromWorld(client, around);
		List<GameObject> found = new ArrayList<>();
		if (middle == null)
		{
			return found;
		}
		Tile[][] tiles = client.getTopLevelWorldView().getScene().getTiles()[around.getPlane()];
		for (int x = Math.max(0, middle.getSceneX() - range); x <= Math.min(tiles.length - 1, middle.getSceneX() + range); x++)
		{
			for (int y = Math.max(0, middle.getSceneY() - range); y <= Math.min(tiles[x].length - 1, middle.getSceneY() + range); y++)
			{
				for (GameObject object : tiles[x][y] == null ? new GameObject[0] : tiles[x][y].getGameObjects())
				{
					// Bigger things are on several tiles.
					if (object != null && matches.test(object) && !found.contains(object))
					{
						found.add(object);
					}
				}
			}
		}
		return found;
	}

	/** The closest matching object around a tile, or null if there's none in sight. */
	static GameObject find(Client client, WorldPoint around, int range, Predicate<GameObject> matches)
	{
		LocalPoint middle = LocalPoint.fromWorld(client, around);
		if (middle == null)
		{
			return null;
		}
		Tile[][] tiles = client.getTopLevelWorldView().getScene().getTiles()[around.getPlane()];
		GameObject best = null;
		int bestDistance = Integer.MAX_VALUE;
		for (int x = Math.max(0, middle.getSceneX() - range); x <= Math.min(tiles.length - 1, middle.getSceneX() + range); x++)
		{
			for (int y = Math.max(0, middle.getSceneY() - range); y <= Math.min(tiles[x].length - 1, middle.getSceneY() + range); y++)
			{
				if (tiles[x][y] == null)
				{
					continue;
				}
				int distance = Math.max(Math.abs(x - middle.getSceneX()), Math.abs(y - middle.getSceneY()));
				for (GameObject object : tiles[x][y].getGameObjects())
				{
					if (object != null && distance < bestDistance && matches.test(object))
					{
						best = object;
						bestDistance = distance;
					}
				}
			}
		}
		return best;
	}
}
