package com.keida.naspconstruction.core;

import java.util.Map;

/** Some number of one item. */
public final class Supply
{
	private final int itemId;
	private final String name;
	private final int quantity;
	private final boolean stacks;

	public Supply(int itemId, String name, int quantity)
	{
		this(itemId, name, quantity, false);
	}

	/** Something that takes up one slot however many there are, such as seeds. */
	public static Supply stacking(int itemId, String name, int quantity)
	{
		return new Supply(itemId, name, quantity, true);
	}

	private Supply(int itemId, String name, int quantity, boolean stacks)
	{
		this.stacks = stacks;
		this.itemId = itemId;
		this.name = name;
		this.quantity = quantity;
	}

	/** The same thing with more of it. */
	public Supply plus(int more)
	{
		return new Supply(itemId, name, quantity + more, stacks);
	}

	/** Adds this to a list by item. */
	public void addTo(Map<Integer, Supply> needs)
	{
		needs.merge(itemId, this, (a, b) -> a.plus(b.quantity));
	}

	public boolean isStacking()
	{
		return stacks;
	}

	public int getItemId()
	{
		return itemId;
	}

	public String getName()
	{
		return name;
	}

	public int getQuantity()
	{
		return quantity;
	}
}
