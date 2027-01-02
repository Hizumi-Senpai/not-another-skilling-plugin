package com.keida.nasp;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;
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
	/** How close to where a jump comes out counts as having made it. */
	private static final int ROOM = 8;
	private static final int LANDING_TILES = 8;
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

	/** Whether the player is in a house now. It's a copy, so it has to be looked up which part of the map it's a copy of. */
	static boolean isAtHome(Client client)
	{
		return client.getTopLevelWorldView().isInstance() && client.getLocalPlayer() != null && isHouse(WorldPoint.fromLocalInstance(client, client.getLocalPlayer().getLocalLocation()));
	}

	/** How many of these jumps are behind the player, going by where they've landed. @param done how many were before */
	static int countDone(Client client, List<Hop> travel, int done)
	{
		WorldPoint here = client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldLocation();
		for (int i = done; here != null && i < travel.size(); i++)
		{
			WorldPoint to = travel.get(i).to;
			// Some boats land on their own deck.
			if (to != null && (here.distanceTo2D(to) <= LANDING_TILES || (isHouse(to) && isAtHome(client))))
			{
				done = i + 1;
			}
		}
		return done;
	}

	/** What to click in a house for a teleport: the portal by its name, or whatever else in there goes to the same place. */
	static TileObject inHouse(Client client, Hop hop)
	{
		TileObject best = null;
		int bestLength = 0;
		String wanted = hop.label.toLowerCase(Locale.ENGLISH);
		TileObject nexus = null;
		for (Tile[][] plane : client.getTopLevelWorldView().getScene().getTiles())
		{
			for (Tile tile : Arrays.stream(plane).flatMap(Arrays::stream).filter(t -> t != null).toArray(Tile[]::new))
			{
				// Mounted jewellery hangs on the wall.
				for (TileObject object : on(tile))
				{
					String name = nameOf(client, object);
					// Any jewellery box will do, since a better one goes everywhere the others do.
					boolean fits = wanted.contains(name) || hop.isObject(name) || (name.contains("jewellery box") && wanted.contains("jewellery box"));
					// The way out is just called "Portal", and the fullest name wins: West Ardougne has a portal too.
					if (fits && !name.equals("portal") && name.length() > Math.max(4, bestLength))
					{
						best = object;
						bestLength = name.length();
					}
					nexus = name.contains("portal nexus") && wanted.contains(" portal") ? object : nexus;
				}
			}
		}
		return best != null ? best : nexus;
	}

	/** A pool in a house that gives run energy, or null. The first one only restores special attack. */
	static TileObject findPool(Client client)
	{
		return Arrays.stream(client.getTopLevelWorldView().getScene().getTiles()).flatMap(Arrays::stream).flatMap(Arrays::stream).filter(t -> t != null)
			.flatMap(t -> on(t).stream()).filter(o -> nameOf(client, o).matches(".*pool of (revitalisation|rejuvenation)")).findFirst().orElse(null);
	}

	/** Everything in sight on every floor: what it's called, in small letters, and its number. */
	static Set<String> seen(Client client)
	{
		Set<String> seen = new HashSet<>();
		for (Tile[][] floor : client.getTopLevelWorldView().getScene().getTiles())
		{
			for (Tile[] row : floor)
			{
				for (Tile tile : row)
				{
					for (TileObject object : tile == null ? List.<TileObject>of() : on(tile))
					{
						if (object != null && seen.add(Integer.toString(object.getId())))
						{
							seen.add(nameOf(client, object));
						}
					}
				}
			}
		}
		return seen;
	}

	/**
	 * The closest white door with nothing but grass behind it, in the garden with the portal or anywhere else. Any other one asks to
	 * remove the room that's there. Null if the garden is full, and a room for training still goes there if there's no other door.
	 */
	static TileObject findDoor(Client client, Set<Integer> doors, int range, boolean byPortal)
	{
		WorldPoint at = client.getLocalPlayer().getWorldLocation();
		TileObject portal = closest(client, at, range, Scenery::on, o -> o != null && nameOf(client, o).equals("portal"));
		Predicate<TileObject> free = o -> o != null && doors.contains(o.getId()) && sidesOf(o).stream().anyMatch(r -> !isRoom(client, r, o.getPlane(), doors));
		TileObject door = closest(client, at, range, Scenery::on, free.and(o -> portal == null || byPortal == sidesOf(o).contains(roomOf(portal.getLocalLocation(), 0, 0))));
		return door != null || byPortal ? door : closest(client, at, range, Scenery::on, free);
	}

	/** Every room is 8 by 8 tiles. This counts in rooms from the corner of what's in sight. */
	private static List<Integer> roomOf(LocalPoint spot, int right, int up)
	{
		return List.of(spot.getSceneX() / ROOM + right, spot.getSceneY() / ROOM + up);
	}

	/** The two rooms a door is between, by the edge it's closest to. */
	private static List<List<Integer>> sidesOf(TileObject door)
	{
		LocalPoint spot = door.getLocalLocation();
		int x = spot.getSceneX() % ROOM;
		int y = spot.getSceneY() % ROOM;
		int edge = Math.min(Math.min(x, ROOM - 1 - x), Math.min(y, ROOM - 1 - y));
		return List.of(roomOf(spot, 0, 0), edge == x ? roomOf(spot, -1, 0) : edge == ROOM - 1 - x ? roomOf(spot, 1, 0) : edge == y ? roomOf(spot, 0, -1) : roomOf(spot, 0, 1));
	}

	/** Whether there's a room here already. Each has something to build or remove, and the grass in between doesn't. */
	private static boolean isRoom(Client client, List<Integer> room, int floor, Set<Integer> doors)
	{
		Tile[][] tiles = client.getTopLevelWorldView().getScene().getTiles()[floor];
		return IntStream.range(0, ROOM * ROOM).mapToObj(i -> new int[]{room.get(0) * ROOM + i % ROOM, room.get(1) * ROOM + i / ROOM})
			.filter(t -> t[0] >= 0 && t[1] >= 0 && t[0] < tiles.length && t[1] < tiles[t[0]].length && tiles[t[0]][t[1]] != null).flatMap(t -> on(tiles[t[0]][t[1]]).stream())
			.filter(o -> o != null && !doors.contains(o.getId())).map(o -> shapeOf(client, o)).anyMatch(s -> s != null && offers(s.getActions(), a -> a.equals("Build") || a.equals("Remove")));
	}

	/** How many of these there are. What takes up several tiles counts once. @param ids their numbers */
	static int count(Client client, Set<String> ids)
	{
		return (int) Arrays.stream(client.getTopLevelWorldView().getScene().getTiles()).flatMap(Arrays::stream).flatMap(Arrays::stream).filter(Objects::nonNull).flatMap(t -> on(t).stream())
			.filter(o -> o != null && ids.contains(Integer.toString(o.getId()))).map(o -> o.getLocalLocation().getX() + "," + o.getLocalLocation().getY()).distinct().count();
	}

	/** What an object has turned into, or null if it can't or if nothing is showing there. */
	static ObjectComposition turned(Client client, int id)
	{
		ObjectComposition shape = client.getObjectDefinition(id);
		return shape == null || shape.getImpostorIds() == null ? null : shape.getImpostor();
	}

	/** The same, or what it always is if it doesn't turn into anything. */
	private static ObjectComposition shapeOf(Client client, TileObject object)
	{
		ObjectComposition shape = client.getObjectDefinition(object.getId());
		return shape == null || shape.getImpostorIds() == null ? shape : shape.getImpostor();
	}

	/** What it's called now, in small letters, or nothing. */
	private static String nameOf(Client client, TileObject object)
	{
		ObjectComposition shape = object == null ? null : shapeOf(client, object);
		return shape == null || shape.getName() == null ? "" : shape.getName().toLowerCase(Locale.ENGLISH);
	}

	private static List<TileObject> on(Tile tile)
	{
		List<TileObject> here = new ArrayList<>(Arrays.asList(tile.getGameObjects()));
		here.add(tile.getWallObject());
		here.add(tile.getDecorativeObject());
		here.add(tile.getGroundObject());
		return here;
	}

	/** What to click for a jump. Shortest Path only knows one ID for each, so if that isn't there it's found by its name. */
	static TileObject findFor(Client client, Hop hop, int range)
	{
		TileObject known = findAny(client, hop.from, range, hop.id);
		// A door by the same name is another door.
		return known != null || hop.isShort() ? known : findAny(client, hop.from, range, o -> hop.isObject(nameOf(client, o)));
	}

	/** The closest of these, hanging on a wall or not. */
	static TileObject findAny(Client client, WorldPoint around, int range, Set<Integer> ids)
	{
		return findAny(client, around, range, o -> ids.contains(o.getId()));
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
					if (tile != null)
					{
						collect(tile, matches, found);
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
		ObjectComposition now = turned(client, object.getId());
		return now != null && now.getId() == id;
	}

	/** Something to click by its ID, also doors and other things on walls and floors, or null if it isn't in sight. */
	static TileObject findAny(Client client, WorldPoint around, int range, int id)
	{
		return findAny(client, around, range, o -> isObject(client, o, id));
	}

	private static TileObject findAny(Client client, WorldPoint around, int range, Predicate<TileObject> matches)
	{
		return closest(client, around, range, Scenery::on, matches);
	}

	private static <T> T closest(Client client, WorldPoint around, int range, Function<Tile, List<T>> on, Predicate<? super T> matches)
	{
		int[] least = {Integer.MAX_VALUE};
		List<T> best = new ArrayList<>();
		scan(client, around, range, (tile, distance) ->
		{
			for (T object : distance >= least[0] ? List.<T>of() : on.apply(tile))
			{
				if (object != null && matches.test(object))
				{
					best.clear();
					best.add(object);
					least[0] = distance;
					return;
				}
			}
		});
		return best.isEmpty() ? null : best.get(0);
	}

	/** Goes over every tile around another one, with how far away it is. */
	private static void scan(Client client, WorldPoint around, int range, ObjIntConsumer<Tile> each)
	{
		LocalPoint middle = LocalPoint.fromWorld(client, around);
		if (middle == null)
		{
			return;
		}
		Tile[][] tiles = client.getTopLevelWorldView().getScene().getTiles()[around.getPlane()];
		for (int x = Math.max(0, middle.getSceneX() - range); x <= Math.min(tiles.length - 1, middle.getSceneX() + range); x++)
		{
			for (int y = Math.max(0, middle.getSceneY() - range); y <= Math.min(tiles[x].length - 1, middle.getSceneY() + range); y++)
			{
				if (tiles[x][y] != null)
				{
					each.accept(tiles[x][y], Math.max(Math.abs(x - middle.getSceneX()), Math.abs(y - middle.getSceneY())));
				}
			}
		}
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
		return listed != null ? listed : closest(client, patch, GARDENER_TILES, Scenery::isPaid);
	}

	/** The closest person who fits. */
	private static NPC closest(Client client, WorldPoint around, int range, Predicate<NPC> matches)
	{
		NPC best = null;
		for (NPC npc : client.getTopLevelWorldView().npcs())
		{
			int distance = npc == null ? Integer.MAX_VALUE : npc.getWorldLocation().distanceTo(around);
			if (distance <= range && (best == null || distance < best.getWorldLocation().distanceTo(around)) && matches.test(npc))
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
		return offers(npc, a -> a.equals("Pay") || a.startsWith("Pay ("));
	}

	private static boolean offers(NPC npc, Predicate<String> action)
	{
		NPCComposition now = npc.getTransformedComposition();
		return now != null && offers(now.getActions(), action);
	}

	private static boolean offers(String[] actions, Predicate<String> action)
	{
		return actions != null && Arrays.stream(actions).anyMatch(a -> a != null && action.test(a));
	}

	/** Who opens the bank or the Exchange, whichever this right-click option does. */
	static NPC findTeller(Client client, WorldPoint bank, int range, String action)
	{
		return closest(client, bank, range, n -> offers(n, action::equals));
	}

	/** A booth or a chest, for a bank without bankers. */
	static TileObject findBank(Client client, WorldPoint bank, int range)
	{
		return findAny(client, bank, range, o ->
		{
			ObjectComposition shape = shapeOf(client, o);
			return shape != null && offers(shape.getActions(), a -> a.equals("Bank") || a.equals("Use") && nameOf(client, o).startsWith("bank"));
		});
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

	static NPC findNpc(Client client, Predicate<NPC> matches, WorldPoint near)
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
		return closest(client, dock, PORT_TILES, Scenery::isShipwright);
	}

	static boolean isShipwright(NPC person)
	{
		return person.getName() != null && (person.getName().startsWith("Shipwright ") || person.getName().equals("Junior Jim"));
	}

	/** The closest person to a tile whose name fits, or null if they aren't in sight. */
	static NPC findNamed(Client client, WorldPoint around, Predicate<String> fits)
	{
		return closest(client, around, PORT_TILES, n -> n.getName() != null && fits.test(n.getName()));
	}

	/** Every matching object around a tile. */
	static List<GameObject> around(Client client, WorldPoint around, int range, Predicate<GameObject> matches)
	{
		List<GameObject> found = new ArrayList<>();
		scan(client, around, range, (tile, distance) -> collect(tile, matches, found));
		return found;
	}

	private static void collect(Tile tile, Predicate<GameObject> matches, List<GameObject> found)
	{
		for (GameObject object : tile.getGameObjects())
		{
			// Bigger things are on several tiles.
			if (object != null && matches.test(object) && !found.contains(object))
			{
				found.add(object);
			}
		}
	}

	/** The closest matching object around a tile, or null if there's none in sight. */
	static GameObject find(Client client, WorldPoint around, int range, Predicate<GameObject> matches)
	{
		return closest(client, around, range, tile -> Arrays.asList(tile.getGameObjects()), matches);
	}
}
