package com.keida.naspsailing.sailing;

import com.keida.naspsailing.sailing.RaceProgress.Goal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Finds a line for a boat through a few goals in order: around what's in the way, over rapids that speed it up, and without
 * sharp turns. What everything costs is from the Barracuda Trials Pathfinder plugin.
 */
public final class RaceSearch
{
	/** Directions a boat can face, 15 degrees apart, counted from east towards north. */
	public static final int HEADINGS = 24;
	private static final int[] DX = {1, 1, 0, -1, -1, -1, 0, 1};
	private static final int[] DY = {0, 1, 1, 1, 0, -1, -1, -1};
	/** Which of the eight ways to the next tile each heading comes down to. */
	private static final int[] WAY = {0, 0, 1, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4, 4, 5, 5, 5, 6, 6, 6, 7, 7, 7, 0};
	/** Tiles around the goals that the line can use. */
	private static final int MARGIN = 20;
	/** More than any trial takes. Past this, there's no line. */
	private static final int MOST_STATES = 8_000_000;
	private static final float BLOCKED = 100;
	private static final float NEARBY = 3;
	/** What it costs to go by something so close that the side of a skiff would touch it, and how many tiles that is. */
	private static final float TIGHT = 8;
	private static final int SIDE = 2;
	private static final float BOOST = -4;
	private static final float HINT = -10;
	private static final float TURN = 2;
	private static final float DIAGONAL = (float) Math.sqrt(2);

	private final BitSet bad;
	private final Set<Integer> boosts;
	private final boolean cutting;

	/**
	 * @param bad tiles to stay off, by key
	 * @param boosts the middles of rapids that are safe to take, by key
	 * @param cutting whether to go for the shortest way, even if the side of the boat would touch something
	 */
	public RaceSearch(BitSet bad, Set<Integer> boosts, boolean cutting)
	{
		this.cutting = cutting;
		this.bad = bad;
		this.boosts = boosts;
	}

	/** One number for a tile. */
	public static int key(int x, int y)
	{
		return x << 12 | y;
	}

	/** @param orientation as the game has it: 2048 to a full turn, from south towards west */
	public static int heading(int orientation)
	{
		return Math.floorMod(Math.round((270 - orientation * 360f / 2048) / (360f / HEADINGS)), HEADINGS);
	}

	private static int headingTo(int[] from, int[] to)
	{
		return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(to[1] - from[1], to[0] - from[0])) / (360.0 / HEADINGS)), HEADINGS);
	}

	/** @return the tiles to sail over as {x, y}, starting with the boat's own, or nothing if there's no way */
	public List<int[]> find(int x, int y, int heading, List<Goal> goals)
	{
		List<int[]> line = new ArrayList<>();
		line.add(new int[]{x, y});
		int i = 0;
		while (i < goals.size())
		{
			// Gusts carry the boat straight from one to the next, so only the way to the first one is worked out.
			int end = i;
			while (end < goals.size() - 1 && !isGust(goals.get(end)))
			{
				end++;
			}
			int[] from = line.get(line.size() - 1);
			List<int[]> leg = leg(from[0], from[1], heading, goals.subList(i, end + 1));
			if (leg.isEmpty())
			{
				return line.size() > 1 ? line : leg;
			}
			line.addAll(leg.subList(1, leg.size()));
			for (i = end + 1; isGust(goals.get(end)) && i < goals.size() && isGust(goals.get(i)); i++)
			{
				straight(line, goals.get(i).getSpot());
			}
			heading = line.size() < 2 ? heading : headingTo(line.get(line.size() - 2), line.get(line.size() - 1));
		}
		return line;
	}

	private static boolean isGust(Goal goal)
	{
		return goal.getSpot().getKind() == RaceSpot.GUST;
	}

	private static void straight(List<int[]> line, RaceSpot to)
	{
		int[] from = line.get(line.size() - 1);
		int steps = to.distanceTo(from[0], from[1]);
		for (int i = 1; i <= steps; i++)
		{
			line.add(new int[]{from[0] + Math.round((to.getX() - from[0]) * i / (float) steps), from[1] + Math.round((to.getY() - from[1]) * i / (float) steps)});
		}
	}

	private List<int[]> leg(int x, int y, int heading, List<Goal> goals)
	{
		int minX = x;
		int maxX = x;
		int minY = y;
		int maxY = y;
		for (Goal goal : goals)
		{
			minX = Math.min(minX, goal.getSpot().getX());
			maxX = Math.max(maxX, goal.getSpot().getX());
			minY = Math.min(minY, goal.getSpot().getY());
			maxY = Math.max(maxY, goal.getSpot().getY());
		}
		minX -= MARGIN;
		minY -= MARGIN;
		int width = maxX + MARGIN - minX + 1;
		int height = maxY + MARGIN - minY + 1;
		int tiles = width * height;
		if ((long) tiles * HEADINGS * goals.size() > MOST_STATES)
		{
			return List.of();
		}
		float[] costs = costs(minX, minY, width, height);
		// A bit for each goal the tile is on the way to.
		byte[] hints = new byte[tiles];
		for (int g = 0; g < goals.size(); g++)
		{
			for (RaceSpot hint : goals.get(g).getHints())
			{
				int hx = hint.getX() - minX;
				int hy = hint.getY() - minY;
				if (hx >= 0 && hy >= 0 && hx < width && hy < height)
				{
					hints[hy * width + hx] |= 1 << g;
				}
			}
		}

		// A state is a tile, which way the boat faces there, and how many goals it has been to.
		int layer = tiles * HEADINGS;
		int first = passed(goals, 0, x, y);
		if (first == goals.size())
		{
			return List.of(new int[]{x, y});
		}
		float[] best = new float[layer * goals.size()];
		int[] parent = new int[best.length];
		Arrays.fill(best, Float.MAX_VALUE);
		BitSet closed = new BitSet(best.length);
		Heap open = new Heap();
		int start = (((y - minY) * width + x - minX) * HEADINGS) + Math.floorMod(heading, HEADINGS) + first * layer;
		// A boat that isn't going anywhere yet can start off any way.
		for (int h = 0; h < (heading < 0 ? HEADINGS : 1); h++)
		{
			int state = heading < 0 ? start - start % HEADINGS + h : start;
			best[state] = 0;
			parent[state] = -1;
			open.add(0, state);
		}
		while (open.size > 0)
		{
			int state = open.poll();
			if (closed.get(state))
			{
				continue;
			}
			closed.set(state);
			int goal = state / layer;
			int tile = state % layer / HEADINGS;
			int facing = state % HEADINGS;
			for (int turn = -1; turn <= 1; turn++)
			{
				int now = Math.floorMod(facing + turn, HEADINGS);
				int nx = tile % width + DX[WAY[now]];
				int ny = tile / width + DY[WAY[now]];
				if (nx < 0 || ny < 0 || nx >= width || ny >= height)
				{
					continue;
				}
				int next = ny * width + nx;
				int reached = passed(goals, goal, nx + minX, ny + minY);
				float cost = (hints[next] & 1 << goal) != 0 ? HINT : costs[next];
				float total = best[state] + cost * (WAY[now] % 2 == 0 ? 1 : DIAGONAL) + (turn == 0 ? 0 : TURN);
				if (reached == goals.size())
				{
					return trace(parent, state, layer, width, minX, minY, new int[]{nx + minX, ny + minY});
				}
				int to = next * HEADINGS + now + reached * layer;
				if (!closed.get(to) && total < best[to])
				{
					best[to] = total;
					parent[to] = state;
					open.add(total, to);
				}
			}
		}
		return List.of();
	}

	private static int passed(List<Goal> goals, int from, int x, int y)
	{
		int i = from;
		while (i < goals.size() && goals.get(i).getSpot().distanceTo(x, y) <= goals.get(i).getSpot().getReach())
		{
			i++;
		}
		return i;
	}

	private float[] costs(int minX, int minY, int width, int height)
	{
		float[] costs = new float[width * height];
		for (int ty = 0; ty < height; ty++)
		{
			for (int tx = 0; tx < width; tx++)
			{
				int x = tx + minX;
				int y = ty + minY;
				boolean near = bad.get(key(x - 1, y)) || bad.get(key(x + 1, y)) || bad.get(key(x, y - 1)) || bad.get(key(x, y + 1));
				costs[ty * width + tx] = (boosts.contains(key(x, y)) ? BOOST : 1) + (bad.get(key(x, y)) ? BLOCKED : near ? NEARBY + (cutting ? 0 : TIGHT) : !cutting && isTight(x, y) ? TIGHT : 0);
			}
		}
		return costs;
	}

	private boolean isTight(int x, int y)
	{
		for (int i = -SIDE; i <= SIDE; i++)
		{
			if (bad.get(key(x + i, y - SIDE)) || bad.get(key(x + i, y + SIDE)) || bad.get(key(x - SIDE, y + i)) || bad.get(key(x + SIDE, y + i)))
			{
				return true;
			}
		}
		return false;
	}

	private static List<int[]> trace(int[] parent, int last, int layer, int width, int minX, int minY, int[] end)
	{
		List<int[]> line = new ArrayList<>();
		line.add(end);
		for (int state = last; state >= 0; state = parent[state])
		{
			int tile = state % layer / HEADINGS;
			line.add(new int[]{tile % width + minX, tile / width + minY});
		}
		Collections.reverse(line);
		return line;
	}

	/** The cheapest first, without making an object for each. */
	private static final class Heap
	{
		private float[] costs = new float[4096];
		private int[] states = new int[4096];
		private int size;

		private void add(float cost, int state)
		{
			if (size == costs.length)
			{
				costs = Arrays.copyOf(costs, size * 2);
				states = Arrays.copyOf(states, size * 2);
			}
			int i = size++;
			while (i > 0 && costs[(i - 1) / 2] > cost)
			{
				costs[i] = costs[(i - 1) / 2];
				states[i] = states[(i - 1) / 2];
				i = (i - 1) / 2;
			}
			costs[i] = cost;
			states[i] = state;
		}

		private int poll()
		{
			int top = states[0];
			float cost = costs[--size];
			int state = states[size];
			int i = 0;
			for (int child = 1; child < size; child = i * 2 + 1)
			{
				child += child + 1 < size && costs[child + 1] < costs[child] ? 1 : 0;
				if (costs[child] >= cost)
				{
					break;
				}
				costs[i] = costs[child];
				states[i] = states[child];
				i = child;
			}
			costs[i] = cost;
			states[i] = state;
			return top;
		}
	}
}
