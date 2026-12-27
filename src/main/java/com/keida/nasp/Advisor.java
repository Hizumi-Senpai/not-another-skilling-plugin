package com.keida.nasp;

import com.keida.nasp.core.RankedUnlock;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Unlock;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.PatchReading;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Turns the plan into one sentence: the single most useful thing to do right now. */
final class Advisor
{
	private static final int BAGGED_PLANT_XP = 31;
	private static final int BAGGED_PLANT_COST = 1000;

	private Advisor()
	{
	}

	/** @param startingXp XP needed before the first tree can be planted */
	static void advise(View view, double xp, int startingXp)
	{
		boolean trees = view.on.contains(Extra.TREES);
		if (!trees && view.patches.isEmpty())
		{
			say(view, "Nothing on your runs", "Turn something on below.");
			return;
		}
		if (trees && view.level >= view.goalLevel)
		{
			say(view, "You did it. Go touch grass.", "Level " + view.goalLevel + " reached." + (view.goalLevel < 99 ? " Pick a higher goal at the top if you want more." : ""));
			return;
		}
		if (trees && xp < startingXp)
		{
			beginner(view, xp, startingXp);
			return;
		}
		if (view.due > 0)
		{
			String where = places(view.patches);
			if (view.now.getMissingItems() == 0 && !view.now.getLines().isEmpty())
			{
				say(view, "Do a " + run(view), "You have everything for " + count(view.due, "stop") + ": " + where + ".");
			}
			else if (view.now.getLines().isEmpty())
			{
				say(view, "Make your rounds", count(view.due, "stop") + " to make: " + where + ".");
			}
			else
			{
				String cost = view.ironman ? "" : ", about " + Format.gp(view.now.getCost());
				say(view, view.ironman ? "Gather for a " + run(view) : "Buy for a " + run(view),
					count(view.due, "stop") + " to make. Short on " + count(view.now.getMissingItems(), "item") + cost + "."
						+ (view.bankSeen ? "" : " Open your bank so I can count what you own."));
			}
			return;
		}
		waiting(view);
	}

	private static void beginner(View view, double xp, int startingXp)
	{
		int plants = (int) Math.ceil((startingXp - xp) / BAGGED_PLANT_XP);
		String bagged = plants + " bagged plant 1s from the Garden Supplier (" + Format.gp((long) plants * BAGGED_PLANT_COST)
			+ ") planted in your house garden also get you to your first tree.";
		for (RankedUnlock ranked : view.unlocks)
		{
			Unlock unlock = ranked.getUnlock();
			if (ranked.canDoNow() && unlock.getXpReward() >= startingXp - xp)
			{
				say(view, "Do " + unlock.getNeed().getLabel(), "Its " + Format.number(unlock.getXpReward())
					+ " Farming XP skips the slow start. " + bagged);
				return;
			}
		}
		say(view, "Plant bagged plants", bagged);
	}

	private static void waiting(View view)
	{
		Slot next = null;
		long soonest = Long.MAX_VALUE;
		for (Map.Entry<Slot, PatchReading> e : view.patches.entrySet())
		{
			if (e.getValue().getMinutesLeft() < soonest)
			{
				soonest = e.getValue().getMinutesLeft();
				next = e.getKey();
			}
		}
		String when = next == null ? "" : "Next up: " + next.getPlace() + " in " + Format.time(soonest) + ", at " + Format.clock(LocalDateTime.now(), soonest) + ".";
		for (RankedUnlock ranked : view.unlocks)
		{
			if (ranked.canDoNow() && ranked.getDaysSaved() >= 1)
			{
				say(view, "While you wait: " + ranked.getUnlock().getNeed().getLabel(),
					"It takes " + Format.days(ranked.getDaysSaved()) + " off the road to " + view.goalLevel + ". " + when);
				return;
			}
		}
		say(view, "Everything's growing", when);
	}

	/** What kind of run it is by what's ready. */
	private static String run(View view)
	{
		List<Slot> due = view.patches.entrySet().stream().filter(e -> e.getValue().isDue()).map(Map.Entry::getKey).collect(Collectors.toList());
		return !view.extras.containsAll(due) ? "tree run" : due.stream().allMatch(s -> s.getKind().equals(CropPack.HERB)) ? "herb run" : "quick run";
	}

	private static String places(Map<Slot, PatchReading> patches)
	{
		List<String> due = patches.entrySet().stream().filter(e -> e.getValue().isDue())
			.map(e -> e.getKey().getPlace()).distinct().collect(Collectors.toList());
		return due.size() <= 4 ? String.join(", ", due)
			: String.join(", ", due.subList(0, 3)) + " and " + (due.size() - 3) + " more";
	}

	private static String count(int n, String thing)
	{
		return n + " " + thing + (n == 1 ? "" : thing.endsWith("ch") ? "es" : "s");
	}

	private static void say(View view, String headline, String detail)
	{
		view.headline = headline;
		view.detail = detail;
	}
}
