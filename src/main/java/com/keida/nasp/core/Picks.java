package com.keida.nasp.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.runelite.api.Skill;

/** What the player wants to plant when that isn't what the plan would pick, such as a cheaper tree. By kind of slot. */
public final class Picks
{
	private final Map<String, String> byKind = new HashMap<>();

	/** @param saved what {@link #save} gave, or null */
	public Picks(String saved)
	{
		for (String part : saved == null ? new String[0] : saved.split(","))
		{
			String[] pick = part.split(":");
			if (pick.length == 2)
			{
				byKind.put(pick[0], pick[1]);
			}
		}
	}

	public String save()
	{
		return byKind.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).sorted().collect(Collectors.joining(","));
	}

	/** @param option what to plant from now on, or null to leave it to the plan */
	public void set(String kind, Option option)
	{
		if (option == null)
		{
			byKind.remove(kind);
		}
		else
		{
			byKind.put(kind, option.getKey());
		}
	}

	private boolean isLeftOut(Option option, List<Option> all, int level)
	{
		String pick = byKind.get(option.getKind());
		return pick != null && !pick.equals(option.getKey())
			&& all.stream().anyMatch(o -> o.getKind().equals(option.getKind()) && o.getKey().equals(pick) && o.getLevel() <= level);
	}

	/** The same skill with only what the player picked to choose from. Anything they can't plant yet doesn't count as a pick. */
	public SkillPack narrow(SkillPack pack, int level)
	{
		List<Option> options = pack.options().stream().filter(o -> !isLeftOut(o, pack.options(), level)).collect(Collectors.toList());
		return new SkillPack()
		{
			@Override
			public Skill skill()
			{
				return pack.skill();
			}

			@Override
			public List<Option> options()
			{
				return options;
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
		};
	}

	/** One kind of slot with what goes in it, and what else could. */
	public static final class Choice
	{
		private final Option now;
		private final Option auto;
		private final Option cheaper;
		private final Option better;

		private Choice(Option now, Option auto, Option cheaper, Option better)
		{
			this.now = now;
			this.auto = auto;
			this.cheaper = cheaper;
			this.better = better;
		}

		public Option getNow()
		{
			return now;
		}

		/** Whether the player picked it, as opposed to the plan. */
		public boolean isPicked()
		{
			return now != auto;
		}

		/** One step down, or null if there's nothing lower. */
		public Option getCheaper()
		{
			return cheaper;
		}

		/** One step up, or null if this is the best there is at this level. */
		public Option getBetter()
		{
			return better;
		}

		/** What to pick to get this one: null if it's what the plan would do by itself. */
		public Option asPick(Option option)
		{
			return option == auto ? null : option;
		}
	}

	/** @param planner the plan without any picks */
	public Choice choice(SkillPack pack, Planner planner, String kind, int level)
	{
		List<Option> open = new ArrayList<>();
		pack.options().stream().filter(o -> o.getKind().equals(kind) && o.getLevel() <= level).sorted(Comparator.comparingInt(Option::getLevel)).forEach(open::add);
		Option auto = planner.best(kind, level);
		if (open.size() < 2 || auto == null)
		{
			return null;
		}
		Option now = open.stream().filter(o -> o.getKey().equals(byKind.get(kind))).findFirst().orElse(auto);
		int at = open.indexOf(now);
		return new Choice(now, auto, at > 0 ? open.get(at - 1) : null, at < open.size() - 1 ? open.get(at + 1) : null);
	}
}
