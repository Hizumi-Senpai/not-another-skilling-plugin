package com.keida.nasp;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.runelite.api.gameval.InterfaceID;

/** A visit to the tool leprechaun, one click at a time and in order. */
final class Visit
{
	/** Stands in for the cross of his window, which has no ID of its own. */
	static final int CLOSE = -1;
	/** Comes before the numbered steps, so those are the same once his window is open. */
	static final String OPEN = "Exchange with the tool leprechaun";

	static final class Step
	{
		final String text;
		/** What to click in his window, or 0 if it isn't in there. */
		final int spot;

		private Step(String text, int spot)
		{
			this.text = text;
			this.spot = spot;
		}
	}

	/** "1." in front of a step, or nothing for the one that opens his window. */
	static String number(int step)
	{
		return step > 0 ? step + "." : "";
	}

	private Visit()
	{
	}

	/**
	 * Up to where his window has to be opened or closed again, because what comes after that can wait.
	 *
	 * @param plan what he's needed for, in order
	 * @param tool what else to get from him, or null
	 * @param buckets whether there are empty buckets to leave with him
	 * @param open whether his window is open
	 * @param chosen which of the four amounts is chosen in there, or -1 if that's not known
	 * @param swaps what a left click can do by itself in there, such as "Store-All", or empty when the player sets the amount
	 */
	static List<Step> steps(List<Errand> plan, String tool, boolean buckets, boolean open, int chosen, Collection<String> swaps)
	{
		List<Step> steps = new ArrayList<>();
		boolean noting = !plan.isEmpty() && plan.get(0).kind == Errand.Kind.NOTE;
		if (noting && !open)
		{
			return note(steps, plan.get(0));
		}
		if (!open)
		{
			steps.add(new Step(OPEN, 0));
		}
		if (buckets)
		{
			steps.add(new Step("Put in your empty buckets", InterfaceID.FarmingToolsSide.BUCKET));
		}
		for (Errand errand : plan)
		{
			if (errand.kind == Errand.Kind.STORE)
			{
				if (chosen != InterfaceID.FarmingTools.QUANTITY_ALL && !swaps.contains("Store-All"))
				{
					steps.add(new Step("Click All", InterfaceID.FarmingTools.QUANTITY_ALL));
					chosen = InterfaceID.FarmingTools.QUANTITY_ALL;
				}
				steps.add(new Step("Put in your ultracompost", InterfaceID.FarmingToolsSide.ULTRACOMPOST));
			}
			else if (errand.kind == Errand.Kind.TAKE)
			{
				int clicks = errand.bottomless ? 1 : BankClicks.count(swaps, errand.amount, errand.some ? Integer.MAX_VALUE : errand.amount);
				// All of it would take up the room for the herbs.
				if (clicks == 0 && errand.some && (chosen == InterfaceID.FarmingTools.QUANTITY_ALL || chosen == InterfaceID.FarmingTools.QUANTITY_5 && errand.amount < 5))
				{
					steps.add(new Step("Click 1", InterfaceID.FarmingTools.QUANTITY_1));
					chosen = InterfaceID.FarmingTools.QUANTITY_1;
				}
				clicks = clicks == 0 && chosen == InterfaceID.FarmingTools.QUANTITY_1 ? errand.amount : clicks;
				steps.add(new Step(clicks > 1 ? "Click the ultracompost " + clicks + " times" : "Take " + errand.what,
					errand.bottomless ? InterfaceID.FarmingTools.BOTTOMLESS_BUCKET : InterfaceID.FarmingTools.ULTRACOMPOST));
			}
			else if (errand.kind == Errand.Kind.NOTE)
			{
				steps.add(new Step("Close this window", CLOSE));
				return note(steps, errand);
			}
		}
		if (tool != null)
		{
			steps.add(new Step("Take " + tool, DestinationOverlay.slotFor(tool)));
		}
		return steps;
	}

	private static List<Step> note(List<Step> steps, Errand errand)
	{
		steps.add(new Step("Click " + errand.what, 0));
		steps.add(new Step("Click the tool leprechaun", 0));
		return steps;
	}
}
