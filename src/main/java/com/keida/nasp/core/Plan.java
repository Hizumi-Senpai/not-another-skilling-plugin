package com.keida.nasp.core;

import java.util.ArrayList;
import java.util.List;

/** A simulated road from now to the goal. */
public final class Plan
{
	/** One thing put in one slot. */
	public static final class Step
	{
		private final double day;
		private final Slot slot;
		private final Option option;

		Step(double day, Slot slot, Option option)
		{
			this.day = day;
			this.slot = slot;
			this.option = option;
		}

		public double getDay()
		{
			return day;
		}

		public Slot getSlot()
		{
			return slot;
		}

		public Option getOption()
		{
			return option;
		}
	}

	/** The first time the plan switches to something new. */
	public static final class Milestone
	{
		private final double day;
		private final int level;
		private final Option option;

		Milestone(double day, int level, Option option)
		{
			this.day = day;
			this.level = level;
			this.option = option;
		}

		public double getDay()
		{
			return day;
		}

		public int getLevel()
		{
			return level;
		}

		public Option getOption()
		{
			return option;
		}
	}

	final List<Step> steps = new ArrayList<>();
	final List<Milestone> milestones = new ArrayList<>();
	double days;
	long cost;
	boolean reached;

	/** Days from the first run to the goal. */
	public double getDays()
	{
		return days;
	}

	/** What everything planted on the way costs at today's prices. */
	public long getCost()
	{
		return cost;
	}

	/** False if the goal can't be reached with these slots within ten years. */
	public boolean isReached()
	{
		return reached;
	}

	/** Every planting in the first month. */
	public List<Step> getSteps()
	{
		return steps;
	}

	public List<Milestone> getMilestones()
	{
		return milestones;
	}
}
