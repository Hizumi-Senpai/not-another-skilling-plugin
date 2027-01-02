package com.keida.naspsailing.sailing;

import java.util.Arrays;
import net.runelite.api.Quest;

/** Ways to train Sailing that aren't quests. Levels and XP rates are from the OSRS Wiki (read 26 December 2026). */
public enum Method
{
	CHARTING("Sea charting", 1),
	COURIERS("Courier tasks", 1),
	TEMPOR("The Tempor Tantrum", 30, 3037, 2920, 19_342, 21_938, 24_519),
	JUBBLY("The Jubbly Jive", 55, 2413, 3016, 64_746, 80_905, 88_923),
	GWENITH("The Gwenith Glide", 72, 2254, 3469, 113_538, 144_543, 184_369),
	SALVAGING("Shipwreck salvaging", 15),
	TRAWLING("Deep sea trawling", 56),
	/** Only for who wants them: what they give an hour depends on where the boats and animals are, so they're never what's fastest. */
	BOUNTIES("Bounty tasks", 28);

	/** The wiki gives 10,000 an hour at 22. Below that it's an estimate. */
	private static final int CHARTING_RATE = 10_000;
	private static final int CHARTING_LEVEL = 22;
	private static final int CHARTING_START = 5_000;
	/** Levels where a bigger wreck opens, and about what it gives an hour. */
	private static final int[][] WRECKS = {{15, 2_600}, {26, 5_200}, {35, 13_500}, {53, 24_000}, {64, 41_000}, {73, 62_000}, {80, 80_000}, {87, 85_000}};
	/** Levels for a better net, and about what trawling gives an hour with that. */
	private static final int[][] NETS = {{56, 12_000}, {65, 16_000}, {76, 20_000}, {84, 43_000}};
	private static final String[] WRECK_NAMES = {"small", "fisherman's", "barracuda", "large", "pirate", "mercenary", "Fremennik", "merchant"};

	private final String label;
	private final int level;
	private final int x;
	private final int y;
	/** XP an hour for each rank of a trial, lowest first. */
	private final int[] ranks;

	Method(String label, int level)
	{
		this(label, level, 0, 0);
	}

	/** @param x and y by the start of the course, for a trial */
	Method(String label, int level, int x, int y, int... ranks)
	{
		this.label = label;
		this.level = level;
		this.x = x;
		this.y = y;
		this.ranks = ranks;
	}

	public String getLabel()
	{
		return label;
	}

	public int getLevel()
	{
		return level;
	}

	public boolean isTrial()
	{
		return ranks.length > 0;
	}

	public int getX()
	{
		return x;
	}

	public int getY()
	{
		return y;
	}

	/** What the boat has to have before a trial can be started. */
	public String getNeeds()
	{
		return "Your skiff needs " + (this == TEMPOR ? "an iron helm and an oak mast, or better." : this == JUBBLY ? "a mithril helm or better, and an inoculation station."
			: "an adamant keel or better. Bring a wind catcher too.");
	}

	/** A quest that has to be done before this is open at all, or null. */
	public Quest getQuest()
	{
		return this == GWENITH ? Quest.REGICIDE : null;
	}

	/**
	 * What to expect in XP an hour, or 0 if the level is too low.
	 *
	 * @param rank for a trial: how many of its three ranks have been earned
	 */
	public double rate(int sailing, int rank)
	{
		if (sailing < level)
		{
			return 0;
		}
		if (isTrial())
		{
			return ranks[Math.min(Math.max(rank, 1), ranks.length) - 1];
		}
		if (this == SALVAGING)
		{
			return WRECKS[wreck(sailing)][1];
		}
		if (this == TRAWLING)
		{
			return Arrays.stream(NETS).filter(n -> n[0] <= sailing).mapToInt(n -> n[1]).max().orElse(0);
		}
		return this == CHARTING ? Math.min(CHARTING_RATE, CHARTING_START + (CHARTING_RATE - CHARTING_START) * (sailing - 1) / (CHARTING_LEVEL - 1)) : 0;
	}

	/** What a kind of wreck is called, such as "barracuda". @param kind from 0 for small ones */
	public static String wreckName(int kind)
	{
		return WRECK_NAMES[kind];
	}

	/** The biggest kind of wreck to salvage at this level, from 0 for small ones. */
	static int wreck(int sailing)
	{
		int best = 0;
		for (int i = 0; i < WRECKS.length; i++)
		{
			if (WRECKS[i][0] <= sailing)
			{
				best = i;
			}
		}
		return best;
	}
}
