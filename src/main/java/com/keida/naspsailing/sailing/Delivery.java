package com.keida.naspsailing.sailing;

/** A courier task the player has taken, and how far along it is. */
public final class Delivery
{
	private final Courier task;
	private final int taken;
	private final int delivered;

	/** @param taken crates fetched so far, including any already handed in */
	public Delivery(Courier task, int taken, int delivered)
	{
		this.task = task;
		this.taken = taken;
		this.delivered = delivered;
	}

	public Courier getTask()
	{
		return task;
	}

	public boolean isFetched()
	{
		return taken >= task.getCrates();
	}

	/** Whether any of its crates have been picked up. */
	public boolean isStarted()
	{
		return taken > 0;
	}

	/** Whether some of its crates are on the boat or in the player's hands. */
	public boolean isAboard()
	{
		return taken > delivered;
	}

	/** Where to go for it next. */
	public Port getNextPort()
	{
		return isFetched() ? task.getTo() : task.getFrom();
	}

	/** Crates still to fetch, or to hand in once they're all fetched. */
	public int getLeft()
	{
		return isFetched() ? task.getCrates() - delivered : task.getCrates() - taken;
	}
}
