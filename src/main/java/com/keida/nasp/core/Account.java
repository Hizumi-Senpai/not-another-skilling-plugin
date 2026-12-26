package com.keida.nasp.core;

import java.util.EnumMap;
import java.util.Map;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;

/** What we know about the player: levels, quests and whether they can use the Grand Exchange. */
public final class Account
{
	private final Map<Skill, Integer> levels;
	private final Map<Quest, QuestState> quests;
	private final boolean ironman;

	public Account(Map<Skill, Integer> levels, Map<Quest, QuestState> quests, boolean ironman)
	{
		this.levels = new EnumMap<>(Skill.class);
		this.levels.putAll(levels);
		this.quests = new EnumMap<>(Quest.class);
		this.quests.putAll(quests);
		this.ironman = ironman;
	}

	public int level(Skill skill)
	{
		return levels.getOrDefault(skill, 1);
	}

	public QuestState quest(Quest quest)
	{
		return quests.getOrDefault(quest, QuestState.NOT_STARTED);
	}

	public boolean isIronman()
	{
		return ironman;
	}

	/** The same account once it has met this need. */
	public Account with(Need need)
	{
		Account copy = new Account(levels, quests, ironman);
		if (need.getQuest() != null)
		{
			copy.quests.put(need.getQuest(), QuestState.FINISHED);
		}
		else
		{
			copy.levels.merge(need.getSkill(), need.getLevel(), Math::max);
		}
		return copy;
	}
}
