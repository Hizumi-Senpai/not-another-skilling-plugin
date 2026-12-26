package com.keida.nasp;

import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.PatchReading;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Keeps track of one run: which patches are left, which one is next, and what to do there. */
final class RunGuide
{
	enum Step
	{
		LOOK("Go to the patch"),
		CHECK("Check the tree's health"),
		CLEAR("Clear the patch"),
		CURE("Cure the tree, or clear it"),
		BURY("Clear the dead tree"),
		PLANT("Rake if needed, then plant"),
		PAY("Pay the gardener"),
		DONE("Done");

		private final String label;

		Step(String label)
		{
			this.label = label;
		}

		String getLabel()
		{
			return label;
		}
	}

	private final List<Slot> left = new ArrayList<>();
	private Slot current;
	private Step step = Step.LOOK;
	/** Whether there was work to do here, so a growing tree is one we just planted. */
	private boolean worked;
	private boolean arrived;
	private int total;
	/** The most of the payment the player has held since it was time to pay. */
	private int mostHeld;

	void start(Collection<Slot> due)
	{
		stop();
		left.addAll(due);
		total = left.size();
	}

	void stop()
	{
		left.clear();
		current = null;
		total = 0;
	}

	boolean isActive()
	{
		return !left.isEmpty();
	}

	/** Patches still to do, the current one included. */
	List<Slot> getLeft()
	{
		return new ArrayList<>(left);
	}

	Slot getCurrent()
	{
		return current;
	}

	Step getStep()
	{
		return step;
	}

	int getTotal()
	{
		return total;
	}

	/** Which stop this is, counting from 1. */
	int getStopNumber()
	{
		return total - left.size() + 1;
	}

	/** Makes a patch the next stop. Adds it to the run if it wasn't in it. */
	void goTo(Slot slot)
	{
		if (!left.contains(slot))
		{
			left.add(slot);
			total++;
		}
		current = slot;
		step = Step.LOOK;
		worked = false;
		arrived = false;
		mostHeld = 0;
	}

	/** Whether the player has reached the current stop. A patch can be known to be ready from far away. */
	boolean hasArrived()
	{
		return arrived;
	}

	/** Takes a patch out of the run. */
	void drop(Slot slot)
	{
		if (left.remove(slot))
		{
			total--;
		}
		if (slot.equals(current))
		{
			current = null;
		}
	}

	/** Moves on from the current stop, whatever state it's in. */
	void next()
	{
		left.remove(current);
		current = null;
	}

	/**
	 * Looks at the current patch and works out the next thing to do there.
	 *
	 * @param paid whether the gardener is looking after what's growing
	 * @param near whether the player is by the patch
	 * @return whether anything to show changed
	 */
	boolean update(PatchReading reading, boolean paid, boolean near)
	{
		Step before = step;
		boolean arriving = near && !arrived;
		arrived |= near;
		step = stepFor(reading, paid);
		worked |= step != Step.LOOK && step != Step.DONE && step != Step.PAY;
		return arriving || step != before;
	}

	/**
	 * Notices the payment leaving the inventory. Time Tracking only knows a gardener is paid when they say
	 * one of the lines it expects.
	 *
	 * @param held how many of the payment the player has
	 * @param price how many the gardener asks
	 */
	boolean sawPayment(int held, int price)
	{
		if (step != Step.PAY || !arrived)
		{
			return false;
		}
		mostHeld = Math.max(mostHeld, held);
		return price > 0 && mostHeld - held >= price;
	}

	private Step stepFor(PatchReading reading, boolean paid)
	{
		switch (reading.getState())
		{
			case READY:
				return Step.CHECK;
			case CHECKED:
				return Step.CLEAR;
			case DISEASED:
				return Step.CURE;
			case DEAD:
				return Step.BURY;
			case EMPTY:
				return Step.PLANT;
			case GROWING:
				// A tree that was already growing when we got here was dealt with on an earlier run.
				return worked && !paid ? Step.PAY : Step.DONE;
			default:
				return Step.LOOK;
		}
	}
}
