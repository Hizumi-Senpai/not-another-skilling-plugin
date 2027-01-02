package com.keida.naspsailing;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;

/** An area on the water that the boat has to be in, drawn as an outline. */
final class Zone
{
	private static final int TILE = 128;
	private static final float WIDTH = 2;

	private final int west;
	private final int south;
	private final int east;
	private final int north;

	/** The furthest tiles in each direction, all of them inside. */
	Zone(int west, int south, int east, int north)
	{
		this.west = west;
		this.south = south;
		this.east = east;
		this.north = north;
	}

	/** Everything within some tiles of a spot, counted the way the game does. */
	static Zone around(WorldPoint middle, int tiles)
	{
		return new Zone(middle.getX() - tiles, middle.getY() - tiles, middle.getX() + tiles, middle.getY() + tiles);
	}

	/** How many tiles there are still to go, or 0 inside. */
	int tilesTo(WorldPoint from)
	{
		return Math.max(0, Math.max(Math.max(west - from.getX(), from.getX() - east), Math.max(south - from.getY(), from.getY() - north)));
	}

	boolean contains(WorldPoint tile)
	{
		return tilesTo(tile) == 0;
	}

	/** Draws the outline a tile at a time, so the part that's in view shows even when some of it isn't. */
	void draw(Client client, Graphics2D graphics, Color color)
	{
		graphics.setColor(color);
		graphics.setStroke(new BasicStroke(WIDTH));
		int wide = east - west + 1;
		int high = north - south + 1;
		for (int x = 0; x < wide; x++)
		{
			line(client, graphics, west + x, south, 1, 0);
			line(client, graphics, west + x, north + 1, 1, 0);
		}
		for (int y = 0; y < high; y++)
		{
			line(client, graphics, west, south + y, 0, 1);
			line(client, graphics, east + 1, south + y, 0, 1);
		}
	}

	/** One tile's worth, starting at the south-west corner of a tile. */
	private static void line(Client client, Graphics2D graphics, int x, int y, int east, int north)
	{
		LocalPoint tile = LocalPoint.fromWorld(client, new WorldPoint(x, y, 0));
		if (tile == null)
		{
			return;
		}
		LocalPoint corner = tile.dx(-TILE / 2).dy(-TILE / 2);
		Point from = Perspective.localToCanvas(client, corner, 0);
		Point to = Perspective.localToCanvas(client, corner.dx(east * TILE).dy(north * TILE), 0);
		if (from != null && to != null)
		{
			graphics.drawLine(from.getX(), from.getY(), to.getX(), to.getY());
		}
	}
}
