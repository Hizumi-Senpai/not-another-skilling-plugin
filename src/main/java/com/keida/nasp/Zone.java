package com.keida.nasp;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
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

	private final WorldPoint middle;
	/** Corners in order, in tiles from the centre of the middle tile. */
	private final List<double[]> corners;

	private Zone(WorldPoint middle, List<double[]> corners)
	{
		this.middle = middle;
		this.corners = corners;
	}

	/** Everything within some tiles of a spot, counted the way the game does. */
	static Zone around(WorldPoint middle, double tiles)
	{
		double r = tiles + 0.5;
		return new Zone(middle, List.of(new double[]{-r, -r}, new double[]{r, -r}, new double[]{r, r}, new double[]{-r, r}));
	}

	/** The area marked off by these. @param middle anywhere near them */
	static Zone marked(WorldPoint middle, Collection<WorldPoint> marks)
	{
		List<double[]> points = new ArrayList<>();
		marks.forEach(m -> points.add(new double[]{m.getX() - middle.getX(), m.getY() - middle.getY()}));
		points.sort(Comparator.<double[]>comparingDouble(p -> p[0]).thenComparingDouble(p -> p[1]));
		List<double[]> hull = new ArrayList<>(half(points));
		List<double[]> back = new ArrayList<>(points);
		Collections.reverse(back);
		hull.addAll(half(back));
		return new Zone(middle, hull);
	}

	/** One side of the outline around sorted points, without its last one. */
	private static List<double[]> half(List<double[]> points)
	{
		List<double[]> side = new ArrayList<>();
		for (double[] p : points)
		{
			while (side.size() >= 2 && turn(side.get(side.size() - 2), side.get(side.size() - 1), p) <= 0)
			{
				side.remove(side.size() - 1);
			}
			side.add(p);
		}
		side.remove(side.size() - 1);
		return side;
	}

	private static double turn(double[] a, double[] b, double[] c)
	{
		return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
	}

	boolean contains(WorldPoint tile)
	{
		double x = tile.getX() - middle.getX();
		double y = tile.getY() - middle.getY();
		boolean inside = false;
		for (int i = 0, j = corners.size() - 1; i < corners.size(); j = i++)
		{
			double[] a = corners.get(i);
			double[] b = corners.get(j);
			if ((a[1] > y) != (b[1] > y) && x < (b[0] - a[0]) * (y - a[1]) / (b[1] - a[1]) + a[0])
			{
				inside = !inside;
			}
		}
		return inside;
	}

	/** Draws the outline a tile at a time, so the part that's in view shows even when some of it isn't. */
	void draw(Client client, Graphics2D graphics, Color color)
	{
		LocalPoint start = LocalPoint.fromWorld(client, middle);
		if (start == null)
		{
			return;
		}
		graphics.setColor(color);
		graphics.setStroke(new BasicStroke(WIDTH));
		for (int i = 0; i < corners.size(); i++)
		{
			double[] a = corners.get(i);
			double[] b = corners.get((i + 1) % corners.size());
			int steps = (int) Math.ceil(Math.hypot(b[0] - a[0], b[1] - a[1]));
			Point last = null;
			for (int s = 0; s <= steps; s++)
			{
				double part = s / (double) steps;
				Point next = Perspective.localToCanvas(client, start.dx((int) (TILE * (a[0] + (b[0] - a[0]) * part)))
					.dy((int) (TILE * (a[1] + (b[1] - a[1]) * part))), 0);
				if (last != null && next != null)
				{
					graphics.drawLine(last.getX(), last.getY(), next.getX(), next.getY());
				}
				last = next;
			}
		}
	}
}
