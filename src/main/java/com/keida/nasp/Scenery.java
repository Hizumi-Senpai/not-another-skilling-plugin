package com.keida.nasp;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;

/** Finds things in the part of the world that's loaded. */
final class Scenery
{
	private Scenery()
	{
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

	/** Every matching object around a tile. */
	static List<GameObject> around(Client client, WorldPoint around, int range, Predicate<GameObject> matches)
	{
		LocalPoint middle = LocalPoint.fromWorld(client, around);
		List<GameObject> found = new ArrayList<>();
		Tile[][] tiles = middle == null ? new Tile[0][] : client.getTopLevelWorldView().getScene().getTiles()[around.getPlane()];
		for (int x = middle == null ? 0 : Math.max(0, middle.getSceneX() - range); x < tiles.length && x <= middle.getSceneX() + range; x++)
		{
			for (int y = Math.max(0, middle.getSceneY() - range); y < tiles[x].length && y <= middle.getSceneY() + range; y++)
			{
				for (GameObject object : tiles[x][y] == null ? new GameObject[0] : tiles[x][y].getGameObjects())
				{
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
