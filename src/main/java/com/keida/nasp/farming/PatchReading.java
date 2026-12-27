package com.keida.nasp.farming;

import com.keida.nasp.core.Growing;
import com.keida.nasp.core.Option;

/** What a patch looked like the last time the player was near it, brought forward to now. */
public final class PatchReading
{
	public enum State
	{
		UNSEEN("not seen yet"),
		EMPTY("empty"),
		GROWING("growing"),
		READY("ready to check"),
		CHECKED("ready to clear"),
		/** A bird house without seeds. */
		BUILT("needs seeds"),
		DISEASED("diseased"),
		DEAD("dead");

		private final String label;

		State(String label)
		{
			this.label = label;
		}

		public String getLabel()
		{
			return label;
		}
	}

	static final PatchReading UNSEEN = new PatchReading(State.UNSEEN, null, 0);

	private final State state;
	private final Option crop;
	private final long minutesLeft;
	private final int fruit;

	PatchReading(State state, Option crop, long minutesLeft)
	{
		this(state, crop, minutesLeft, 0);
	}

	PatchReading(State state, Option crop, long minutesLeft, int fruit)
	{
		this.state = state;
		this.crop = crop;
		this.minutesLeft = minutesLeft;
		this.fruit = fruit;
	}

	/** Something that isn't a crop, such as a bird house. */
	public static PatchReading of(State state, long minutesLeft)
	{
		return new PatchReading(state, null, minutesLeft);
	}

	public State getState()
	{
		return state;
	}

	public Option getCrop()
	{
		return crop;
	}

	public long getMinutesLeft()
	{
		return minutesLeft;
	}

	/** How much fruit was on the tree when the player last saw it, or 1 for a celastrus that still has bark. */
	public int getFruit()
	{
		return fruit;
	}

	/** Whether there's something to do here. */
	public boolean isDue()
	{
		return state != State.GROWING;
	}

	/** What the planner can count on from this patch, or null if nothing. */
	public Growing toGrowing()
	{
		boolean alive = state == State.GROWING || state == State.READY;
		return alive && crop != null ? new Growing(crop, minutesLeft) : null;
	}
}
