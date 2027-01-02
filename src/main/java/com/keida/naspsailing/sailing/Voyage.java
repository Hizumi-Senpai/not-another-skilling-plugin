package com.keida.naspsailing.sailing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.ToDoubleBiFunction;
import net.runelite.api.Experience;

/** The road to a goal level: what to do from which level, and how long it takes. */
public final class Voyage
{
	/** One stretch of doing the same thing. */
	public static final class Leg
	{
		private final Method method;
		private final int from;
		private int to;
		private double hours;

		private Leg(Method method, int from)
		{
			this.method = method;
			this.from = from;
		}

		public Method getMethod()
		{
			return method;
		}

		public int getFrom()
		{
			return from;
		}

		public int getTo()
		{
			return to;
		}

		public double getHours()
		{
			return hours;
		}
	}

	/** What a charting spot gives on average, with finishing seas counted in. An estimate. */
	private static final int CHART_XP = 70;

	private final List<Leg> legs = new ArrayList<>();
	private double hours;
	private boolean reached = true;

	/**
	 * @param methods what the player is happy to do
	 * @param usual XP an hour most people get from a method at a level, or 0 if it can't be done. Decides what to do.
	 * @param rate what this player gets. Decides how long it takes.
	 * @param charts what's left to chart, since there's only so much of it
	 */
	public Voyage(double xp, int goal, Collection<Method> methods, ToDoubleBiFunction<Method, Integer> usual,
		ToDoubleBiFunction<Method, Integer> rate, Collection<Chart> charts)
	{
		double charted = 0;
		for (int level = Experience.getLevelForXp((int) xp); level < goal; level++)
		{
			int now = level;
			double left = Experience.getXpForLevel(level + 1) - Math.max(xp, Experience.getXpForLevel(level));
			while (left > 0)
			{
				double chartsLeft = charts.stream().filter(c -> c.isOpen(now)).count() * (double) CHART_XP - charted;
				Method best = best(methods, usual, level, chartsLeft >= 1);
				if (best == null)
				{
					reached = false;
					return;
				}
				double some = best == Method.CHARTING ? Math.min(left, chartsLeft) : left;
				charted += best == Method.CHARTING ? some : 0;
				double time = some / rate.applyAsDouble(best, level);
				hours += time;
				left -= some;
				Leg leg = legs.isEmpty() ? null : legs.get(legs.size() - 1);
				if (leg == null || leg.method != best)
				{
					leg = new Leg(best, level);
					legs.add(leg);
				}
				leg.to = level + 1;
				leg.hours += time;
			}
		}
	}

	/** The fastest thing to do at a level, or null if there's nothing. */
	private static Method best(Collection<Method> methods, ToDoubleBiFunction<Method, Integer> rate, int level, boolean chartsLeft)
	{
		Method best = null;
		double most = 0;
		for (Method method : methods)
		{
			double xp = method == Method.CHARTING && !chartsLeft ? 0 : rate.applyAsDouble(method, level);
			if (xp > most)
			{
				best = method;
				most = xp;
			}
		}
		return best;
	}

	public List<Leg> getLegs()
	{
		return legs;
	}

	public double getHours()
	{
		return hours;
	}

	/** False if nothing the player is happy to do gets there. */
	public boolean isReached()
	{
		return reached;
	}
}
