package com.keida.nasp.core;

/** Something worth doing outside the skill because it opens slots or gives XP. */
public final class Unlock
{
	private final Need need;
	private final int level;
	private final int xpReward;
	private final String opens;

	/**
	 * @param level the level in the pack's own skill needed to do it
	 * @param opens what it opens in plain words, or null if it only gives XP
	 */
	public Unlock(Need need, int level, int xpReward, String opens)
	{
		this.need = need;
		this.level = level;
		this.xpReward = xpReward;
		this.opens = opens;
	}

	public Need getNeed()
	{
		return need;
	}

	public int getLevel()
	{
		return level;
	}

	public int getXpReward()
	{
		return xpReward;
	}

	public String getOpens()
	{
		return opens;
	}
}
