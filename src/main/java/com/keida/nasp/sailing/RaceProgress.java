package com.keida.nasp.sailing;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.function.Predicate;

/** How far along a Barracuda Trial is, and what comes next. Anything that was missed is still next until it's done. */
public final class RaceProgress
{
	/** How far to plan ahead. */
	private static final int CRATES = 3;
	private static final int GOALS = 4;
	/** Close enough to have come out of a portal. */
	private static final int OUT = 10;

	/** Something to go to, with the tiles that are good to pass on the way there. */
	public static final class Goal
	{
		private final RaceSpot spot;
		private final List<RaceSpot> hints;

		Goal(RaceSpot spot, List<RaceSpot> hints)
		{
			this.spot = spot;
			this.hints = hints;
		}

		public RaceSpot getSpot()
		{
			return spot;
		}

		public List<RaceSpot> getHints()
		{
			return hints;
		}

		/** Spots are only made once, so the same one is the same place on the same lap. */
		@Override
		public boolean equals(Object other)
		{
			return other instanceof Goal && ((Goal) other).spot == spot;
		}

		@Override
		public int hashCode()
		{
			return spot.hashCode();
		}
	}

	private final List<RaceSpot> route;
	private final BitSet done = new BitSet();

	public RaceProgress(List<RaceSpot> route)
	{
		this.route = route;
	}

	public boolean isStarted()
	{
		return !done.isEmpty();
	}

	public void restart()
	{
		done.clear();
	}

	/** Marks the first one left of a kind as done, and what only helped to get there. */
	public void finish(Predicate<RaceSpot> which)
	{
		for (int i = done.nextClearBit(0); i < route.size(); i = done.nextClearBit(i + 1))
		{
			if (which.test(route.get(i)))
			{
				finish(i);
				return;
			}
		}
	}

	private void finish(int index)
	{
		done.set(index);
		for (int i = index - 1; i >= 0 && route.get(i).isHelper(); i--)
		{
			done.set(i);
		}
	}

	/** Marks every crate that's gone as done. */
	public void collect(Predicate<RaceSpot> gone)
	{
		for (int i = done.nextClearBit(0); i < route.size(); i = done.nextClearBit(i + 1))
		{
			if (route.get(i).getKind() == RaceSpot.CRATE && gone.test(route.get(i)))
			{
				finish(i);
			}
		}
	}

	/** Ticks off gusts that are behind the boat and the portal it came out of. @param x and y where the boat is */
	public void pass(int x, int y)
	{
		for (int i = done.nextClearBit(0); i < route.size() && route.get(i).isHelper(); i = done.nextClearBit(i + 1))
		{
			RaceSpot spot = route.get(i);
			RaceSpot after = i + 1 < route.size() ? route.get(i + 1) : null;
			boolean behind = spot.getKind() == RaceSpot.GUST && after != null && after.distanceTo(x, y) < after.distanceTo(spot.getX(), spot.getY());
			if (behind || (spot.getKind() == RaceSpot.EXIT && spot.distanceTo(x, y) <= OUT))
			{
				finish(i);
			}
		}
	}

	/** What to plan the line through, up to the next portal. Nothing while the boat is on its way through one. */
	public List<Goal> ahead()
	{
		List<Goal> goals = new ArrayList<>();
		List<RaceSpot> hints = new ArrayList<>();
		int crates = 0;
		int stops = 0;
		for (int i = done.nextClearBit(0); i < route.size() && crates < CRATES && stops < GOALS; i = done.nextClearBit(i + 1))
		{
			RaceSpot spot = route.get(i);
			if (spot.getKind() == RaceSpot.EXIT)
			{
				return goals;
			}
			if (spot.getKind() == RaceSpot.HINT)
			{
				hints.add(spot);
				continue;
			}
			goals.add(new Goal(spot, hints));
			hints = new ArrayList<>();
			crates += spot.getKind() == RaceSpot.CRATE ? 1 : 0;
			stops += spot.isHelper() ? 0 : 1;
			if (spot.getKind() == RaceSpot.PORTAL)
			{
				return goals;
			}
		}
		return goals;
	}
}
