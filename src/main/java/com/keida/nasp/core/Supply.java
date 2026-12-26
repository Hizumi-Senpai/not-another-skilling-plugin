package com.keida.nasp.core;

/** Some number of one item. */
public final class Supply
{
	private final int itemId;
	private final String name;
	private final int quantity;

	public Supply(int itemId, String name, int quantity)
	{
		this.itemId = itemId;
		this.name = name;
		this.quantity = quantity;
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
