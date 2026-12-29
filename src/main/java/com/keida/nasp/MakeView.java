package com.keida.nasp;

import com.keida.nasp.core.Supply;
import com.keida.nasp.making.Craft;
import com.keida.nasp.making.MakePlan;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything a page for one of these skills shows. */
final class MakeView
{
	/** Where the player is with the next inventory. */
	enum Step
	{
		BUY("Buy what's missing"), TAKE("Take these out"), GO("On your way"), MAKE("Make them");

		final String label;

		Step(String label)
		{
			this.label = label;
		}
	}

	Craft craft;
	int level;
	int goal;
	double progress;
	MakePlan plan;
	/** What can be made with what's in the bank already. */
	long ready;
	Map<Supply, Integer> have = new LinkedHashMap<>();
	Map<Integer, Long> prices = Map.of();
	double actual;
	/** Why something can't be made whatever the level, by its name. */
	Map<String, String> closed = Map.of();
	boolean ironman;
	/** Set while the player is being shown the way. */
	Step step;
	boolean here;
	String todo;
	List<Hop> travel = List.of();
	long left;
	/** Whether something for this comes in from farming runs. */
	String tip;

	String getHead()
	{
		return step == Step.BUY && ironman ? "Get what's missing" : step.label;
	}

	MakePlan.Leg now()
	{
		return plan == null || plan.getLegs().isEmpty() ? null : plan.getLegs().get(0);
	}
}
