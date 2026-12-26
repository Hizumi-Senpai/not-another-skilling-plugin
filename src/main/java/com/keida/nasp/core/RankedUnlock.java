package com.keida.nasp.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** An unlock with how many days it takes off the road to the goal. */
public final class RankedUnlock
{
	private final Unlock unlock;
	private final double daysSaved;
	private final boolean canDoNow;

	private RankedUnlock(Unlock unlock, double daysSaved, boolean canDoNow)
	{
		this.unlock = unlock;
		this.daysSaved = daysSaved;
		this.canDoNow = canDoNow;
	}

	/** Every unlock the account is missing, biggest saving first. Each one is priced by planning again with it done. */
	public static List<RankedUnlock> rank(SkillPack pack, Planner planner, Plan base, Account account, double xp,
		Map<String, Growing> growing, Set<String> skipped)
	{
		List<RankedUnlock> ranked = new ArrayList<>();
		for (Unlock unlock : pack.unlocks())
		{
			if (unlock.getNeed().isMet(account))
			{
				continue;
			}
			Plan with = planner.planWith(unlock, account, xp, growing, skipped);
			ranked.add(new RankedUnlock(unlock, Math.max(0, base.getDays() - with.getDays()),
				account.level(pack.skill()) >= unlock.getLevel()));
		}
		ranked.sort(Comparator.comparingDouble(RankedUnlock::getDaysSaved)
			.thenComparingInt(r -> r.unlock.getXpReward()).reversed());
		return ranked;
	}

	public Unlock getUnlock()
	{
		return unlock;
	}

	public double getDaysSaved()
	{
		return daysSaved;
	}

	/** Whether the level in this skill is high enough. Other quest requirements are left to Quest Helper. */
	public boolean canDoNow()
	{
		return canDoNow;
	}
}
