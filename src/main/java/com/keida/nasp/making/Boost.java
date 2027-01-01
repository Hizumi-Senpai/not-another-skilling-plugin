package com.keida.nasp.making;

import java.util.Collection;

/** Something that lets the player build things a few levels early. The saw works together with one of the others. */
public enum Boost
{
	SAW("Crystal saw", 3, "3 levels early, for what takes a saw"),
	TEA("Cup of tea", 3, "1 to 3 levels early. Takes a kitchen with a stove, larder, sink and shelves"),
	STEW("Spicy stew", 5, "Up to 5 levels early, if you're lucky. Instead of tea");

	/** What the shelves with the better cups take. */
	private static final int PORCELAIN_LEVEL = 23;
	private static final int TRIMMED_LEVEL = 67;

	private final String label;
	private final int levels;
	private final String about;

	Boost(String label, int levels, String about)
	{
		this.label = label;
		this.levels = levels;
		this.about = about;
	}

	public String getLabel()
	{
		return label;
	}

	public int getLevels()
	{
		return levels;
	}

	public String getAbout()
	{
		return about;
	}

	/** Whether picking this one means doing without another. What raises the level itself doesn't add up. */
	public boolean isInsteadOf(Boost other)
	{
		return this != other && this != SAW && other != SAW;
	}

	/** How many levels these save. @param sawn whether it takes a saw to build @param level the player's own, which decides what cups they can have */
	static int levels(Collection<Boost> boosts, boolean sawn, int level)
	{
		int tea = level >= TRIMMED_LEVEL ? 3 : level >= PORCELAIN_LEVEL ? 2 : 1;
		return boosts.stream().filter(b -> sawn || b != SAW).mapToInt(b -> b == TEA ? tea : b.levels).sum();
	}
}
