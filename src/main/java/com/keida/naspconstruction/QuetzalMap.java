package com.keida.naspconstruction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds a landing site's icon on the quetzal map. Quest Helper (BSD 2-Clause) knows the model of seven of them.
 * Those are used to work out how the map lines up with the world, which places the rest.
 */
final class QuetzalMap
{
	static final class Icon
	{
		final int model;
		final String name;
		final int x;
		final int y;

		/** @param x the middle of the icon on screen */
		Icon(int model, String name, int x, int y)
		{
			this.model = model;
			this.name = name;
			this.x = x;
			this.y = y;
		}
	}

	private static final Map<String, int[]> WORLD = new HashMap<>();
	private static final Map<String, Integer> MODELS = new HashMap<>();
	/** How far off, in pixels, a known icon may be before the map is considered not to scale. */
	private static final double TOLERANCE = 14;

	static
	{
		// Landing tiles from Shortest Path's data.
		WORLD.put("Aldarin", new int[]{1389, 2901});
		WORLD.put("Auburnvale", new int[]{1411, 3361});
		WORLD.put("Civitas illa Fortis", new int[]{1697, 3140});
		WORLD.put("Hunter Guild", new int[]{1585, 3053});
		WORLD.put("Quetzacalli Gorge", new int[]{1510, 3222});
		WORLD.put("Sunset Coast", new int[]{1548, 2995});
		WORLD.put("Tal Teklan", new int[]{1226, 3091});
		WORLD.put("The Teomat", new int[]{1437, 3171});
		WORLD.put("Fortis Colosseum", new int[]{1779, 3111});
		WORLD.put("Kastori", new int[]{1344, 3022});
		WORLD.put("Outer Fortis", new int[]{1700, 3037});
		WORLD.put("Colossal Wyrm Remains", new int[]{1670, 2933});
		WORLD.put("Cam Torum", new int[]{1446, 3108});
		WORLD.put("Salvager Overlook", new int[]{1613, 3300});

		MODELS.put("Civitas illa Fortis", 51208);
		MODELS.put("The Teomat", 51205);
		MODELS.put("Sunset Coast", 51187);
		MODELS.put("Hunter Guild", 51185);
		MODELS.put("Aldarin", 54547);
		MODELS.put("Quetzacalli Gorge", 54539);
		MODELS.put("Tal Teklan", 56665);
	}

	private QuetzalMap()
	{
	}

	/** @return the icon's place in the list, or -1 if it can't be told for sure */
	static int find(List<Icon> icons, String stop)
	{
		Integer model = MODELS.get(stop);
		for (int i = 0; i < icons.size(); i++)
		{
			Icon icon = icons.get(i);
			if ((model != null && icon.model == model) || (icon.name != null && icon.name.contains(stop)))
			{
				return i;
			}
		}
		int[] target = WORLD.get(stop);
		return target == null ? -1 : byPosition(icons, target);
	}

	private static int byPosition(List<Icon> icons, int[] target)
	{
		List<double[]> xs = new ArrayList<>();
		List<double[]> ys = new ArrayList<>();
		for (Map.Entry<String, Integer> known : MODELS.entrySet())
		{
			int[] world = WORLD.get(known.getKey());
			icons.stream().filter(i -> i.model == known.getValue()).findFirst().ifPresent(icon ->
			{
				xs.add(new double[]{world[0], icon.x});
				ys.add(new double[]{world[1], icon.y});
			});
		}
		double[] acrossFit = fit(xs);
		double[] downFit = fit(ys);
		if (acrossFit == null || downFit == null)
		{
			return -1;
		}
		double x = acrossFit[0] * target[0] + acrossFit[1];
		double y = downFit[0] * target[1] + downFit[1];

		int best = -1;
		double bestDistance = Double.MAX_VALUE;
		double nextDistance = Double.MAX_VALUE;
		for (int i = 0; i < icons.size(); i++)
		{
			Icon icon = icons.get(i);
			if (MODELS.containsValue(icon.model))
			{
				continue;
			}
			double distance = Math.hypot(icon.x - x, icon.y - y);
			if (distance < bestDistance)
			{
				nextDistance = bestDistance;
				bestDistance = distance;
				best = i;
			}
			else
			{
				nextDistance = Math.min(nextDistance, distance);
			}
		}
		// Better to point at nothing than at the wrong place.
		return bestDistance <= 2 * TOLERANCE && bestDistance * 2 < nextDistance ? best : -1;
	}

	/** The straight line through these points, or null if they don't lie on one. */
	private static double[] fit(List<double[]> points)
	{
		int n = points.size();
		if (n < 3)
		{
			return null;
		}
		double meanX = points.stream().mapToDouble(p -> p[0]).average().orElse(0);
		double meanY = points.stream().mapToDouble(p -> p[1]).average().orElse(0);
		double top = 0;
		double bottom = 0;
		for (double[] p : points)
		{
			top += (p[0] - meanX) * (p[1] - meanY);
			bottom += (p[0] - meanX) * (p[0] - meanX);
		}
		if (bottom == 0)
		{
			return null;
		}
		double slope = top / bottom;
		double start = meanY - slope * meanX;
		boolean straight = points.stream().allMatch(p -> Math.abs(slope * p[0] + start - p[1]) <= TOLERANCE);
		return straight ? new double[]{slope, start} : null;
	}
}
