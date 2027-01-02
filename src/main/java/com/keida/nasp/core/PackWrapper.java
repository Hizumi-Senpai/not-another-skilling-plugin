package com.keida.nasp.core;

import java.util.List;
import net.runelite.api.Skill;

/** Another pack with something about it changed. */
public abstract class PackWrapper implements SkillPack
{
	private final SkillPack pack;

	protected PackWrapper(SkillPack pack)
	{
		this.pack = pack;
	}

	@Override
	public Skill skill()
	{
		return pack.skill();
	}

	@Override
	public List<Option> options()
	{
		return pack.options();
	}

	@Override
	public List<Slot> slots()
	{
		return pack.slots();
	}

	@Override
	public List<Unlock> unlocks()
	{
		return pack.unlocks();
	}

	@Override
	public int levelAt(Slot slot, int level)
	{
		return pack.levelAt(slot, level);
	}

	@Override
	public boolean isSafe(Slot slot)
	{
		return pack.isSafe(slot);
	}

	@Override
	public int levelFor(String kind, int level)
	{
		return pack.levelFor(kind, level);
	}
}
