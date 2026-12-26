package com.keida.nasp;

import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import java.util.List;
import java.util.Locale;

/** What the panel, box and highlights show about the run in progress. */
final class RunView
{
	final Slot stop;
	final int number;
	final int total;
	final RunGuide.Step step;
	/** The step in words, with what to plant or pay. */
	final String todo;
	/** Set while getting ready, before the first patch. */
	final Packing packing;
	final List<String> travel;
	final boolean arrived;
	/** Whether Shortest Path answered. */
	final boolean pathFound;

	RunView(RunGuide guide, Option plant, Option growing, List<String> travel, boolean pathFound)
	{
		stop = guide.getCurrent();
		number = guide.getStopNumber();
		total = guide.getTotal();
		step = guide.getStep();
		packing = null;
		arrived = guide.hasArrived();
		todo = todo(step, plant, growing);
		this.travel = travel;
		this.pathFound = pathFound;
	}

	/** Getting ready, at or on the way to a bank. */
	RunView(Slot bank, Packing packing, boolean arrived, List<String> travel, boolean pathFound)
	{
		stop = bank;
		number = 0;
		total = 0;
		step = RunGuide.Step.LOOK;
		this.packing = packing;
		this.arrived = arrived;
		todo = packing.getStep().getLabel();
		this.travel = travel;
		this.pathFound = pathFound;
	}

	private static String todo(RunGuide.Step step, Option plant, Option growing)
	{
		if (step == RunGuide.Step.PLANT && plant != null)
		{
			return step.getLabel() + " a " + plant.getPlant().getName().toLowerCase(Locale.ENGLISH);
		}
		if (step == RunGuide.Step.PAY && growing != null && growing.getPayment() != null)
		{
			return step.getLabel() + " " + growing.getPayment().getQuantity() + " x " + growing.getPayment().getName();
		}
		return step.getLabel();
	}
}
