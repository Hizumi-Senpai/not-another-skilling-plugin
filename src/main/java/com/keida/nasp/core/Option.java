package com.keida.nasp.core;

/** Something you can put in a slot: a yew in a tree patch, or later a snare in a bird house spot. */
public final class Option
{
	private final String key;
	private final String name;
	private final String kind;
	private final int level;
	private final double xp;
	private final int minutes;
	private final Supply plant;
	private final int seedId;
	private final Supply payment;

	public Option(String key, String name, String kind, int level, double xp, int minutes, Supply plant, int seedId, Supply payment)
	{
		this.key = key;
		this.name = name;
		this.kind = kind;
		this.level = level;
		this.xp = xp;
		this.minutes = minutes;
		this.plant = plant;
		this.seedId = seedId;
		this.payment = payment;
	}

	public String getKey()
	{
		return key;
	}

	public String getName()
	{
		return name;
	}

	public String getKind()
	{
		return kind;
	}

	public int getLevel()
	{
		return level;
	}

	/** XP for the whole cycle, from planting to collecting. */
	public double getXp()
	{
		return xp;
	}

	public int getMinutes()
	{
		return minutes;
	}

	public Supply getPlant()
	{
		return plant;
	}

	/** The seed that grows into the plant; owning one counts as owning the plant. */
	public int getSeedId()
	{
		return seedId;
	}

	public Supply getPayment()
	{
		return payment;
	}

	/** The same without anyone to pay. */
	public Option unpaid()
	{
		return new Option(key, name, kind, level, xp, minutes, plant, seedId, null);
	}
}
