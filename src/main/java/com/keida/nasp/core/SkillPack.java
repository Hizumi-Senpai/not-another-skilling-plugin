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
}
