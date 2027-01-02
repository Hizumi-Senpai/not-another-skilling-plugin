package com.keida.naspsailing.sailing;

/** One bounty from a port's notice board: animals to hunt for something they drop. */
public final class Bounty
{
	private final int row;
	private final int id;
	private final String name;
	private final int level;
	private final Port port;
	private final int amount;
	private final int alive;
	private final int dead;
	private final int xp;

	/** @param amount how many to bring @param alive and dead: the animal's number before and after */
	public Bounty(int row, int id, String name, int level, Port port, int amount, int alive, int dead, int xp)
	{
		this.row = row;
		this.id = id;
		this.name = name;
		this.level = level;
		this.port = port;
		this.amount = amount;
		this.alive = alive;
		this.dead = dead;
		this.xp = xp;
	}

	public int getRow()
	{
		return row;
	}

	public int getId()
	{
		return id;
	}

	public String getName()
	{
		return name;
	}

	public int getLevel()
	{
		return level;
	}

	public Port getPort()
	{
		return port;
	}

	public int getAmount()
	{
		return amount;
	}

	public int getAlive()
	{
		return alive;
	}

	public int getDead()
	{
		return dead;
	}

	public int getXp()
	{
		return xp;
	}
}
