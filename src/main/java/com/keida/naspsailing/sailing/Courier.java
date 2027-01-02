package com.keida.naspsailing.sailing;

/** One courier task: fetch crates at one port and bring them to another. */
public final class Courier
{
	private final int row;
	private final int id;
	private final String name;
	private final int level;
	private final Port board;
	private final Port from;
	private final Port to;
	private final int crates;
	private final int xp;
	/** What one of its crates is in the inventory. */
	private final int item;

	/**
	 * @param row the game's table row for it, which is what a notice board lists
	 * @param id what the game stores in a task slot
	 * @param board where it's offered
	 */
	public Courier(int row, int id, String name, int level, Port board, Port from, Port to, int crates, int xp, int item)
	{
		this.row = row;
		this.id = id;
		this.name = name;
		this.level = level;
		this.board = board;
		this.from = from;
		this.to = to;
		this.crates = crates;
		this.xp = xp;
		this.item = item;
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

	public Port getBoard()
	{
		return board;
	}

	public Port getFrom()
	{
		return from;
	}

	public Port getTo()
	{
		return to;
	}

	public int getCrates()
	{
		return crates;
	}

	public int getItem()
	{
		return item;
	}

	public int getXp()
	{
		return xp;
	}
}
