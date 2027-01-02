package com.keida.naspconstruction;

/** How to point out an item in the inventory. */
public enum ItemStyle
{
	BOTH("Outline and word"),
	OUTLINE("Outline"),
	WORD("Word");

	private final String name;

	ItemStyle(String name)
	{
		this.name = name;
	}

	@Override
	public String toString()
	{
		return name;
	}
}
