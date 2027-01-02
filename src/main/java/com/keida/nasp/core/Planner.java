package com.keida.nasp.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Experience;

/**
 * Plays out a skill run by run: visit every open slot that's ready, collect its XP, put in the best
 * thing the level allows, repeat until the goal. Pure maths, so it can run off the client thread.
 */
public final class Planner
{
	private static final int MINUTES_PER_DAY = 1440;
	private static final int MAX_DAYS = 3650;
	private static final int REMEMBER_DAYS = 30;

	private final SkillPack pack;
	private final Map<Integer, Long> prices;
	private final SpendStyle style;
	private final int runsPerDay;
	private final int goalXp;

	public Planner(SkillPack pack, Map<Integer, Long> prices, SpendStyle style, int runsPerDay, int goalLevel)
	{
		this.pack = pack;
		this.prices = prices;
		this.style = style;
		this.runsPerDay = Math.max(1, runsPerDay);
		this.goalXp = Experience.getXpForLevel(goalLevel);
	}

	/** XP needed before anything can be planted at all. */
	public int startingXp()
	{
		int lowest = pack.options().stream().mapToInt(Option::getLevel).min().orElse(1);
		return Experience.getXpForLevel(lowest);
	}

	public Plan plan(Account account, double startXp, Map<String, Growing> growing, Set<String> skipped)
	{
		return plan(account, startXp, growing, skipped, null);
	}

	/** The same plan with an unlock done, its XP arriving as soon as the level for it is reached. */
	public Plan planWith(Unlock unlock, Account account, double startXp, Map<String, Growing> growing, Set<String> skipped)
	{
		return plan(account.with(unlock.getNeed()), startXp, growing, skipped, unlock);
	}

	private Plan plan(Account account, double startXp, Map<String, Growing> growing, Set<String> skipped, Unlock unlock)
	{
		List<Slot> open = new ArrayList<>();
		for (Slot slot : pack.slots())
		{
			if (slot.isOpen(account) && !skipped.contains(slot.getKey()))
			{
				open.add(slot);
			}
		}

		Option[] planted = new Option[open.size()];
		double[] readyAt = new double[open.size()];
		for (int i = 0; i < planted.length; i++)
		{
			Growing now = growing.get(open.get(i).getKey());
			if (now != null)
			{
				planted[i] = now.getOption();
				readyAt[i] = now.getMinutesLeft();
			}
		}

		Plan plan = new Plan();
		Set<Option> seen = new HashSet<>();
		double xp = startXp;
		boolean rewarded = unlock == null;
		if (!rewarded && Experience.getLevelForXp((int) xp) >= unlock.getLevel())
		{
			xp += unlock.getXpReward();
			rewarded = true;
		}
		xp = Math.max(xp, startingXp());
		double before = xp;
		double step = (double) MINUTES_PER_DAY / runsPerDay;
		for (int run = 0; run < MAX_DAYS * runsPerDay; run++)
		{
			double minute = run * step;
			for (int i = 0; i < planted.length; i++)
			{
				if (minute < readyAt[i])
				{
					continue;
				}
				if (planted[i] != null)
				{
					xp += planted[i].getXp();
					planted[i] = null;
				}
				if (!rewarded && Experience.getLevelForXp((int) xp) >= unlock.getLevel())
				{
					xp += unlock.getXpReward();
					rewarded = true;
				}
				if (xp >= goalXp)
				{
					plan.days = minute / MINUTES_PER_DAY;
					plan.reached = true;
					return plan;
				}

				Slot slot = open.get(i);
				// The first run is packed before any of it is done, and it can go in another order than here.
				int level = Experience.getLevelForXp((int) (run == 0 ? before : xp));
				Option best = pack.levelAt(slot, level) < slot.getLevel() ? null : best(slot.getKind(), level);
				if (best == null)
				{
					continue;
				}
				planted[i] = best;
				readyAt[i] = minute + best.getMinutes();
				Option here = pack.isSafe(slot) ? best.unpaid() : best;
				plan.cost += cost(here);
				double day = minute / MINUTES_PER_DAY;
				if (day < REMEMBER_DAYS)
				{
					plan.steps.add(new Plan.Step(day, slot, here));
				}
				if (seen.add(best))
				{
					plan.milestones.add(new Plan.Milestone(day, level, best));
				}
			}
			if (xp >= goalXp)
			{
				plan.reached = true;
				return plan;
			}
		}
		plan.days = MAX_DAYS;
		return plan;
	}

	/** The option that gives the most once its price is weighed against what XP is worth to the player. */
	public Option best(String kind, int level)
	{
		Option best = null;
		double bestScore = 0;
		int reach = pack.levelFor(kind, level);
		for (Option option : pack.options())
		{
			if (!option.getKind().equals(kind) || option.getLevel() > reach)
			{
				continue;
			}
			double score = style == SpendStyle.FASTEST
				? option.getXp()
				: option.getXp() * style.getGpPerXp() - cost(option);
			if (best == null || score > bestScore)
			{
				best = option;
				bestScore = score;
			}
		}
		return best;
	}

	private long cost(Option option)
	{
		long cost = price(option.getPlant());
		return option.getPayment() == null ? cost : cost + price(option.getPayment());
	}

	private long price(Supply supply)
	{
		return prices.getOrDefault(supply.getItemId(), 0L) * supply.getQuantity();
	}
}
