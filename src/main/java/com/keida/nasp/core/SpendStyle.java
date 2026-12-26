package com.keida.nasp.core;

/** How much one point of XP is worth to the player, which decides what they plant. */
public enum SpendStyle
{
	THRIFTY("Thrifty", 2),
	BALANCED("Balanced", 10),
	FASTEST("Fastest", Double.POSITIVE_INFINITY);

	private final String label;
	private final double gpPerXp;

	SpendStyle(String label, double gpPerXp)
	{
		this.label = label;
		this.gpPerXp = gpPerXp;
	}

	public double getGpPerXp()
	{
		return gpPerXp;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
