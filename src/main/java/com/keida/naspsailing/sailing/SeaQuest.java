package com.keida.naspsailing.sailing;

import net.runelite.api.Quest;

/** Quests that give Sailing XP, by the Sailing level they take. Most are worth hours of training. From the OSRS Wiki (read 1 January 2027). */
public enum SeaQuest
{
	PRYING_TIMES(Quest.PRYING_TIMES, 12, 800),
	CURRENT_AFFAIRS(Quest.CURRENT_AFFAIRS, 22, 1_400),
	CRAB_QUEST(Quest.CRAB_QUEST, 40, 10_000),
	TROUBLED_TORTUGANS(Quest.TROUBLED_TORTUGANS, 45, 10_000),
	THE_RED_REEF(Quest.THE_RED_REEF, 52, 15_000),
	FALLEN_FROM_GRACE(Quest.FALLEN_FROM_GRACE, 62, 12_500),
	THE_GRAVEYARD(Quest.THE_GRAVEYARD, 65, 35_000);

	private final Quest quest;
	private final int level;
	private final int xp;

	SeaQuest(Quest quest, int level, int xp)
	{
		this.quest = quest;
		this.level = level;
		this.xp = xp;
	}

	public Quest getQuest()
	{
		return quest;
	}

	public int getLevel()
	{
		return level;
	}

	public int getXp()
	{
		return xp;
	}
}
