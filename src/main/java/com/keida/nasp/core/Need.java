package com.keida.nasp.core;

import java.util.Objects;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;

/** One thing an account must have: a finished quest, a started quest, or a level. */
public final class Need
{
	private final Quest quest;
	private final boolean startedIsEnough;
	private final Skill skill;
	private final int level;

	private Need(Quest quest, boolean startedIsEnough, Skill skill, int level)
	{
		this.quest = quest;
		this.startedIsEnough = startedIsEnough;
		this.skill = skill;
		this.level = level;
	}

	public static Need quest(Quest quest)
	{
		return new Need(quest, false, null, 0);
	}

	public static Need started(Quest quest)
	{
		return new Need(quest, true, null, 0);
	}

	public static Need level(Skill skill, int level)
	{
		return new Need(null, false, skill, level);
	}

	public boolean isMet(Account account)
	{
		if (quest == null)
		{
			return account.level(skill) >= level;
		}
		QuestState state = account.quest(quest);
		return state == QuestState.FINISHED || (startedIsEnough && state == QuestState.IN_PROGRESS);
	}

	public Quest getQuest()
	{
		return quest;
	}

	public Skill getSkill()
	{
		return skill;
	}

	public int getLevel()
	{
		return level;
	}

	public String getLabel()
	{
		if (quest == null)
		{
			return level + " " + skill.getName();
		}
		return startedIsEnough ? "Start " + quest.getName() : quest.getName();
	}

	@Override
	public boolean equals(Object o)
	{
		if (!(o instanceof Need))
		{
			return false;
		}
		Need n = (Need) o;
		return quest == n.quest && skill == n.skill && level == n.level && startedIsEnough == n.startedIsEnough;
	}

	@Override
	public int hashCode()
	{
		return Objects.hash(quest, skill, level, startedIsEnough);
	}
}
