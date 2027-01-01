package com.keida.nasp.core;

import java.util.List;
import net.runelite.api.Skill;

/**
 * Everything the planner needs to know about one skill. Farming is the first; a new skill that is
 * trained by coming back to spots on a timer only needs one more of these.
 */
public interface SkillPack
{
	Skill skill();

	List<Option> options();

	List<Slot> slots();

	List<Unlock> unlocks();

	/** What a level counts as for getting to a slot, with any boost the player uses there. */
	default int levelAt(Slot slot, int level)
	{
		return level;
	}

	/** Whether nothing can go wrong with what's planted here, so there's nobody to pay for it. */
	default boolean isSafe(Slot slot)
	{
		return false;
	}

	/** What a level counts as for planting this kind of thing. */
	default int levelFor(String kind, int level)
	{
		return level;
	}
}
