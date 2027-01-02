package com.keida.nasp;

import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.Hespori;
import com.keida.nasp.farming.PatchReading;
import com.keida.nasp.hunter.BirdHouses;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Keeps track of one run: which patches are left, which one is next, and what to do there. */
final class RunGuide
{
	enum Step
	{
		LOOK("Go to the patch"),
		CHECK("Check its health"),
		FRUIT("Pick the fruit"),
		BARK("Harvest the bark with your axe"),
		CLEAR("Clear the patch"),
		CURE("Cure it, or clear it"),
		BURY("Clear what died"),
		REVIVE("Cast Resurrect Crops on it"),
		FIGHT("Use your spade on it to start the fight"),
		LOOT("Clear the patch for your loot"),
		PLANT("Rake if needed, then plant"),
		PAY("Pay the gardener"),
		PICK("Pick it"),
		COMPOST("Treat it with compost"),
		RESET("Reset it"),
		BUILD("Build it here"),
		FEED("Add seeds"),
		TALK("Get a farming contract"),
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

	/** What it goes on from when a stop is really done. After anything else, something growing here can still be the last patch. */
	private static final Set<Step> FINISHING = EnumSet.of(Step.CURE, Step.REVIVE, Step.PLANT, Step.PAY, Step.COMPOST);
	/** The same, for what has a variable of its own and is right from the start. */
	private static final Set<Step> CERTAIN = EnumSet.of(Step.RESET, Step.BUILD, Step.FEED, Step.TALK);
	/** How long to look twice for. */
	private static final int SURE_TICKS = 8;

	private final List<Slot> left = new ArrayList<>();
	private Slot current;
	private Step step = Step.LOOK;
	/** The last thing there was to do here. */
	private Step before = Step.LOOK;
	/** Ticks since it's done, and since the player got here. */
	private int doneFor;
	private int hereFor;
	/** Whether there was work to do here, so a growing tree is one we just planted. */
	private boolean worked;
	private boolean arrived;
	private int total;
	/** The most of the payment the player has held since it was time to pay. */
	private int mostHeld;
	/** Whether compost went on here, for the one tree that also has a gardener to pay. */
	private boolean composted;
	/** Whether the player can try to bring back something that died. */
	private boolean reviving;
	private boolean weedy;
	/** Planted before the run was put aside, so there's still something to do there although it's growing. */
	private Slot halfDone;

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
		halfDone = null;
		total = 0;
	}

	/** Goes back to a patch where the planting was done and the rest wasn't. */
	void finish(Slot slot)
	{
		if (!left.contains(slot))
		{
			left.add(0, slot);
			total++;
		}
		halfDone = slot;
	}

	/** The current patch if something is planted there that isn't looked after yet, or null. */
	Slot getHalfDone()
	{
		return step == Step.PAY || step == Step.COMPOST ? current : null;
	}

	/** Forgets which stop is next, for a visit to the bank first. */
	void holdOff()
	{
		halfDone = getHalfDone();
		current = null;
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

	/**
	 * Whether there's really nothing left to do here. Every tree patch reports through the same variable, so just after a teleport
	 * it can still say what the last one looked like: growing, because the player just planted it.
	 */
	boolean isDone()
	{
		return step == Step.DONE && (doneFor >= SURE_TICKS || CERTAIN.contains(before) || (FINISHING.contains(before) && hereFor > SURE_TICKS));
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

	/** Puts another stop on the run. */
	void add(Slot slot)
	{
		if (!left.contains(slot))
		{
			left.add(slot);
			total++;
		}
	}

	/** Makes a patch the next stop. Adds it to the run if it wasn't in it. */
	void goTo(Slot slot)
	{
		add(slot);
		current = slot;
		step = Step.LOOK;
		before = Step.LOOK;
		doneFor = 0;
		hereFor = 0;
		worked = slot.equals(halfDone);
		arrived = false;
		mostHeld = 0;
		composted = false;
	}

	/** Call before looking at the patch. */
	void setReviving(boolean reviving)
	{
		this.reviving = reviving;
	}

	/** Call before looking at the patch. */
	void setWeedy(boolean weedy)
	{
		this.weedy = weedy;
	}

	/** Whether raking is what's next. */
	boolean isWeedy()
	{
		return weedy && arrived && step == Step.PLANT;
	}

	boolean isComposted()
	{
		return composted;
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

	/** Whether there was anything to do at the current stop. Not at the guildmaster, for one, when the contract isn't done yet. */
	boolean wasNeeded()
	{
		return before != Step.LOOK;
	}

	/** Moves on from the current stop, whatever state it's in. It only counts if there was something to do. */
	void next()
	{
		if (left.remove(current) && !wasNeeded())
		{
			total--;
		}
		current = null;
	}

	/** For when no fruit has to come off first. */
	boolean update(PatchReading reading, boolean paid, boolean near)
	{
		return update(reading, paid, near, false, false);
	}

	/**
	 * Looks at the current patch and works out the next thing to do there.
	 *
	 * @param paid whether what's growing is looked after: the gardener is paid, or it has compost
	 * @param near whether the player is by the patch
	 * @param picking whether to pick the fruit or bark before a tree is cleared
	 * @param composting whether compost still has to go on, before the gardener is paid
	 * @return whether anything to show changed
	 */
	boolean update(PatchReading reading, boolean paid, boolean near, boolean picking, boolean composting)
	{
		Step last = step;
		boolean arriving = near && !arrived;
		arrived |= near;
		step = stepFor(reading, paid);
		if (step == Step.CLEAR && picking && reading.getFruit() > 0)
		{
			step = current != null && current.getKind().equals(FarmingPack.CELASTRUS) ? Step.BARK : Step.FRUIT;
		}
		if (step == Step.BURY && reviving)
		{
			step = Step.REVIVE;
		}
		if (composting && worked && reading.getState() == PatchReading.State.GROWING)
		{
			step = Step.COMPOST;
		}
		if (step != last)
		{
			mostHeld = 0;
		}
		before = step == Step.DONE ? before : step;
		doneFor = step == Step.DONE ? doneFor + 1 : 0;
		hereFor += arrived ? 1 : 0;
		worked |= step != Step.LOOK && step != Step.DONE && step != Step.PAY && step != Step.COMPOST;
		// A herb that's cured was planted on an earlier run, so it has had its compost. A tree can still be paid for.
		worked &= step != Step.CURE || current == null || !CropPack.isComposted(current.getKind());
		return arriving || step != last;
	}

	/** While the player can put things away, having less of the payment doesn't mean it was used. */
	void putAway()
	{
		mostHeld = 0;
	}

	/**
	 * Notices the payment, or the compost, leaving the inventory. Time Tracking only knows a gardener is paid when they say
	 * one of the lines it expects.
	 *
	 * @param held how many of the payment the player has
	 * @param price how many the gardener asks
	 */
	boolean sawPayment(int held, int price)
	{
		if ((step != Step.PAY && step != Step.COMPOST) || !arrived)
		{
			return false;
		}
		mostHeld = Math.max(mostHeld, held);
		boolean gone = price > 0 && mostHeld - held >= price;
		composted |= gone && step == Step.COMPOST;
		return gone;
	}

	private Step stepFor(PatchReading reading, boolean paid)
	{
		String kind = current == null ? "" : current.getKind();
		if (kind.equals(CropPack.CONTRACT))
		{
			return reading.isDue() ? Step.TALK : Step.DONE;
		}
		boolean house = kind.equals(BirdHouses.KIND);
		switch (reading.getState())
		{
			case BUILT:
				return Step.FEED;
			case READY:
				return house ? Step.RESET : kind.equals(Hespori.KIND) ? Step.FIGHT : CropPack.isPicked(kind) ? Step.PICK : Step.CHECK;
			case CHECKED:
				return kind.equals(Hespori.KIND) ? Step.LOOT : Step.CLEAR;
			case DISEASED:
				return Step.CURE;
			case DEAD:
				return Step.BURY;
			case EMPTY:
				return house ? Step.BUILD : Step.PLANT;
			case GROWING:
				// A tree that was already growing when we got here was dealt with on an earlier run.
				return !worked || paid || house ? Step.DONE : CropPack.isComposted(kind) ? Step.COMPOST : Step.PAY;
			default:
				return Step.LOOK;
		}
	}
}
